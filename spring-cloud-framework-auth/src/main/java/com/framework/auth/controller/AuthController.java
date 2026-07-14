package com.framework.auth.controller;

import com.framework.auth.feign.UserFeignClient;
import com.framework.common.core.constant.Constants;
import com.framework.common.core.exception.BusinessException;
import com.framework.common.core.result.Result;
import com.framework.common.security.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 认证控制器，提供登录、Token 刷新、退出登录接口。
 *
 * @author framework
 */
@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final int MAX_LOGIN_FAIL_COUNT = 5;
    private static final long LOCK_DURATION_MINUTES = 30;

    private final JwtUtil jwtUtil;
    private final UserFeignClient userFeignClient;
    private final StringRedisTemplate stringRedisTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public AuthController(JwtUtil jwtUtil,
                          UserFeignClient userFeignClient,
                          StringRedisTemplate stringRedisTemplate,
                          BCryptPasswordEncoder passwordEncoder) {
        this.jwtUtil = jwtUtil;
        this.userFeignClient = userFeignClient;
        this.stringRedisTemplate = stringRedisTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 用户登录。
     *
     * <p>校验用户名密码，登录失败次数超过 5 次锁定 30 分钟。
     *
     * @param loginRequest 包含 username 和 password
     * @return Access Token 和 Refresh Token
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> loginRequest) {
        String username = loginRequest.get("username");
        String password = loginRequest.get("password");

        // 检查账号是否被锁定
        String lockKey = Constants.REDIS_LOGIN_FAIL_PREFIX + username;
        String lockCountStr = stringRedisTemplate.opsForValue().get(lockKey + ":count");
        int failCount = lockCountStr != null ? Integer.parseInt(lockCountStr) : 0;

        if (failCount >= MAX_LOGIN_FAIL_COUNT) {
            throw new BusinessException("账号已被锁定，请" + LOCK_DURATION_MINUTES + "分钟后重试");
        }

        // 通过 Feign 调用 user-service 查询用户
        Result<Map<String, Object>> userResult = userFeignClient.getByUsername(username);
        if (userResult == null || userResult.getData() == null) {
            handleLoginFail(username, failCount);
            throw new BusinessException("用户名或密码错误");
        }

        Map<String, Object> userInfo = userResult.getData();
        String storedPassword = (String) userInfo.get("password");
        if (!passwordEncoder.matches(password, storedPassword)) {
            handleLoginFail(username, failCount);
            throw new BusinessException("用户名或密码错误");
        }

        // 登录成功，清除失败计数
        stringRedisTemplate.delete(lockKey + ":count");

        // 签发 Token
        Long userId = Long.valueOf(userInfo.get("id").toString());
        String accessToken = jwtUtil.generateAccessToken(userId, username);
        String refreshToken = jwtUtil.generateRefreshToken(userId, username);

        Map<String, Object> tokenData = new HashMap<>();
        tokenData.put("accessToken", accessToken);
        tokenData.put("refreshToken", refreshToken);
        tokenData.put("tokenType", "Bearer");
        tokenData.put("expiresIn", jwtUtil.getAccessTokenExpiration());
        tokenData.put("username", username);

        log.info("用户 {} 登录成功", username);
        return Result.success(tokenData);
    }

    /**
     * Token 刷新。
     *
     * @param request 包含 refreshToken
     * @return 新的 Token 对
     */
    @PostMapping("/refresh")
    public Result<Map<String, Object>> refresh(@RequestBody Map<String, String> request) {
        String refreshToken = request.get("refreshToken");
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new BusinessException("Refresh Token 不能为空");
        }

        if (!jwtUtil.validateToken(refreshToken)) {
            throw new BusinessException("Refresh Token 无效或已过期");
        }

        // 检查 Refresh Token 是否在黑名单
        String blacklistKey = Constants.REDIS_TOKEN_BLACKLIST_PREFIX + refreshToken;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(blacklistKey))) {
            throw new BusinessException("Refresh Token 已失效");
        }

        Long userId = jwtUtil.getUserIdFromToken(refreshToken);
        String username = jwtUtil.getUsernameFromToken(refreshToken);

        // 旧 Refresh Token 加入黑名单，防止重放
        long remainingTtl = jwtUtil.getTokenRemainingTtl(refreshToken);
        if (remainingTtl > 0) {
            stringRedisTemplate.opsForValue().set(
                    blacklistKey, "1", remainingTtl, TimeUnit.MILLISECONDS);
        }

        // 签发新 Token
        String newAccessToken = jwtUtil.generateAccessToken(userId, username);
        String newRefreshToken = jwtUtil.generateRefreshToken(userId, username);

        Map<String, Object> tokenData = new HashMap<>();
        tokenData.put("accessToken", newAccessToken);
        tokenData.put("refreshToken", newRefreshToken);
        tokenData.put("tokenType", "Bearer");
        tokenData.put("expiresIn", jwtUtil.getAccessTokenExpiration());

        log.info("用户 {} Token 刷新成功", username);
        return Result.success(tokenData);
    }

    /**
     * 退出登录，将 Access Token 加入 Redis 黑名单。
     *
     * @param request 包含 accessToken
     * @return 操作结果
     */
    @PostMapping("/logout")
    public Result<Void> logout(@RequestBody Map<String, String> request) {
        String accessToken = request.get("accessToken");
        if (accessToken == null || accessToken.isEmpty()) {
            throw new BusinessException("Access Token 不能为空");
        }

        long remainingTtl = jwtUtil.getTokenRemainingTtl(accessToken);
        if (remainingTtl > 0) {
            String blacklistKey = Constants.REDIS_TOKEN_BLACKLIST_PREFIX + accessToken;
            stringRedisTemplate.opsForValue().set(
                    blacklistKey, "1", remainingTtl, TimeUnit.MILLISECONDS);
        }

        log.info("用户 {} 退出登录", jwtUtil.getUsernameFromToken(accessToken));
        return Result.success();
    }

    /**
     * 处理登录失败：递增失败计数，达到上限时锁定。
     */
    private void handleLoginFail(String username, int currentFailCount) {
        int newFailCount = currentFailCount + 1;
        String failCountKey = Constants.REDIS_LOGIN_FAIL_PREFIX + username + ":count";
        stringRedisTemplate.opsForValue().set(
                failCountKey, String.valueOf(newFailCount), LOCK_DURATION_MINUTES, TimeUnit.MINUTES);
        log.warn("用户 {} 登录失败，当前失败次数: {}", username, newFailCount);
    }
}
