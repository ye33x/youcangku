@echo off
chcp 65001 >nul
title 优果仓 - 启动开发环境

echo ==========================================
echo    优果仓 开发环境启动
echo ==========================================
echo.

rem ---------- 1. MySQL ----------
netstat -ano | findstr ":3306" | findstr "LISTENING" >nul
if %errorlevel%==0 (
    echo [1/2] MySQL  已在运行 ^(3306^)
) else (
    echo [1/2] 正在启动 MySQL ...
    start "MySQL" /MIN "D:\tools\mysql\bin\mysqld.exe" --defaults-file="D:\tools\mysql\my.ini"
    timeout /t 6 /nobreak >nul
    netstat -ano | findstr ":3306" | findstr "LISTENING" >nul
    if %errorlevel%==0 (
        echo       MySQL 启动成功
    ) else (
        echo       MySQL 启动失败，请查看 D:\tools\mysql\data\*.err
    )
)

rem ---------- 2. 后端 ----------
netstat -ano | findstr ":8080" | findstr "LISTENING" >nul
if %errorlevel%==0 (
    echo [2/2] 后端   已在运行 ^(8080^)
) else (
    echo [2/2] 正在启动后端 ^(新窗口，约 15 秒^) ...
    start "优果仓后端" cmd /k "set JAVA_HOME=D:\tools\jdk17&& cd /d D:\youcangku\server && D:\tools\maven\bin\mvn.cmd -o -Dmaven.repo.local=D:/tools/m2repo spring-boot:run"
)

echo.
echo ------------------------------------------
echo  后端接口: http://127.0.0.1:8080
echo  前端页面: http://127.0.0.1:5175
echo.
echo  如果前端没开，另开一个窗口执行：
echo    cd /d D:\youcangku\demo
echo    npm run dev
echo ------------------------------------------
echo.
pause
