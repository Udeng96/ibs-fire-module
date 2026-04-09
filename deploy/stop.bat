@echo off
echo ============================================
echo  IBS Module - Stop Service
echo ============================================

net session >nul 2>&1
if %errorLevel% neq 0 (
    echo [ERROR] 관리자 권한으로 실행해주세요.
    pause
    exit /b 1
)

ibsModule-service.exe stop
echo [OK] 서비스가 중지되었습니다.
pause
