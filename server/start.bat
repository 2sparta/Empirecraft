@echo off
cd /d "%~dp0"
java @user_jvm_args.txt @unix_args.txt nogui
pause
