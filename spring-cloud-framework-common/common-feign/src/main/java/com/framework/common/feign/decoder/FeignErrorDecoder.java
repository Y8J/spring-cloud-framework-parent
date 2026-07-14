package com.framework.common.feign.decoder;

import com.framework.common.core.exception.BusinessException;
import com.framework.common.core.result.ErrorCode;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

/**
 * Feign 错误解码器，将 Feign 调用异常转换为业务异常。
 *
 * @author framework
 */
@Slf4j
public class FeignErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        log.error("Feign 调用失败: methodKey={}, status={}", methodKey, response.status());
        return switch (response.status()) {
            case 401 -> new BusinessException(ErrorCode.UNAUTHORIZED);
            case 403 -> new BusinessException(ErrorCode.FORBIDDEN);
            case 404 -> new BusinessException(ErrorCode.NOT_FOUND);
            default -> new BusinessException(ErrorCode.INTERNAL_ERROR, "服务调用失败");
        };
    }
}
