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
        # Recreate the schema just before 007 and validate the upgrade before inserting staff fixtures.
        Invoke-TestSql "USE $db; DROP TABLE moderation_penalty;
            ALTER TABLE order_dispute DROP FOREIGN KEY fk_dispute_investigator, DROP COLUMN investigator_id,
                DROP COLUMN assigned_at, DROP COLUMN recommendation, DROP COLUMN evidence_request, DROP COLUMN awaiting_evidence;
            ALTER TABLE product DROP COLUMN moderation_hold;
            ALTER TABLE review DROP COLUMN hidden;
            ALTER TABLE support_ticket DROP COLUMN assigned_at;
            ALTER TABLE report DROP COLUMN assigned_at, MODIFY status ENUM('PENDING','IN_PROGRESS','RESOLVED','DISMISSED') NOT NULL DEFAULT 'PENDING';
            ALTER TABLE user MODIFY role ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT';"
        Invoke-TestSql ("USE $db;" + (Get-Content database/migrations/007_moderator.sql -Raw -Encoding utf8))
        Invoke-TestSql (Get-Content database/seeds.sql -Raw -Encoding utf8).Replace('USE marketplace;', "USE $db;")
        $legacy = @(Get-ChildItem database/migrations/00[1-5]_*.sql | Sort-Object Name)
        if ($legacy.Count -eq 5) {
            Invoke-TestSql "USE $db; ALTER TABLE market_order DROP INDEX idx_order_due, DROP COLUMN payment_due_at;
                INSERT INTO market_order(product_id,buyer_id,seller_id,status,payment_method,quantity,unit_price,item_amount,accepted_at)
                SELECT product_id,buyer_id,seller_id,'PENDING_PAYMENT','COD',1,1,1,NOW()-INTERVAL 1 HOUR FROM market_order LIMIT 1;"
            Invoke-TestSql ("USE $db;" + (Get-Content $legacy[1] -Raw -Encoding utf8).Replace('USE marketplace;', "USE $db;"))
        } else {
            Write-Warning "Legacy migrations unavailable. Using the migrated payment deadline fixture."
            Invoke-TestSql "USE $db; INSERT INTO market_order(product_id,buyer_id,seller_id,status,payment_method,quantity,unit_price,item_amount,accepted_at,payment_due_at)
                SELECT product_id,buyer_id,seller_id,'PENDING_PAYMENT','COD',1,1,1,NOW()-INTERVAL 1 HOUR,NOW()-INTERVAL 30 MINUTE FROM market_order LIMIT 1;"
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
