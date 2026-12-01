@echo off
setlocal
title Nexus Play - Painel Administrativo
cd /d "%~dp0"
echo ==================================================
echo   NEXUS PLAY - INICIAR PAINEL LOCAL (BETA)
echo ==================================================
echo.
echo O Docker Desktop precisa estar instalado e aberto.
echo Os dados existentes serao preservados.
echo O navegador abrira automaticamente depois do inicio.
echo.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0backend\start-local.ps1"
set "NEXUS_EXIT=%ERRORLEVEL%"
echo.
if not "%NEXUS_EXIT%"=="0" (
  echo ERRO: Nao foi possivel iniciar o Nexus Play.
  echo Consulte as mensagens acima e confira o Docker Desktop.
) else (
  echo Painel local: http://localhost:4000/admin
  echo Para encerrar os servicos: execute PARAR-PAINEL-WINDOWS.cmd
)
echo.
pause
exit /b %NEXUS_EXIT%
