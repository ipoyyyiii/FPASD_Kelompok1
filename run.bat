@echo off
setlocal
cd /d "%~dp0"

rem Windows launcher, the counterpart of run.sh.
rem Switch the console to UTF-8 so box drawing, score bars and accented names display.
chcp 65001 >nul

if not exist build mkdir build
javac -encoding UTF-8 -d build src\*.java
if errorlevel 1 (
  echo Compilation failed. Check that a JDK 17 or newer is installed: java -version and javac -version
  exit /b 1
)

set "JAVA_OPTS=-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"

rem Colours and screen clearing need ANSI support: Windows Terminal (WT_SESSION) has it,
rem the classic console may not. Set RDTL_COLOR=1 to force it on.
if defined WT_SESSION set "JAVA_OPTS=%JAVA_OPTS% -Drdtl.tty=true"
if defined RDTL_COLOR set "JAVA_OPTS=%JAVA_OPTS% -Drdtl.tty=true"

rem If boxes or bars still look broken, run "set RDTL_ASCII=1" first for plain ASCII.
if defined RDTL_ASCII set "JAVA_OPTS=%JAVA_OPTS% -Drdtl.ascii=true"

if "%~1"=="" (
  java %JAVA_OPTS% -cp build Main --catalogue data\man-utd-pl-catalogue-2026-27-2026-12-02.csv
) else (
  java %JAVA_OPTS% -cp build Main %*
)
