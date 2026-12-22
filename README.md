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

Cần JDK 25, Maven và MySQL 8.0. Dùng PowerShell 7 nếu chạy bộ kiểm thử tích hợp.

### 1. Khởi tạo MySQL

Với database **mới**, mở MySQL Client từ thư mục gốc dự án và chạy lệnh sau.

```sql
SOURCE database/schema.sql;
```

Nếu đã có database `marketplace` cập nhật, bỏ qua bước tạo bảng. Không chạy lại schema trên dữ liệu hiện có.

Ở môi trường phát triển, chạy `SOURCE database/seeds.sql;` sau khi tạo bảng để nạp cả dữ liệu cơ bản và mở rộng. Tệp này bao gồm tài khoản mẫu, sản phẩm, đơn hàng, đánh giá, tranh chấp và yêu cầu hỗ trợ. Nếu gặp lỗi, dừng và ngắt kết nối để hủy giao dịch đang mở.

| Tài khoản thử | Vai trò | Mật khẩu công khai |
| --- | --- | --- |
| `gia_huy_mau` | Sinh viên cũ | `ChoSinhVien2026!` |
| `mod` | Moderator | `password123` |
| `quan_tri_mau` | Admin | `ChoSinhVien2026!` |

Không nạp dữ liệu mẫu trên hệ thống thật.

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
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Dev mặc định dùng MySQL localhost cổng 3306, database `marketplace`, tài khoản root và mật khẩu trống. Prod yêu cầu đủ ba biến và từ chối root |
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
| `src/main/java/com/studentmarketplace/repositories` | Truy vấn MySQL |
| `src/main/resources/templates`, `static` | Giao diện Thymeleaf, CSS, JavaScript và ảnh |
| `database` | Cấu trúc bảng và dữ liệu mẫu |
| `scripts/test.ps1` | Chạy kiểm thử trên database MySQL tạm |
| `uploads` | Tệp người dùng tải lên. Sao lưu cùng database |

`StudentProfileService` quản lý hồ sơ, khoa và tên người dùng. `ModeratorProfileService` quản lý hồ sơ kiểm duyệt viên. `AdminProfileService` xử lý việc xem và cập nhật hồ sơ cá nhân của quản trị viên. `AdministrationService` quản lý tài khoản, danh mục, kiểm duyệt tin đăng và tự động mở khóa tài khoản khi hết hạn.

`ModeratorProfileController` hiển thị hồ sơ tại `GET /moderator/profile`, đọc hồ sơ của người đang đăng nhập qua `GET /api/moderators/me` và cập nhật qua `PUT /api/moderators/{id}/profile`. `ModeratorController` phụ trách bảng điều khiển, thông báo và các tác vụ kiểm duyệt. Khi hồ sơ chưa hoàn tất, bảng điều khiển chuyển người dùng đến trang hồ sơ.

## Kiểm thử

Chạy từ thư mục gốc bằng PowerShell 7. Đặt `DB_USER` và `DB_PASSWORD` cho tài khoản MySQL cục bộ có quyền tạo database, bảng, trigger và xóa database tạm.

```powershell
./scripts/test.ps1 -Mysql 'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe'
```

Script tạo database riêng với tên ngẫu nhiên, nạp schema và dữ liệu mẫu, chạy Maven rồi xóa database tạm. Chạy riêng `mvn test` có thể bỏ qua các bài kiểm thử cần MySQL. Kiểm thử Google dùng dữ liệu xác thực mô phỏng. Để kiểm tra đăng nhập thực tế cần OAuth client và tài khoản Google của trường.
