@echo off
rem Local test server: offline account (the launcher uses one) and no whitelist.
cd /d "%~dp0server"
powershell -NoProfile -Command "(Get-Content server.properties) -replace '^online-mode=true','online-mode=false' -replace '^white-list=true','white-list=false' | Set-Content server.properties"
call start.bat %*
