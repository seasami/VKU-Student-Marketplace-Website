param([switch]$Java25Docker)
$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/.."
$id = [guid]::NewGuid().ToString('N')
$db = "market_test_$id"
$name = "market-pg-$id"
$original = @{}
foreach ($key in 'DB_URL','DB_USER','DB_PASSWORD','POSTGRES_PASSWORD') {
    $original[$key] = [Environment]::GetEnvironmentVariable($key)
}
$OutputEncoding = [Text.UTF8Encoding]::new($false)
$started = $false
try {
    $env:POSTGRES_PASSWORD = [guid]::NewGuid().ToString('N')
    docker run --rm -d --name $name -p 127.0.0.1::5432 -e POSTGRES_PASSWORD -e POSTGRES_DB=$db postgres:17
    if ($LASTEXITCODE) { throw 'PostgreSQL container failed' }
    $started = $true
    foreach ($i in 1..90) {
        docker exec $name pg_isready -q -h 127.0.0.1 -U postgres -d $db
        if (!$LASTEXITCODE) { break }
        Start-Sleep 1
    }
    if ($LASTEXITCODE) { throw 'PostgreSQL unavailable' }
    $fixture = @"
INSERT INTO market_order(product_id,buyer_id,seller_id,status,payment_method,quantity,unit_price,item_amount,accepted_at,payment_due_at)
SELECT product_id,buyer_id,seller_id,'PENDING_PAYMENT','COD',1,1,1,NOW()-INTERVAL '1 hour',NOW()-INTERVAL '30 minutes'
FROM market_order LIMIT 1;
"@
    $schema = Get-Content database/postgresql/schema.sql -Raw -Encoding utf8
    $seed = Get-Content database/postgresql/seeds.sql -Raw -Encoding utf8
    "$schema`n$seed`n$fixture" | docker exec -i $name psql -U postgres -d $db -X -q -1 -v ON_ERROR_STOP=1
    if ($LASTEXITCODE) { throw 'PostgreSQL fixtures failed' }
    $env:DB_USER = 'postgres'
    $env:DB_PASSWORD = $env:POSTGRES_PASSWORD
    if ($Java25Docker) {
        $env:DB_URL = "jdbc:postgresql://127.0.0.1:5432/$db"
        docker run --rm --network "container:$name" -e DB_URL -e DB_USER -e DB_PASSWORD `
            -v "${PWD}/src:/work/src:ro" -v "${PWD}/pom.xml:/work/pom.xml:ro" -w /work `
            maven:3.9-eclipse-temurin-25 mvn -B -ntp test "-Dspring.profiles.active=dev"
    } else {
        $port = (docker port $name 5432/tcp).Split(':')[-1]
        $env:DB_URL = "jdbc:postgresql://127.0.0.1:$port/$db"
        mvn -B -ntp test "-Dspring.profiles.active=dev"
    }
    if ($LASTEXITCODE) { throw 'Tests failed' }
} finally {
    foreach ($key in $original.Keys) {
        [Environment]::SetEnvironmentVariable($key, $original[$key])
    }
    if ($started) { docker stop $name }
    Pop-Location
}
