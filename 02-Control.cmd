@echo off
setlocal
cd /d "%~dp0"
set PYTHONUTF8=1
if not exist app\env\Scripts\python.exe (
 echo Run 01-Install.cmd first.
 pause
 exit /b 1
)
app\env\Scripts\python.exe tools\control.py
if errorlevel 1 pause

