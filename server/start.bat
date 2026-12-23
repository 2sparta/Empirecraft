@echo off
cd /d "%~dp0"
rem Початковий стан Advanced Backups для level-name=world.
if exist "config\advancedbackups-initial-manifest.json" if not exist "world-backups\world\manifest.json" (
    if not exist "world-backups\world" mkdir "world-backups\world"
    copy /Y "config\advancedbackups-initial-manifest.json" "world-backups\world\manifest.json" >nul
)
java @user_jvm_args.txt @libraries/net/neoforged/neoforge/21.1.268/win_args.txt nogui
pause
