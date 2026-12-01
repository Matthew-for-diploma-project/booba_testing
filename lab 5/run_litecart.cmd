@echo off
setlocal
cd /d "%~dp0"
echo Lab 5 - LiteCart administrator users
echo Default site: http://localhost:8080/litecart/
call "%~dp0mvnw.cmd" "-DpauseSeconds=2" test
set "LAB5_EXIT=%ERRORLEVEL%"
echo.
echo JUnit results: target\surefire-reports
echo Screenshots: target\screenshots
pause
exit /b %LAB5_EXIT%
