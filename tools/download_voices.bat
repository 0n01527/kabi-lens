@echo off
chcp 65001 >nul
rem ------------------------------------------------------------------
rem  Sign Swipe - Typecast 필재 음성 한 번만 내려받기 (개인 학습용)
rem  더블클릭 -> API 키 붙여넣기 -> Enter
rem  키는 이 창에서만 쓰이고 파일에 저장되지 않습니다.
rem  이미 받은 음성은 다시 받지 않습니다 (크레딧 0).
rem ------------------------------------------------------------------
cd /d "%~dp0.."

where python >nul 2>nul
if errorlevel 1 (
  echo [!] Python 이 없습니다. https://www.python.org/downloads/ 에서 설치 후 다시 실행하세요.
  pause
  exit /b 1
)

python tools\typecast_tts.py --dry-run
echo.
set /p TYPECAST_API_KEY=Typecast API 키를 붙여넣고 Enter (취소: 그냥 Enter):
if "%TYPECAST_API_KEY%"=="" (
  echo 취소했습니다.
  pause
  exit /b 0
)

python tools\typecast_tts.py
set TYPECAST_API_KEY=
echo.
rem v1.7.1: 받은 음성을 zip 하나로 묶어 Claude 채팅에 첨부하면 앱(APK)에 넣어 다시 빌드해 줍니다.
if exist voice_cache\typecast\manifest.json (
  powershell -NoProfile -Command "Compress-Archive -Force -Path 'voice_cache\typecast\*' -DestinationPath 'typecast_voices.zip'"
  echo typecast_voices.zip 을 만들었습니다. 이 파일을 Claude 채팅에 첨부하세요.
)
echo 완료되면 design\prototype.html 을 브라우저로 열어 소리 버튼을 눌러보세요.
pause
