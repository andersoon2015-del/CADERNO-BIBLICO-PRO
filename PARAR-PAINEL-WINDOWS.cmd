@echo off
setlocal
title Nexus Play - Parar Servidor Local
cd /d "%~dp0backend"
echo Parando somente os conteineres do Nexus Play.
echo Os dados do PostgreSQL serao preservados.
echo.
docker compose -f compose.yaml down
set "NEXUS_EXIT=%ERRORLEVEL%"
if not "%NEXUS_EXIT%"=="0" (
  echo Erro ao parar os servicos. Confira se o Docker Desktop esta aberto.
) else (
  echo Servicos encerrados. Banco de dados preservado.
)
echo.
pause
exit /b %NEXUS_EXIT%
