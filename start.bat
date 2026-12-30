@echo off
chcp 65001 >nul
setlocal EnableExtensions

rem =====================================================================
rem 【代码分类】总体架构与全组联调统筹脚本 —— 成员 1（组长）负责
rem 【核心功能】Windows 双击一键启动入口：自动检测并初始化本地 MySQL、
rem             依次拉起后端（8080）与前端（5173），就绪后自动打开浏览器。
rem =====================================================================

title DormCare 学生宿舍报修系统 - 一键启动
cd /d "%~dp0"

echo ============================================================
echo   DormCare 学生宿舍报修系统 - 一键启动中...
echo ============================================================
echo.

where powershell >nul 2>nul
if errorlevel 1 (
    echo [错误] 未检测到 PowerShell，请检查系统环境变量。
    pause
    exit /b 1
)

if not exist "%~dp0.local\mysql\data" (
    echo [1/2] 首次运行：正在初始化项目本地 MySQL（端口 3307）并导入数据...
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\setup-local-mysql.ps1"
    if errorlevel 1 (
        echo.
        echo [错误] 本地 MySQL 初始化失败，请检查上方报错信息。
        pause
        exit /b 1
    )
    echo.
)

echo [启动] 正在拉起数据库、Spring Boot 后端与 Vue 前端服务...
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start-all.ps1"
if errorlevel 1 (
    echo.
    echo [错误] 服务启动未完成，请查看新弹出的后端/前端窗口日志。
    pause
    exit /b 1
)

echo.
echo [完成] 正在为您自动打开浏览器访问 http://127.0.0.1:5173 ...
start "" "http://127.0.0.1:5173"

echo.
echo 提示：如需停止前后端服务，关闭对应终端窗口或按 Ctrl+C；
echo       如需停止本地 MySQL，可运行 scripts\stop-local-mysql.ps1。
echo.
pause
endlocal
