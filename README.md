# VKU Student Marketplace

Ứng dụng Spring Boot dùng Java 25+, Maven và MySQL 8.0.45. Chạy lệnh từ thư mục gốc.

## Database mới

Dùng tài khoản quản trị để tạo database và hai tài khoản riêng. Ví dụ dưới đây dùng MySQL cục bộ. Thay host theo hạ tầng và lưu hai mật khẩu ngẫu nhiên do MySQL trả về ở nơi riêng.

~~~sql
CREATE DATABASE marketplace CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'market_migrate'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
CREATE USER 'market_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT CREATE, ALTER, INDEX, REFERENCES, TRIGGER, SELECT, INSERT, UPDATE, DELETE
  ON marketplace.* TO 'market_migrate'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON marketplace.* TO 'market_app'@'localhost';
~~~

Trong mysql client đăng nhập bằng market_migrate, chạy 'SOURCE database/schema.sql'. Schema đã chứa các migration. Chỉ chạy SOURCE database/seeds.sql ở dev vì tệp có tài khoản demo và mật khẩu công khai. Trước khi mở prod, kiểm tra truy vấn sau trả về 0 dòng.

~~~sql
SELECT user_id, username FROM user WHERE username IN
('minh_anh_mau','gia_huy_mau','thao_nguyen_mau','quan_tri_mau');
~~~

## Database cũ

Sao lưu, tạm ngừng ghi và chọn USE marketplace. Chạy các tệp chưa áp dụng trong database/migrations theo thứ tự sau.

1. 001_order_notification_read.sql
2. Trước khi chạy 002_order_payment_deadline.sql, chạy riêng phần SET và hai truy vấn SELECT đầu tệp. Nếu đổi hạn mặc định, đặt SET @payment_minutes = 30 với số phút tương ứng trong cùng phiên. Rà soát số đơn sẽ hết hạn ngay. Với đơn thiếu accepted_at, xác minh và bổ sung thời điểm thật trước khi tiếp tục. Migration để hạn NULL nếu thiếu mốc, máy chủ từ chối thanh toán và job bỏ qua những dòng này. Sau khi rà soát, chạy tệp 002 một lần.
3. 003_login_attempt_limits.sql
4. 004_google_identity.sql cho định danh Google và lịch sử đổi username.

Khởi động lại sau khi hoàn tất. Job xử lý tối đa 100 đơn mỗi lượt, nghỉ 60 giây giữa hai lượt. Mã thanh toán có hiệu lực tối đa 10 phút và không kéo dài hạn đơn.

## Chạy ứng dụng

Cấu hình biến môi trường cho tiến trình Java. Chạy mvn spring-boot:run hoặc mvn package rồi java -jar target/student-marketplace-0.1.0-SNAPSHOT.jar.

| Biến | Giá trị |
| --- | --- |
| SPRING_PROFILES_ACTIVE | dev mặc định, đặt prod khi triển khai |
| DB_URL | JDBC URL trỏ tới marketplace. Dev mặc định jdbc:mysql://localhost:3306/marketplace?useSSL=false&serverTimezone=UTC |
| DB_USER, DB_PASSWORD | Tài khoản ứng dụng. Dev mặc định root với mật khẩu trống. Prod từ chối root |
| RESEND_API_KEY, REGISTRATION_EMAIL_FROM | Khóa Resend và địa chỉ gửi đã xác minh |
| MARKETPLACE_PAYMENT_KEY | Khóa bí mật ngẫu nhiên, giữ nguyên qua các lần khởi động và dùng chung trên mọi bản sao |
| REGISTRATION_EMAIL_VERIFICATION_ENABLED | Bật xác minh bằng true ở dev. Prod luôn yêu cầu xác minh |

Prod bắt buộc đủ ba biến DB, hai biến mail và khóa thanh toán. Dùng HTTPS cùng miền, trực tiếp hoặc qua proxy. Cookie phiên có Secure, HttpOnly và SameSite=Lax. Dev không cấp khóa sẽ tạo khóa tạm nên mã cũ mất hiệu lực sau khi khởi động lại.

