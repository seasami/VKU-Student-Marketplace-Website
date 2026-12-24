param(
    [ValidateSet('Check','Init','Password','Run')]
    [string]$Action = 'Check',
    [string]$Server,
    [ValidateRange(1,65535)]
    [int]$Port = 20421,
    [string]$CaFile = "$HOME/.vku-marketplace/ca.pem"
)
$ErrorActionPreference = 'Stop'
if (!$Server) { $Server = Read-Host 'Aiven PostgreSQL host' }
if ($Server -notmatch '^[a-z0-9][a-z0-9.-]*\.aivencloud\.com$') { throw 'Expected an Aiven host name only' }
$ca = (Resolve-Path -LiteralPath $CaFile).Path
$root = Split-Path $PSScriptRoot
$database = 'defaultdb'
if ($Action -ne 'Run') {
    $options = @('run','--rm','-it','--mount',"type=bind,src=$ca,dst=/ca.pem,readonly",
        '--mount',"type=bind,src=$root/database/postgresql,dst=/sql,readonly",
        '-e','PGSSLMODE=verify-full','-e','PGSSLROOTCERT=/ca.pem','-e','PGCONNECT_TIMEOUT=10',
        'postgres:17','psql','-X','-W','-v','ON_ERROR_STOP=1','-h',$Server,'-p',$Port,'-d',$database)
    if ($Action -eq 'Init') {
        Write-Host 'Enter avnadmin password, then choose a separate market_app password twice.'
        docker @options -U avnadmin -f /sql/init-app.sql -c '\password market_app'
    } elseif ($Action -eq 'Password') {
        docker @options -U avnadmin -c '\password market_app'
    } else {
        Write-Host 'Enter market_app password.'
        docker @options -U market_app -P pager=off -c 'SELECT current_database(), current_user, ssl, version FROM pg_stat_ssl WHERE pid=pg_backend_pid()' -c 'SELECT count(*) AS accounts FROM marketplace.app_user'
    }
    if ($LASTEXITCODE) { throw "Aiven $Action failed" }
    return
}

$previous = @{}
foreach ($key in 'DB_URL','DB_USER','DB_PASSWORD','DB_POOL_SIZE','SPRING_PROFILES_ACTIVE','SERVER_ADDRESS') {
    $previous[$key] = [Environment]::GetEnvironmentVariable($key)
}
Push-Location $root
try {
    $env:SPRING_PROFILES_ACTIVE = 'dev'
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:DB_USER = 'market_app'
    $env:DB_POOL_SIZE = '2'
    $env:DB_URL = "jdbc:postgresql://${Server}:$Port/${database}?sslmode=verify-full&sslrootcert=$([Uri]::EscapeDataString($ca))&connectTimeout=10"
    $env:DB_PASSWORD = Read-Host 'market_app password' -MaskInput
    if (!$env:DB_PASSWORD) { throw 'Missing password' }
    mvn spring-boot:run
    if ($LASTEXITCODE) { throw 'Application failed' }
} finally {
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key,$previous[$key]) }
    Pop-Location
}
