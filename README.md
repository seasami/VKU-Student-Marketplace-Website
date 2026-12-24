# VKU Student Marketplace

Sàn giao dịch dành cho sinh viên VKU. Sinh viên đăng tin, tìm sản phẩm, trao đổi qua tin nhắn, đặt hàng và đánh giá giao dịch. Moderator xử lý nội dung và báo cáo. Admin quản lý tài khoản, danh mục, tranh chấp và thống kê.

## Đăng nhập và phân quyền

| Đối tượng | Cổng đăng nhập | Phương thức |
| --- | --- | --- |
| Sinh viên mới | [/login](http://localhost:8080/login) | Google VKU |
| Sinh viên đã có mật khẩu | [/internal/login](http://localhost:8080/internal/login) | Tên người dùng và mật khẩu cũ |
| Moderator và Admin | [/internal/login](http://localhost:8080/internal/login) | Tên người dùng và mật khẩu nội bộ |

**Google chỉ dành cho sinh viên.** Chọn **Tiếp tục với Google** để đăng ký hoặc đăng nhập. Hệ thống kiểm tra email đã xác minh, đuôi `@vku.udn.vn` và tổ chức Google `vku.udn.vn`. Đường dẫn cũ `/register` chuyển về `/login`.

- **Lần đầu đăng ký** — Hoàn thiện hồ sơ trong 15 phút sau khi xác thực Google. Tài khoản và hồ sơ được tạo cùng lúc khi lưu thành công. Tài khoản mới không có mật khẩu đăng nhập.
- **Tài khoản cũ** — Nếu email đã tồn tại, xác nhận mật khẩu hiện tại để liên kết Google hoặc mở Cài đặt tài khoản sau khi đăng nhập. Sau khi liên kết, bạn có thể dùng Google tại `/login` hoặc tiếp tục dùng mật khẩu tại `/internal/login`. Sinh viên đã liên kết và có mật khẩu có thể đặt lại mật khẩu qua Google trong Cài đặt.
- **Tên người dùng** — Được đổi lần đầu ngay khi đủ điều kiện, các lần tiếp theo cách nhau ít nhất 30 ngày. Đổi tên không thay đổi liên kết Google.
- **Nhân sự** — Admin cấp tài khoản cho Admin và Moderator. Hai vai trò có hồ sơ riêng và lần lượt truy cập `/admin` và `/moderator`. Cổng nội bộ không hỗ trợ tự đăng ký hoặc đăng nhập bằng Google.

## Cài đặt tại máy cá nhân

Cần JDK 25, Maven và PostgreSQL 17. Dùng PowerShell 7 nếu chạy bộ kiểm thử tích hợp.

### 1. Khởi tạo PostgreSQL

Dùng database PostgreSQL trống. Các tệp MySQL cũ ở thư mục `database/` được giữ để tham khảo. Không chạy chúng trên PostgreSQL. Ứng dụng không tự chuyển dữ liệu MySQL.

```powershell
createdb -U postgres marketplace
psql -U postgres -d marketplace -X -1 -v ON_ERROR_STOP=1 -f database/postgresql/schema.sql
# Chỉ chạy dòng sau ở local vì mật khẩu mẫu được công khai
psql -U postgres -d marketplace -X -1 -v ON_ERROR_STOP=1 -f database/postgresql/seeds.sql
```

Khi dùng database demo riêng, có thể tạo `admin_demo` bằng `psql -X -d marketplace -f database/postgresql/demo-admin.sql` sau khi đặt biến môi trường `DEMO_ADMIN_BCRYPT` thành hash bcrypt $2a$ cost 10–14 của mật khẩu riêng. Script không thay mật khẩu hay nâng quyền tài khoản có sẵn. Đăng nhập ở `/internal/login`. Không nạp dữ liệu mẫu local lên dịch vụ công khai.

| Tài khoản thử | Vai trò | Mật khẩu công khai |
| --- | --- | --- |
| `gia_huy_mau` | Sinh viên cũ | `ChoSinhVien2026!` |
| `mod` | Moderator | `password123` |
| `quan_tri_mau` | Admin | `ChoSinhVien2026!` |

Không nạp dữ liệu mẫu trên hệ thống thật.

### Kết nối Aiven từ máy cá nhân

Dùng PowerShell 7, Docker Desktop và Maven. Tải CA certificate của dịch vụ từ Aiven Console, lưu bên ngoài repo. Thay tên máy chủ bằng giá trị Host, không dán Service URI chứa mật khẩu.

```powershell
$server = Read-Host 'Aiven Host'
$ca = "$HOME/Downloads/ca.pem"
./scripts/aiven.ps1 Init -Server $server -CaFile $ca
./scripts/aiven.ps1 Check -Server $server -CaFile $ca
./scripts/aiven.ps1 Run -Server $server -CaFile $ca
```

Script dùng `defaultdb`, cổng mặc định 20421 (đổi bằng `-Port`) và xác minh chứng chỉ cùng tên máy chủ bằng `verify-full`. Chạy `Init` đúng một lần trên dịch vụ mới. Nhập mật khẩu `avnadmin` khi psql yêu cầu, sau đó nhập hai lần mật khẩu mới cho `market_app`. Schema `marketplace` và role được tạo trong một giao dịch. Nếu đã khởi tạo thành công nhưng bước đặt mật khẩu bị ngắt, dùng `Password` thay cho `Init` trên chính dịch vụ đó.

`Check` và `Run` dùng mật khẩu `market_app`. Script đặt `DB_URL`, `DB_USER`, `DB_PASSWORD` và `DB_POOL_SIZE=2` trong phiên chạy rồi khôi phục khi thoát. Ứng dụng chạy ở `127.0.0.1:8080`, profile dev. Các job định kỳ có thể ghi vào database đang kết nối. Chỉ dùng database demo. Không đưa password, khóa API hay Service URI vào Git hoặc Dockerfile.

Khi tạo admin demo bằng tài khoản quản trị trên Aiven, đặt `SET search_path = marketplace;` trong cùng phiên psql trước khi chạy `demo-admin.sql`. Không nạp `seeds.sql` lên Aiven.

### 2. Cấu hình Google và môi trường

Tạo OAuth client loại Web application. Đăng ký URI chuyển hướng `http://localhost:8080/login/oauth2/code/google`. Khi triển khai, dùng địa chỉ HTTPS thực tế với cùng đường dẫn. Tên miền và cổng phải khớp với địa chỉ mở trên trình duyệt.

Ở môi trường `dev`, Spring Boot tự đọc tệp `.env` cạnh `pom.xml`. Nếu đã có tệp này, chỉ cần chạy Maven từ thư mục gốc. Khi cài mới, tạo `.env` theo định dạng Java Properties, mỗi dòng một cặp `TÊN=giá_trị`, không bọc giá trị trong dấu nháy.

```properties
GOOGLE_CLIENT_ID=your-client-id
GOOGLE_CLIENT_SECRET=your-client-secret
```

Thay hai giá trị mẫu bằng thông tin OAuth thực tế. Có thể thêm bốn biến EmailJS vào cùng tệp. Git bỏ qua `.env`. Các biến `DB_*` và `MARKETPLACE_PAYMENT_KEY` được đọc trực tiếp từ môi trường hệ điều hành. Khi chạy `prod`, cung cấp toàn bộ cấu hình qua biến môi trường.

| Biến | Cách sử dụng |
| --- | --- |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Bắt buộc khi khởi động ứng dụng, kể cả ở dev |
| `SPRING_PROFILES_ACTIVE` | Mặc định `dev`. Dùng `prod` khi triển khai |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Dev mặc định dùng PostgreSQL localhost cổng 5432, database `marketplace`, tài khoản `postgres`. Đặt mật khẩu qua môi trường. Prod yêu cầu đủ ba biến và từ chối `postgres`, `avnadmin` |
| `DB_POOL_SIZE` | Tối đa 4 kết nối mỗi instance theo mặc định. Chừa kết nối cho quản trị và các instance khác |
| `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`, `EMAILJS_PUBLIC_KEY`, `EMAILJS_PRIVATE_KEY` | Gửi mã đặt lại mật khẩu nội bộ. Bắt buộc ở prod. Template nhận `{{to_email}}`, `{{purpose}}`, `{{code}}`, `{{minutes}}` |
| `MARKETPLACE_PAYMENT_KEY` | Khóa thanh toán cố định và dùng chung giữa các máy chủ. Bắt buộc ở prod. Nếu bỏ trống ở dev, mã cũ mất hiệu lực khi khởi động lại |

### 3. Chạy ứng dụng

```powershell
mvn spring-boot:run
```

Mở [trang chủ](http://localhost:8080/). Để đóng gói và chạy từ JAR, dùng hai lệnh sau.

```powershell
mvn package
java -jar target/student-marketplace-0.1.0-SNAPSHOT.jar
```

Ở prod, dùng HTTPS để cookie phiên hoạt động. Nếu triển khai nhiều máy chủ, giữ các yêu cầu trong cùng phiên trên một máy chủ hoặc dùng kho phiên chung. Chỉ tin cậy header chuyển tiếp từ proxy đã cấu hình.

## Cấu trúc dự án

Ứng dụng dùng Spring Boot, Spring MVC, Spring Security, Thymeleaf và JDBC.

| Thư mục | Nội dung |
| --- | --- |
| `src/main/java/com/studentmarketplace/controllers` | Trang MVC và API |
| `src/main/java/com/studentmarketplace/services` | Quy tắc nghiệp vụ, xác thực và phân quyền |
| `src/main/java/com/studentmarketplace/models` | Đối tượng dữ liệu |
| `src/main/java/com/studentmarketplace/repositories` | Truy vấn PostgreSQL |
| `src/main/resources/templates`, `static` | Giao diện Thymeleaf, CSS, JavaScript và ảnh |
| `database` | Cấu trúc bảng và dữ liệu mẫu |
| `scripts/test.ps1` | Chạy kiểm thử trên database PostgreSQL tạm |
| `uploads` | Tệp người dùng tải lên. Sao lưu cùng database |

`StudentProfileService` quản lý hồ sơ, khoa và tên người dùng. `ModeratorProfileService` quản lý hồ sơ kiểm duyệt viên. `AdminProfileService` xử lý việc xem và cập nhật hồ sơ cá nhân của quản trị viên. `AdministrationService` quản lý tài khoản, danh mục, kiểm duyệt tin đăng và tự động mở khóa tài khoản khi hết hạn.

`ModeratorProfileController` hiển thị hồ sơ tại `GET /moderator/profile`, đọc hồ sơ của người đang đăng nhập qua `GET /api/moderators/me` và cập nhật qua `PUT /api/moderators/{id}/profile`. `ModeratorController` phụ trách bảng điều khiển, thông báo và các tác vụ kiểm duyệt. Khi hồ sơ chưa hoàn tất, bảng điều khiển chuyển người dùng đến trang hồ sơ.

## Kiểm thử

Chạy `./scripts/test.ps1` từ thư mục gốc bằng PowerShell 7 với Docker đang chạy. Thêm `-Java25Docker` để chạy Maven bằng JDK 25 trong container. Script tạo PostgreSQL 17 tạm, nạp schema và dữ liệu mẫu rồi dừng container sau khi kiểm thử. Chạy riêng `mvn test` có thể bỏ qua các bài cần PostgreSQL. Kiểm thử Google dùng dữ liệu xác thực mô phỏng. Để kiểm tra đăng nhập thực tế cần OAuth client và tài khoản Google của trường.
