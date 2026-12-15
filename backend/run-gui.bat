@echo off
setlocal
cd /d "%~dp0"
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac --release 21 -encoding UTF-8 -d out @sources.txt
if errorlevel 1 exit /b %errorlevel%
del sources.txt
java -cp "out;lib\*" com.timetable.gui.TimetableSwingApp
