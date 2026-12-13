@echo off
setlocal
cd /d "%~dp0"
set PYTHONUTF8=1
py -3.12 -c "import sys,tkinter; assert sys.maxsize > 2**32" >nul 2>&1
if not errorlevel 1 (
  py -3.12 tools\setup_bot.py
) else (
  python tools\setup_bot.py
)
if errorlevel 1 (
  echo Setup failed. Check Python 3.12 x64, tkinter, network and free space. See READ-ME-TH.txt.
) else (
  echo Setup complete. Run 02-Control.cmd.
)
pause

