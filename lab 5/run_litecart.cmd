@echo off
setlocal
cd /d "%~dp0"
echo Lab 5 - LiteCart administrator users
echo Default site: http://localhost:8080/litecart/
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; if ([string]::IsNullOrWhiteSpace($env:LITECART_ADMIN_PASSWORD)) { $secret=Read-Host 'LiteCart admin password' -AsSecureString; $env:LITECART_ADMIN_PASSWORD=[System.Net.NetworkCredential]::new('', $secret).Password }; try { & '.\mvnw.cmd' '-DpauseSeconds=2' test; $result=$LASTEXITCODE } finally { $env:LITECART_ADMIN_PASSWORD=$null }; exit $result"
set "LAB5_EXIT=%ERRORLEVEL%"
echo.
echo JUnit results: target\surefire-reports
echo Screenshots: target\screenshots
pause
exit /b %LAB5_EXIT%
