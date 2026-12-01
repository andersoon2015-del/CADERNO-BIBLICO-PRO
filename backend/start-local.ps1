# Nexus Play - inicializacao local no Windows com Docker Desktop.
# Execute no PowerShell: powershell -ExecutionPolicy Bypass -File .\start-local.ps1
param(
  [switch]$EnableLanTest
)
$ErrorActionPreference = 'Stop'
if ($EnableLanTest) {
  Write-Warning 'TESTE LOCAL APENAS: a API ficara exposta em todas as interfaces da rede usando HTTP sem criptografia.'
  Write-Warning 'Use apenas clientes ficticios numa rede privada confiavel. Nunca exponha a porta 4000 a internet.'
  $decision=Read-Host 'Para prosseguir, digite SIM'
  if ($decision -cne 'SIM') { throw 'Acesso pela rede cancelado.' }
  $env:NEXUS_API_BIND_IP='0.0.0.0'
} else {
  $env:NEXUS_API_BIND_IP='127.0.0.1'
}
Set-Location $PSScriptRoot
function New-RandomHex([int]$bytes) {
  $data = New-Object byte[] $bytes
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  try { $rng.GetBytes($data) } finally { $rng.Dispose() }
  return [System.BitConverter]::ToString($data).Replace('-', '').ToLowerInvariant()
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw 'Docker Desktop nao encontrado. Instale e abra Docker Desktop antes de executar.'
}
docker info 1>$null 2>$null
if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop nao esta iniciado.' }

if (-not (Test-Path '.env')) {
  $pgPass=New-RandomHex 24
  $jwt=New-RandomHex 48
  @(
    "POSTGRES_PASSWORD=$pgPass"
    "DATABASE_URL=postgres://nexus:$pgPass@db:5432/nexus"
    "NEXUS_JWT_SECRET=$jwt"
  ) | Set-Content -Path '.env' -Encoding ascii -NoNewline:$false
  Write-Host 'Arquivo .env criado com segredos aleatorios.'
} else {
  Write-Host 'Utilizando .env ja existente; nenhum segredo sera substituido.'
}

Write-Host 'Iniciando banco e API local...'
docker compose -f compose.yaml up -d --build
if ($LASTEXITCODE -ne 0) { throw 'Falha ao iniciar Docker Compose.' }

foreach ($migration in @('001_token_version.sql','002_plans.sql','003_manual_payments.sql','004_manual_renewals.sql')) {
  $sql=Join-Path (Join-Path $PSScriptRoot 'migrations') $migration
  Get-Content -Raw -Path $sql | docker compose -f compose.yaml exec -T db psql -U nexus -d nexus -v ON_ERROR_STOP=1
  if ($LASTEXITCODE -ne 0) { throw "Falha na migracao: $migration" }
}

# O inicio repetido nao deve tentar sobrescrever as credenciais existentes.
$adminCount = docker compose -f compose.yaml exec -T db psql -U nexus -d nexus -Atc "SELECT COUNT(*) FROM users WHERE role='admin'"
if ($LASTEXITCODE -ne 0) { throw 'Nao foi possivel consultar os administradores.' }
$adminUsername=$null
if ([int]($adminCount | Select-Object -Last 1) -eq 0) {
  Write-Host 'Primeira inicializacao: crie a conta administradora.'
  $adminUsername=Read-Host 'Login do administrador (padrao: admin)'
  if ([string]::IsNullOrWhiteSpace($adminUsername)) { $adminUsername='admin' }
  $securePassword=Read-Host 'Defina uma senha administrativa (12+ caracteres)' -AsSecureString
  $ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
  try { $password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
  if ($password.Length -lt 12) { throw 'A senha precisa ter pelo menos 12 caracteres.' }
  $env:NEXUS_ADMIN_USERNAME=$adminUsername
  try {
    # Enviar a senha pela entrada do processo, sem incluir no ambiente do container.
    # PowerShell acrescenta uma quebra de linha ao pipe; o bootstrap remove apenas
    # essa quebra terminal (e preserva os demais caracteres da senha).
    $password | docker compose -f compose.yaml run --rm -T -e NEXUS_ADMIN_USERNAME -e NEXUS_ADMIN_PASSWORD_STDIN=1 -e NEXUS_ADMIN_PASSWORD_STDIN_TRIM_NEWLINE=1 api node bootstrap-admin.mjs
    if ($LASTEXITCODE -ne 0) { throw 'Falha ao criar administrador.' }
  } finally {
    Remove-Item Env:NEXUS_ADMIN_USERNAME -ErrorAction SilentlyContinue
    $password=$null
  }
} else {
  Write-Host 'Administrador existente detectado. Mantendo login e senha anteriores.'
}

$ready=$false
for ($i=0; $i -lt 20; $i++) {
  try {
    $r=Invoke-RestMethod -Uri 'http://127.0.0.1:4000/ready' -TimeoutSec 3
    if ($r.ready -eq $true) { $ready=$true; break }
  } catch { Start-Sleep -Seconds 2 }
}
if (-not $ready) { throw 'API nao ficou pronta. Confira: docker compose logs api' }
Write-Host ''
Write-Host 'NEXUS PLAY LOCAL ATIVO' -ForegroundColor Green
Write-Host 'Painel: http://localhost:4000/admin'
if ($null -ne $adminUsername) {
  Write-Host "Usuario: $adminUsername"
  Write-Host 'Senha: a que voce acabou de escolher.'
} else {
  Write-Host 'Entre com o usuario e a senha ja cadastrados anteriormente.'
}
Write-Host 'Para parar: docker compose down'
# Abrir o painel automaticamente somente após a API e o banco responderem.
try {
  Start-Process 'http://localhost:4000/admin' -ErrorAction Stop
  Write-Host 'Painel aberto no navegador do computador.'
} catch {
  Write-Host 'Abra manualmente no navegador: http://localhost:4000/admin'
}

if ($EnableLanTest) {
  Write-Host ''
  Write-Host 'TV BOX / ANDROID DEBUG — somente rede local de testes' -ForegroundColor Yellow
  Write-Host 'No campo Endereco da API use http://IP-DO-SEU-PC:4000'
  Write-Host 'Descubra o IPv4 do PC com: ipconfig'
  Write-Host 'A TV e o computador devem estar na mesma rede; o firewall pode exigir ajuste.'
  Write-Host 'NUNCA use contas reais ou dados confidenciais nesse modo HTTP.'
}
