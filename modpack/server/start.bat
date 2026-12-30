@echo off
rem Memory for the server. 4G suits a few friends, use more for a big group.
set MEMORY=4G

cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install Java 25, then run this again.
  pause
  exit /b 1
)
if not exist fabric-server-launch.jar (
  echo First start: downloading Minecraft 26.4 and Fabric...
  java -jar fabric-installer.jar server -mcversion 26.4 -loader 0.20.1 -downloadMinecraft
)
if not exist fabric-server-launch.jar (
  echo The download did not work. Check the messages above.
  pause
  exit /b 1
)
java -Xmx%MEMORY% -jar fabric-server-launch.jar nogui
findstr /c:"eula=true" eula.txt >nul 2>nul
if errorlevel 1 (
  echo.
  echo Read https://aka.ms/MinecraftEULA. If you agree, change eula=false to eula=true in eula.txt and run this again.
)
pause
