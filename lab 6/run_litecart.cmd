@echo off
setlocal
cd /d "%~dp0"
echo Lab 6 - LiteCart lists of elements
echo Default site: http://localhost:8080/litecart/
call "%~dp0mvnw.cmd" "-DpauseSeconds=2" test
set "LAB6_EXIT=%ERRORLEVEL%"
echo.
echo JUnit results: target\surefire-reports
echo Counts and results: target\results
echo Screenshots: target\screenshots
pause
exit /b %LAB6_EXIT%
