@echo off
setlocal
cd /d "%~dp0.."
where javac >nul 2>nul || goto fail
where npm >nul 2>nul || goto fail
cd frontend
call npm ci || goto fail
call npm test || goto fail
call npm run build || goto fail
cd ..\backend
call mvnw.cmd clean package || goto fail
copy /Y target\Career-Match.jar ..\Career-Match.jar || goto fail
echo Build successful. Open START-LIVE-9090.bat in the scripts folder.
pause
exit /b 0
:fail
echo Build failed. Check JDK 21, Node 22.12+ or 24, npm, network and errors above.
pause
exit /b 1
