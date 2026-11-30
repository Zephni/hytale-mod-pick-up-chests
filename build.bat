@echo off
rem Builds the universal Pick Up Chests JAR (Hytale 0.7.x and 0.8.0-pre.7+) and installs it into the
rem release and pre-release Mods folders. Extra args pass through to build.ps1, e.g. -Test, -NoInstall,
rem -ServerJar C:\path\HytaleServer.jar (the server to compile/test against).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1" %*
exit /b %ERRORLEVEL%
