@echo off
echo ============================================
echo  IBS Module - Start Service
echo ============================================

net session >nul 2>&1
if %errorLevel% neq 0 (
    echo [ERROR] 관리자 권한으로 실행해주세요.
    pause
    exit /b 1
)

ibsModule-service.exe start
echo [OK] 서비스가 시작되었습니다.
echo     로그 확인: logs\system\, logs\event\
pause
