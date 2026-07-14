@echo off
title Nacos Config Import - dev
echo ============================================
echo   Nacos Config Import Tool - dev namespace
echo ============================================
echo.
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0nacos-import.ps1"
echo.
pause
