$ErrorActionPreference = 'Stop'

$backendRoot = $PSScriptRoot
$postgresBin = $null
$postgresPort = 55432
$clusterDir = Join-Path $backendRoot '.local-postgres'
$postgresLog = Join-Path $backendRoot '.local-postgres.log'
$settingsFile = Join-Path $backendRoot '.env.local'
$adminSecretFile = Join-Path $backendRoot '.pg-admin-secret'
$bootstrapFile = Join-Path $backendRoot '.bootstrap-db.sql'

if (-not (Test-Path -LiteralPath $settingsFile)) {
    throw 'Missing backend/.env.local. This local configuration was prepared for this computer.'
}
foreach ($line in Get-Content -LiteralPath $settingsFile) {
    if ($line -match '^([^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
    }
}

# POSTGRES_BIN may be supplied in the process environment or backend/.env.local.
# If it is omitted, use pg_ctl.exe from PATH and infer the adjacent tools.
if (-not [string]::IsNullOrWhiteSpace($env:POSTGRES_BIN)) {
    $postgresBin = [Environment]::ExpandEnvironmentVariables($env:POSTGRES_BIN.Trim().Trim('"'))
} else {
    $pgCtlCommand = Get-Command 'pg_ctl.exe' -ErrorAction SilentlyContinue
    if ($pgCtlCommand) { $postgresBin = Split-Path -Parent $pgCtlCommand.Source }
}
if ([string]::IsNullOrWhiteSpace($postgresBin) -or -not (Test-Path -LiteralPath (Join-Path $postgresBin 'pg_ctl.exe'))) {
    throw 'PostgreSQL tools were not found. Set POSTGRES_BIN to the directory containing pg_ctl.exe and pg_isready.exe, or add pg_ctl.exe to PATH.'
}
$postgresBin = (Resolve-Path -LiteralPath $postgresBin).Path
foreach ($tool in @('pg_ctl.exe', 'pg_isready.exe')) {
    if (-not (Test-Path -LiteralPath (Join-Path $postgresBin $tool))) {
        throw "PostgreSQL tool $tool was not found under POSTGRES_BIN."
    }
}

& (Join-Path $postgresBin 'pg_isready.exe') -h 127.0.0.1 -p $postgresPort -t 2 *> $null
if ($LASTEXITCODE -ne 0) {
    & (Join-Path $postgresBin 'pg_ctl.exe') start -D $clusterDir -l $postgresLog -o "-h 127.0.0.1 -p $postgresPort" -w -t 30
    if ($LASTEXITCODE -ne 0) {
        throw "PostgreSQL failed to start. Review $postgresLog for details."
    }
}

if ((Test-Path -LiteralPath $bootstrapFile) -and (Test-Path -LiteralPath $adminSecretFile)) {
    $psqlExe = Join-Path $postgresBin 'psql.exe'
    if (-not (Test-Path -LiteralPath $psqlExe)) {
        throw 'psql.exe was not found under POSTGRES_BIN; database bootstrap could not run.'
    }
    $env:PGPASSWORD = (Get-Content -LiteralPath $adminSecretFile -Raw).Trim()
    & $psqlExe -h 127.0.0.1 -p $postgresPort -U postgres -d postgres -w -v ON_ERROR_STOP=1 -f $bootstrapFile
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not create the API Sentinel database role. Bootstrap files were kept for retry.'
    }
    Remove-Item -LiteralPath $bootstrapFile -Force
    Remove-Item -LiteralPath $adminSecretFile -Force
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

Write-Host "Local PostgreSQL is ready on 127.0.0.1:$postgresPort. Starting API Sentinel; leave this window open."
& mvn spring-boot:run
