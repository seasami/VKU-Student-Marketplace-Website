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
        $seed = (Get-Content database/seeds.sql -Raw -Encoding utf8).Replace('USE marketplace;', "USE $db;")
        Invoke-TestSql $seed
        # The seed is idempotent, but reconstruct the pre-007 role set before replaying the migration.
        Invoke-TestSql "USE $db; DELETE FROM user WHERE role='MODERATOR';
            DROP TABLE moderator;
            ALTER TABLE admin DROP FOREIGN KEY fk_admin_profile_user, DROP CHECK chk_admin_role,
                DROP COLUMN profile_role, ADD CONSTRAINT fk_admin_user FOREIGN KEY (user_id) REFERENCES user(user_id) ON DELETE CASCADE;
            ALTER TABLE report DROP FOREIGN KEY fk_report_handler_user,
                ADD CONSTRAINT fk_report_handler FOREIGN KEY (handled_by) REFERENCES admin(user_id) ON DELETE SET NULL;
            ALTER TABLE support_ticket DROP FOREIGN KEY fk_support_ticket_admin_user,
                ADD CONSTRAINT fk_support_ticket_admin FOREIGN KEY (assigned_admin_id) REFERENCES admin(user_id) ON DELETE SET NULL;
            DROP TABLE moderation_penalty;
            ALTER TABLE order_dispute DROP FOREIGN KEY fk_dispute_investigator_user, DROP COLUMN investigator_id,
                DROP COLUMN assigned_at, DROP COLUMN recommendation, DROP COLUMN evidence_request, DROP COLUMN awaiting_evidence;
            ALTER TABLE product DROP COLUMN moderation_hold;
            ALTER TABLE review DROP COLUMN hidden;
            ALTER TABLE support_ticket DROP COLUMN assigned_at;
            ALTER TABLE report DROP COLUMN assigned_at, MODIFY status ENUM('PENDING','IN_PROGRESS','RESOLVED','DISMISSED') NOT NULL DEFAULT 'PENDING';
            ALTER TABLE user MODIFY role ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT';"
        Invoke-TestSql ("USE $db;" + (Get-Content database/migrations/007_moderator.sql -Raw -Encoding utf8))
        Invoke-TestSql $seed.Replace('INSERT INTO moderator(user_id,fullname,gender,dob,moderator_code,department,phone)',
            'INSERT INTO admin(user_id,fullname,gender,dob,admin_code,department,phone)')
        Invoke-TestSql "USE $db;
            SET @mod = (SELECT user_id FROM user WHERE username='mod');
            SET @student = (SELECT buyer_id FROM market_order LIMIT 1);
            INSERT INTO report(reporter_id,target_type,target_user_id,reason,handled_by,status)
              VALUES (@student,'USER',@student,'migration-009',@mod,'RESOLVED');
            INSERT INTO support_ticket(requester_id,assigned_admin_id,subject,description,status)
              VALUES (@student,@mod,'migration-009','test','CLOSED');
            INSERT INTO order_dispute(order_id,opened_by,reason,evidence,investigator_id,decision,decided_at)
              SELECT order_id,buyer_id,'migration-009','test',@mod,'DISMISS',NOW() FROM market_order LIMIT 1;"
        Invoke-TestSql ("USE $db;" + (Get-Content database/migrations/009_moderator_profile.sql -Raw -Encoding utf8))
        Invoke-TestSql "USE $db;
            CREATE TEMPORARY TABLE migration_check (ok INT NOT NULL CHECK (ok=1));
            INSERT INTO migration_check SELECT COUNT(*) FROM moderator m JOIN user u USING(user_id)
              JOIN report r ON r.handled_by=u.user_id AND r.reason='migration-009'
              JOIN support_ticket t ON t.assigned_admin_id=u.user_id AND t.subject='migration-009'
              JOIN order_dispute d ON d.investigator_id=u.user_id AND d.reason='migration-009'
              WHERE u.username='mod' AND m.moderator_code='MOD-DEMO' AND m.phone='0900000998'
              AND NOT EXISTS (SELECT 1 FROM admin a WHERE a.user_id=m.user_id);
            DELETE FROM order_dispute WHERE reason='migration-009';
            DELETE FROM support_ticket WHERE subject='migration-009';
            DELETE FROM report WHERE reason='migration-009';"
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