Các thuộc tính trong src/main/resources/application.properties có thể ghi đè bằng tham số Java như --marketplace.payment-minutes=30. Giới hạn mặc định là 5 lần sai theo tài khoản và 30 theo IP trong 600 giây, chặn 60 giây. Điều chỉnh marketplace.login.account-limit, marketplace.login.ip-limit, marketplace.login.window-seconds và marketplace.login.block-seconds theo dữ liệu thực tế tại trường. Ứng dụng dùng getRemoteAddr(). Mặc định không bật xử lý header chuyển tiếp. Nếu dùng proxy, chỉ bật xử lý ở container với danh sách proxy tin cậy cụ thể và cấu hình proxy ghi đè header từ bên ngoài. Nếu chưa cấu hình, các máy sau cùng proxy sẽ dùng chung hạn mức.

## Kiểm thử tích hợp

Dùng PowerShell 7 và MySQL cục bộ cổng 3306. Đặt DB_USER và DB_PASSWORD cho tài khoản kiểm thử có quyền tạo và xóa database tạm, tạo bảng và trigger. Chạy ở dev.

~~~powershell
./database/test.ps1 -Mysql 'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe'
~~~

Script tạo database market_test_ với hậu tố ngẫu nhiên, kiểm tra schema mới, dựng trạng thái trước migration 002, chạy migration và MockMvc, rồi xóa database tạm. Chạy riêng mvn test sẽ bỏ qua bộ tích hợp nếu DB_URL không khớp database thử nghiệm.

## Đăng nhập Google VKU

MARKETPLACE_AUTH_MODE mặc định là local. Dùng hybrid để thử Google song song với mật khẩu sinh viên. Khi chuyển sang google, ứng dụng tắt đăng ký và đăng nhập bằng mật khẩu cho sinh viên trên giao diện và API. Quản trị viên vẫn đăng nhập bằng mật khẩu ở /login. Các biến bắt buộc của prod vẫn áp dụng.

1. Trong Google Cloud Console, cấu hình Google Auth Platform và thêm tài khoản VKU thử nghiệm nếu cần. Tạo OAuth client loại Web application.
2. Thêm URI chuyển hướng http://localhost:8080/login/oauth2/code/google cho dev và https://ten-mien-cua-ban/login/oauth2/code/google cho prod. Đảm bảo host và giao thức khớp địa chỉ truy cập thực tế.
3. Cấp GOOGLE_CLIENT_ID và GOOGLE_CLIENT_SECRET qua môi trường, đặt MARKETPLACE_AUTH_MODE=hybrid và khởi động lại. Không đưa secret vào Git. Khi có nhiều bản sao, giữ các yêu cầu cùng phiên trên một bản sao hoặc dùng kho phiên chung.
4. Mở /login hoặc /register, chọn Google VKU. Kiểm tra tài khoản mới, tài khoản cũ, email ngoài trường và quản trị viên trước khi chuyển sang google.

Spring Security xử lý OpenID Connect. Ứng dụng kiểm tra email đã xác minh, đuôi @vku.udn.vn và hd bằng vku.udn.vn. Khi đăng nhập lại, định danh sub phải khớp. Nếu đã có tài khoản sinh viên cùng email chưa liên kết, cần nhập mật khẩu hiện tại để xác nhận. Tham khảo [Google OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect).

Phiên tạm có hiệu lực 15 phút. Tài khoản mới và hồ sơ được ghi cùng nhau sau khi hoàn thành biểu mẫu. Username ban đầu lấy từ phần trước @, tối đa 100 ký tự, thêm hậu tố ngẫu nhiên nếu trùng. Đổi tên tại /student-profile. Lần đầu được đổi ngay, các lần sau cách nhau ít nhất 30 ngày theo giờ MySQL. Đổi tên không thay đổi liên kết Google.

Kiểm thử tự động dùng ID token mô phỏng sau bước xác thực. Đăng nhập thật cần OAuth client và tài khoản Google của trường.
