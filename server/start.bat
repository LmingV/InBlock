@echo off
REM InBlock 测试服启动脚本
REM 用刚装好的 JDK 21 启动 Paper，分配 2G 内存

set JAVA_HOME=C:\Program Files\Java\jdk-21
set PATH=%JAVA_HOME%\bin;%PATH%

cd /d "%~dp0"

"%JAVA_HOME%\bin\java.exe" -Xms1G -Xmx2G -jar server.jar nogui

pause
