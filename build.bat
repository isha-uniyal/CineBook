@echo off
echo ========================================
echo Building CineBook Console Application...
echo ========================================

if not exist bin mkdir bin

javac -cp "lib\mysql-connector-j.jar;bin" -d bin src\model\*.java src\util\*.java src\database\*.java src\service\*.java src\main\*.java src\test\*.java

if %ERRORLEVEL% EQU 0 (
    echo [BUILD SUCCESS] All CineBook sources compiled successfully.
) else (
    echo [BUILD FAILED] Compilation errors occurred.
)
pause
