@echo off
echo ============================================
echo  IBS Module - Windows Service Install
echo ============================================

:: 관리자 권한 확인
net session >nul 2>&1
if %errorLevel% neq 0 (
    echo [ERROR] 관리자 권한으로 실행해주세요.
    echo         마우스 우클릭 ^> 관리자 권한으로 실행
    pause
    exit /b 1
)

:: 서비스 설치
ibsModule-service.exe install
if %errorLevel% equ 0 (
    echo [OK] 서비스가 설치되었습니다.
    echo.
    echo 서비스 시작: ibsModule-service.exe start
    echo 서비스 중지: ibsModule-service.exe stop
    echo 서비스 제거: ibsModule-service.exe uninstall
    echo 상태 확인:   ibsModule-service.exe status
) else (
    echo [ERROR] 서비스 설치에 실패했습니다.
)
pause
