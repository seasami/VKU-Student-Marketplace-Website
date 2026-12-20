param([string]$Mysql = "mysql")
$ErrorActionPreference = "Stop"
Push-Location "$PSScriptRoot/.."
$OutputEncoding = [Text.UTF8Encoding]::new($false)
$db = "market_test_" + [Guid]::NewGuid().ToString("N")
function Invoke-TestSql([string]$sql) {
    $sql | & $Mysql --default-character-set=utf8mb4 --host=127.0.0.1 --port=3306 --user=$env:DB_USER
    if ($LASTEXITCODE) { throw "MySQL failed" }
}
$oldPassword = $env:MYSQL_PWD
$original = $env:DB_URL
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/$db"
$env:MYSQL_PWD = $env:DB_PASSWORD
try {
    if (!$env:DB_USER) { throw "Set DB_USER" }
    Invoke-TestSql "CREATE DATABASE $db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
    try {
        $schema = (Get-Content database/schema.sql -Raw -Encoding utf8).Replace('marketplace', $db)
        Invoke-TestSql $schema
        Invoke-TestSql (Get-Content database/seeds.sql -Raw -Encoding utf8).Replace('USE marketplace;', "USE $db;")
        Invoke-TestSql "USE $db; DROP TABLE login_attempt; ALTER TABLE user DROP COLUMN google_sub, DROP COLUMN username_changed_at; ALTER TABLE market_order DROP INDEX idx_order_due, DROP COLUMN payment_due_at;
            INSERT INTO market_order(product_id,buyer_id,seller_id,status,payment_method,quantity,unit_price,item_amount,accepted_at)
            SELECT product_id,buyer_id,seller_id,'PENDING_PAYMENT','COD',1,1,1,NOW()-INTERVAL 1 HOUR FROM market_order LIMIT 1;"
        foreach ($file in Get-ChildItem database/migrations/*.sql | Sort-Object Name) {
            Invoke-TestSql ("USE $db;" + (Get-Content $file -Raw -Encoding utf8).Replace('USE marketplace;', "USE $db;"))
        }
        mvn -q test "-Dspring.profiles.active=dev"
        if ($LASTEXITCODE) { throw "Tests failed" }
    } finally {
        Invoke-TestSql "DROP DATABASE $db;"
    }
} finally {
    $env:DB_URL = $original
    $env:MYSQL_PWD = $oldPassword
    Pop-Location
}
