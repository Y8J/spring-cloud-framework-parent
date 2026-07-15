@echo off
chcp 65001 >nul
title Sentinel 环境搭建
echo ============================================
echo   Sentinel 容器创建 + Nacos 配置更新
echo ============================================
echo.

:: 1. 创建数据目录
echo [1/4] 创建数据目录...
if not exist "D:\java-software\docker-data\sentinel-data" (
    mkdir "D:\java-software\docker-data\sentinel-data"
    echo   目录已创建
) else (
    echo   目录已存在，跳过
)
echo.

:: 2. 拉取镜像
echo [2/4] 拉取 Sentinel 镜像...
docker pull bladex/sentinel-dashboard:1.8.8
if %ERRORLEVEL% NEQ 0 (
    echo   [FAIL] 镜像拉取失败
    pause
    exit /b 1
)
echo   [OK] 镜像拉取完成
echo.

:: 3. 创建容器
echo [3/4] 创建 Sentinel 容器...
docker stop spring-ai-sentinel 2>nul
docker rm spring-ai-sentinel 2>nul
docker run -d --name spring-ai-sentinel --restart unless-stopped -p 8858:8858 -v D:/java-software/docker-data/sentinel-data:/root/logs/csp -e SERVER_PORT=8858 -e SENTINEL_AUTH_USERNAME=sentinel -e SENTINEL_AUTH_PASSWORD=sentinel bladex/sentinel-dashboard:1.8.8
if %ERRORLEVEL% NEQ 0 (
    echo   [FAIL] 容器创建失败
    pause
    exit /b 1
)
echo   [OK] 容器创建成功
echo.

:: 4. 更新 Nacos 配置
echo [4/4] 更新 Nacos 配置...
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0nacos-import.ps1"
echo.

echo ============================================
echo   完成！
echo   Sentinel Dashboard : http://localhost:8858
echo   用户名/密码         : sentinel / sentinel
echo   Nacos 控制台        : http://localhost:8848/nacos
echo ============================================
pause
