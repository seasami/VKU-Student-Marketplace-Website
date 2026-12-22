-- Chỉ chạy ở dev. Có tài khoản demo dùng mật khẩu công khai.
-- Dữ liệu mẫu cho môi trường phát triển. Chạy sau database/schema.sql.
-- Mật khẩu các tài khoản mẫu trừ mod: ChoSinhVien2026!
USE marketplace;
SET NAMES utf8mb4;

START TRANSACTION;

SET @mat_khau_mau = '$2a$10$quDUKFOZozu6PG.mOXC2R.gR0G/BVtby/Otnrip/GLhliPOqcZWF6';
SET @luc_tao_du_lieu = '2026-12-01 08:00:00';

INSERT INTO user (username, email, password_hash, role, created_at, updated_at)
SELECT mau.ten_dang_nhap, mau.email, @mat_khau_mau, mau.vai_tro, @luc_tao_du_lieu, @luc_tao_du_lieu
FROM (
  SELECT 'minh_anh_mau' AS ten_dang_nhap, 'minh.anh@example.com' AS email, 'STUDENT' AS vai_tro
  UNION ALL SELECT 'gia_huy_mau', 'gia.huy@example.com', 'STUDENT'
  UNION ALL SELECT 'thao_nguyen_mau', 'thao.nguyen@example.com', 'STUDENT'
  UNION ALL SELECT 'quan_tri_mau', 'quan.tri@example.com', 'ADMIN'
) AS mau
WHERE NOT EXISTS (
  SELECT 1 FROM user AS u
  WHERE u.username = mau.ten_dang_nhap AND u.email = mau.email AND u.role = mau.vai_tro
);

SET @minh_anh = (SELECT user_id FROM user WHERE email = 'minh.anh@example.com');
SET @gia_huy = (SELECT user_id FROM user WHERE email = 'gia.huy@example.com');
SET @thao_nguyen = (SELECT user_id FROM user WHERE email = 'thao.nguyen@example.com');
SET @quan_tri = (SELECT user_id FROM user WHERE email = 'quan.tri@example.com');

INSERT INTO student (user_id, fullname, gender, dob, student_code, faculty, major, phone, bio)
SELECT mau.ma_nguoi_dung, mau.ho_ten, mau.gioi_tinh, mau.ngay_sinh, mau.ma_sinh_vien,
       mau.khoa, mau.nganh, mau.dien_thoai, mau.gioi_thieu
FROM (
  SELECT @minh_anh AS ma_nguoi_dung, 'Nguyễn Minh Anh' AS ho_ten, 'FEMALE' AS gioi_tinh,
         '2005-04-12' AS ngay_sinh, 'MAU0000001' AS ma_sinh_vien, 'Khoa Khoa học máy tính' AS khoa,
         'Công nghệ thông tin' AS nganh, '0000000001' AS dien_thoai,
         'Mình thường trao đổi sách và đồ dùng học tập.' AS gioi_thieu
  UNION ALL SELECT @gia_huy, 'Trần Gia Huy', 'MALE', '2004-09-23', 'MAU0000002',
                   'Khoa Khoa học máy tính', 'Kỹ thuật phần mềm', '0000000002',
                   'Mình có thể giao đồ tại thư viện sau giờ học.'
  UNION ALL SELECT @thao_nguyen, 'Lê Thảo Nguyên', 'FEMALE', '2005-02-17', 'MAU0000003',
                   'Khoa Kinh tế số và Thương mại điện tử', 'Thương mại điện tử', '0000000003',
                   'Mình ưu tiên trao đổi trực tiếp trong khuôn viên trường.'
) AS mau
WHERE NOT EXISTS (SELECT 1 FROM student AS s WHERE s.user_id = mau.ma_nguoi_dung);

INSERT INTO `admin` (user_id, fullname, gender, dob, admin_code, department, phone)
SELECT @quan_tri, 'Phạm Quỳnh Chi', 'FEMALE', '1998-08-08', 'QT-MAU-01',
       'Bộ phận hỗ trợ sinh viên', '0000000004'
WHERE NOT EXISTS (SELECT 1 FROM `admin` WHERE user_id = @quan_tri);

-- Danh mục cấp một.
INSERT INTO category (parent_id, category_name, description, created_at)
SELECT NULL, mau.ten, mau.mo_ta, @luc_tao_du_lieu
FROM (
  SELECT 'Thiết bị điện tử' AS ten, 'Thiết bị điện tử và phụ kiện.' AS mo_ta
  UNION ALL SELECT 'Sách và tài liệu học tập', 'Giáo trình, sách tham khảo và tài liệu học tập.'
  UNION ALL SELECT 'Thời trang', 'Quần áo, giày dép và phụ kiện thời trang.'
  UNION ALL SELECT 'Đồ dùng sinh hoạt', 'Nội thất, đồ gia dụng và vật dụng hằng ngày.'
  UNION ALL SELECT 'Thể thao và dã ngoại', 'Dụng cụ tập luyện và đồ dùng dã ngoại.'
  UNION ALL SELECT 'Phương tiện', 'Xe đạp, xe máy và phụ kiện đi kèm.'
  UNION ALL SELECT 'Dịch vụ', 'Dịch vụ do sinh viên cung cấp.'
  UNION ALL SELECT 'Khác', 'Các mặt hàng thuộc nhóm khác.'
) AS mau
WHERE NOT EXISTS (
  SELECT 1 FROM category AS c WHERE c.parent_id IS NULL AND c.category_name = mau.ten
);

-- Danh mục cấp hai.
INSERT INTO category (parent_id, category_name, description, created_at)
SELECT cha.category_id, mau.ten, mau.mo_ta, @luc_tao_du_lieu
FROM (
  SELECT 'Thiết bị điện tử' AS ten_cha, 'Máy tính xách tay' AS ten, 'Máy tính xách tay phục vụ học tập và làm việc.' AS mo_ta
  UNION ALL SELECT 'Thiết bị điện tử', 'Điện thoại và máy tính bảng', 'Điện thoại thông minh và máy tính bảng.'
  UNION ALL SELECT 'Thiết bị điện tử', 'Phụ kiện máy tính', 'Bàn phím, chuột, màn hình và phụ kiện.'
  UNION ALL SELECT 'Thiết bị điện tử', 'Thiết bị điện tử khác', 'Các thiết bị điện tử thuộc nhóm khác.'
  UNION ALL SELECT 'Sách và tài liệu học tập', 'Giáo trình', 'Giáo trình đại học và sách theo học phần.'
  UNION ALL SELECT 'Sách và tài liệu học tập', 'Sách tham khảo', 'Sách đọc thêm và tài liệu bổ trợ.'
  UNION ALL SELECT 'Sách và tài liệu học tập', 'Ghi chép và tài liệu', 'Ghi chép, bài giảng và tài liệu ôn tập.'
  UNION ALL SELECT 'Thời trang', 'Quần áo', 'Quần áo mới và đã qua sử dụng.'
  UNION ALL SELECT 'Thời trang', 'Giày dép', 'Giày, dép và xăng đan.'
  UNION ALL SELECT 'Thời trang', 'Túi và phụ kiện', 'Túi xách, ba lô, ví và phụ kiện thời trang.'
  UNION ALL SELECT 'Đồ dùng sinh hoạt', 'Nội thất', 'Bàn, ghế, kệ và đồ nội thất.'
  UNION ALL SELECT 'Đồ dùng sinh hoạt', 'Đồ điện gia dụng', 'Quạt, đèn và đồ điện gia dụng.'
  UNION ALL SELECT 'Đồ dùng sinh hoạt', 'Vật dụng hằng ngày', 'Đồ dùng cá nhân và sinh hoạt.'
  UNION ALL SELECT 'Thể thao và dã ngoại', 'Dụng cụ thể thao', 'Dụng cụ tập luyện và thi đấu.'
  UNION ALL SELECT 'Thể thao và dã ngoại', 'Phụ kiện dã ngoại', 'Đồ dùng cắm trại và hoạt động ngoài trời.'
  UNION ALL SELECT 'Phương tiện', 'Xe đạp', 'Xe đạp mới và đã qua sử dụng.'
  UNION ALL SELECT 'Phương tiện', 'Xe máy', 'Xe máy và phụ kiện đi kèm.'
  UNION ALL SELECT 'Dịch vụ', 'Gia sư', 'Dạy kèm và hỗ trợ ôn tập.'
  UNION ALL SELECT 'Dịch vụ', 'Thiết kế và sáng tạo', 'Thiết kế đồ họa và các dịch vụ sáng tạo.'
  UNION ALL SELECT 'Dịch vụ', 'Dịch vụ công nghệ', 'Lập trình và hỗ trợ kỹ thuật.'
) AS mau
JOIN category AS cha ON cha.category_name = mau.ten_cha AND cha.parent_id IS NULL
WHERE NOT EXISTS (
  SELECT 1 FROM category AS con WHERE con.parent_id = cha.category_id AND con.category_name = mau.ten
);

INSERT INTO product (
  seller_id, category_id, title, description, price, stock_quantity, item_condition, status, created_at, updated_at
)
SELECT mau.ma_nguoi_ban, con.category_id, mau.tieu_de, mau.mo_ta, mau.gia, mau.ton_kho,
       mau.tinh_trang, mau.trang_thai, @luc_tao_du_lieu, @luc_tao_du_lieu
FROM (
  SELECT @minh_anh AS ma_nguoi_ban, 'Sách và tài liệu học tập' AS ten_cha, 'Giáo trình' AS ten_con,
         'Giáo trình Cơ sở dữ liệu' AS tieu_de, 'Sách còn nguyên trang, có gạch chân nhẹ ở hai chương đầu.' AS mo_ta,
         85000 AS gia, 0 AS ton_kho, 'GOOD' AS tinh_trang, 'SOLD' AS trang_thai
  UNION ALL SELECT @gia_huy, 'Thiết bị điện tử', 'Phụ kiện máy tính', 'Bàn phím có dây',
                   'Bàn phím còn đủ phím, có thể thử tại chỗ trước khi nhận.', 120000, 1, 'GOOD', 'ACTIVE'
  UNION ALL SELECT @thao_nguyen, 'Đồ dùng sinh hoạt', 'Đồ điện gia dụng', 'Đèn bàn học ba mức sáng',
                   'Đèn có ba mức sáng, kèm dây sạc và hộp.', 95000, 1, 'LIKE_NEW', 'ACTIVE'
  UNION ALL SELECT @minh_anh, 'Thời trang', 'Túi và phụ kiện', 'Ba lô đi học màu xanh',
                   'Ba lô có ngăn đựng máy tính, khóa kéo hoạt động tốt.', 150000, 1, 'GOOD', 'ACTIVE'
  UNION ALL SELECT @gia_huy, 'Thể thao và dã ngoại', 'Dụng cụ thể thao', 'Bộ cầu lông hai vợt',
                   'Gồm hai vợt và túi đựng. Tay cầm có dấu hiệu sử dụng.', 180000, 1, 'FAIR', 'ACTIVE'
  UNION ALL SELECT @thao_nguyen, 'Phương tiện', 'Xe đạp', 'Xe đạp đi học màu đen',
                   'Phanh và đèn hoạt động tốt, có thể chạy thử khi đến xem.', 750000, 1, 'GOOD', 'ACTIVE'
) AS mau
JOIN category AS cha ON cha.category_name = mau.ten_cha AND cha.parent_id IS NULL
JOIN category AS con ON con.parent_id = cha.category_id AND con.category_name = mau.ten_con
WHERE NOT EXISTS (
  SELECT 1 FROM product AS p WHERE p.seller_id = mau.ma_nguoi_ban AND p.title = mau.tieu_de
);

-- Ảnh minh họa của các tin đăng mẫu.
INSERT INTO product_image (product_id, storage_path, alt_text, sort_order)
SELECT p.product_id, CONCAT('/images/demo-listings/', mau.ten_tep), mau.mo_ta_anh, mau.thu_tu
FROM (
  SELECT 'gia_huy_mau' AS nguoi_ban, 'Bàn phím có dây' AS tieu_de, 'ban-phim-co-day.jpg' AS ten_tep,
         'Bàn phím màu đen với dây cắm' AS mo_ta_anh, 0 AS thu_tu
  UNION ALL SELECT 'minh_anh_mau', 'Ba lô đi học màu xanh', 'ba-lo-xanh.jpg', 'Ba lô màu xanh nhìn từ phía trước', 0
  UNION ALL SELECT 'thao_nguyen_mau', 'Đèn bàn học ba mức sáng', 'den-ban-trang.jpg', 'Đèn bàn màu trắng, dây sạc và hộp', 0
  UNION ALL SELECT 'gia_huy_mau', 'Bộ cầu lông hai vợt', 'cau-long-01.jpg', 'Hai vợt cầu lông và túi đựng', 0
  UNION ALL SELECT 'gia_huy_mau', 'Bộ cầu lông hai vợt', 'cau-long-02.jpg', 'Cận cảnh tay cầm của hai vợt cầu lông', 1
  UNION ALL SELECT 'thao_nguyen_mau', 'Xe đạp đi học màu đen', 'xe-dap-den-01.jpg', 'Toàn cảnh xe đạp đen nhìn ngang', 0
  UNION ALL SELECT 'thao_nguyen_mau', 'Xe đạp đi học màu đen', 'xe-dap-den-02.jpg', 'Xe đạp đen nhìn từ chính diện lệch góc', 1
  UNION ALL SELECT 'thao_nguyen_mau', 'Xe đạp đi học màu đen', 'xe-dap-den-03.jpg', 'Cận cảnh đèn và tay lái xe đạp đen', 2
) AS mau
JOIN user AS u ON u.username = mau.nguoi_ban
JOIN product AS p ON p.seller_id = u.user_id AND p.title = mau.tieu_de
WHERE NOT EXISTS (
  SELECT 1 FROM product_image AS i
  WHERE i.product_id = p.product_id AND i.storage_path = CONCAT('/images/demo-listings/', mau.ten_tep)
);

SET @giao_trinh = (
  SELECT MIN(product_id) FROM product WHERE seller_id = @minh_anh AND title = 'Giáo trình Cơ sở dữ liệu'
);
SET @ban_phim = (
  SELECT MIN(product_id) FROM product WHERE seller_id = @gia_huy AND title = 'Bàn phím có dây'
);
SET @den_ban = (
  SELECT MIN(product_id) FROM product WHERE seller_id = @thao_nguyen AND title = 'Đèn bàn học ba mức sáng'
);

INSERT INTO product_detail (product_id, specifications, condition_notes, meetup_area)
SELECT @den_ban, JSON_OBJECT('Mức sáng', 3, 'Màu sắc', 'Trắng'),
       'Bề mặt sạch, các mức sáng hoạt động bình thường.', 'Trước thư viện VKU'
WHERE NOT EXISTS (SELECT 1 FROM product_detail WHERE product_id = @den_ban);

INSERT INTO favorite (user_id, product_id)
SELECT mau.ma_nguoi_dung, mau.ma_san_pham
FROM (
  SELECT @minh_anh AS ma_nguoi_dung, @den_ban AS ma_san_pham
  UNION ALL SELECT @thao_nguyen, @ban_phim
) AS mau
WHERE NOT EXISTS (
  SELECT 1 FROM favorite AS f WHERE f.user_id = mau.ma_nguoi_dung AND f.product_id = mau.ma_san_pham
);

-- Giao dịch mẫu đã hoàn thành, thanh toán khi nhận hàng.
SET @luc_dat = '2026-12-02 09:00:00';
SET @luc_chap_nhan = '2026-12-02 09:15:00';
SET @luc_thanh_toan = '2026-12-02 16:29:00';
SET @luc_giao = '2026-12-02 16:30:00';
SET @luc_hoan_thanh = '2026-12-02 16:35:00';

INSERT INTO market_order (
  product_id, buyer_id, seller_id, status, payment_method, quantity, unit_price, item_amount,
  accepted_at, paid_at, buyer_confirmed_at, seller_confirmed_at, completed_at, created_at, updated_at
)
SELECT @giao_trinh, @gia_huy, @minh_anh, 'COMPLETED', 'COD', 1, 85000, 85000,
       @luc_chap_nhan, @luc_thanh_toan, @luc_giao, @luc_hoan_thanh, @luc_hoan_thanh, @luc_dat, @luc_hoan_thanh
WHERE NOT EXISTS (
  SELECT 1 FROM market_order
  WHERE product_id = @giao_trinh AND buyer_id = @gia_huy AND seller_id = @minh_anh AND created_at = @luc_dat
);

SET @don_hang = (
  SELECT MIN(order_id) FROM market_order
  WHERE product_id = @giao_trinh AND buyer_id = @gia_huy AND seller_id = @minh_anh AND created_at = @luc_dat
);

INSERT INTO order_status_history (order_id, changed_by, old_status, new_status, note, created_at)
SELECT @don_hang, mau.nguoi_doi, mau.trang_thai_cu, mau.trang_thai_moi, mau.ghi_chu, mau.thoi_diem
FROM (
  SELECT @gia_huy AS nguoi_doi, NULL AS trang_thai_cu, 'PENDING_SELLER' AS trang_thai_moi,
         'Người mua đặt giáo trình.' AS ghi_chu, @luc_dat AS thoi_diem
  UNION ALL SELECT @minh_anh, 'PENDING_SELLER', 'PENDING_PAYMENT', 'Người bán chấp nhận đơn.', @luc_chap_nhan
  UNION ALL SELECT @gia_huy, 'PENDING_PAYMENT', 'PAID_COD', 'Người mua thanh toán khi gặp mặt.', @luc_thanh_toan
  UNION ALL SELECT @gia_huy, 'PAID_COD', 'AWAITING_CONFIRMATION', 'Người mua xác nhận đã nhận sách.', @luc_giao
  UNION ALL SELECT @minh_anh, 'AWAITING_CONFIRMATION', 'COMPLETED', 'Người bán xác nhận đã giao sách.', @luc_hoan_thanh
) AS mau
WHERE NOT EXISTS (
  SELECT 1 FROM order_status_history AS h
  WHERE h.order_id = @don_hang AND h.new_status = mau.trang_thai_moi AND h.created_at = mau.thoi_diem
);

INSERT INTO conversation (product_id, buyer_id, seller_id, order_id, status, created_at, updated_at)
SELECT @giao_trinh, @gia_huy, @minh_anh, @don_hang, 'OPEN', @luc_dat, @luc_hoan_thanh
WHERE NOT EXISTS (
  SELECT 1 FROM conversation WHERE product_id = @giao_trinh AND buyer_id = @gia_huy AND seller_id = @minh_anh
);

SET @cuoc_tro_chuyen = (
  SELECT conversation_id FROM conversation
  WHERE product_id = @giao_trinh AND buyer_id = @gia_huy AND seller_id = @minh_anh
);

INSERT INTO message (conversation_id, buyer_id, seller_id, sender_id, body, sent_at, read_at)
SELECT @cuoc_tro_chuyen, @gia_huy, @minh_anh, mau.nguoi_gui, mau.noi_dung, mau.luc_gui, mau.luc_doc
FROM (
  SELECT @gia_huy AS nguoi_gui, 'Chiều nay mình nhận sách trước thư viện được không bạn?' AS noi_dung,
         '2026-12-02 09:05:00' AS luc_gui, '2026-12-02 09:12:00' AS luc_doc
  UNION ALL SELECT @minh_anh, 'Được nhé, mình mang sách đến lúc 16 giờ 30.',
                   '2026-12-02 09:16:00', '2026-12-02 09:20:00'
) AS mau
WHERE NOT EXISTS (
  SELECT 1 FROM message AS m
  WHERE m.conversation_id = @cuoc_tro_chuyen AND m.sender_id = mau.nguoi_gui
    AND m.sent_at = mau.luc_gui AND m.body = mau.noi_dung
);

INSERT INTO review (order_id, buyer_id, seller_id, reviewer_id, reviewee_id, rating, comment, created_at)
SELECT @don_hang, @gia_huy, @minh_anh, @gia_huy, @minh_anh, 5,
       'Sách đúng mô tả, bạn bán giao đúng giờ.', '2026-12-02 17:00:00'
WHERE NOT EXISTS (SELECT 1 FROM review WHERE order_id = @don_hang AND reviewer_id = @gia_huy);

COMMIT;

-- Local demonstration account only. Never replace an existing user's credentials.
START TRANSACTION;
INSERT INTO user(username,email,password_hash,role)
SELECT 'mod','mod@example.com','$2a$10$wy8Bna6tzdflNRpTPLRpE.V97kmOY.gVZCXVQYxR015nvdBxnr/x.','MODERATOR'
WHERE NOT EXISTS (SELECT 1 FROM user WHERE username='mod' OR email='mod@example.com');
INSERT INTO moderator(user_id,fullname,gender,dob,moderator_code,department,phone)
SELECT LAST_INSERT_ID(),'Kiểm duyệt viên mẫu','OTHER','2000-01-01','MOD-DEMO','Kiểm duyệt','0900000998'
WHERE ROW_COUNT()=1;
COMMIT;

-- Dữ liệu mở rộng cho dev. demo26_01 đến demo26_10 dùng mật khẩu mẫu ở đầu tệp.
START TRANSACTION;
SET @t = NOW();
SET @admin_id = (SELECT user_id FROM user WHERE username='quan_tri_mau' AND role='ADMIN');
SET @mod_id = (SELECT user_id FROM user WHERE username='mod' AND role='MODERATOR');

-- Chỉ tạo cả lô một lần. Không phục hồi hay ghi đè các bản ghi đã chỉnh sửa.
SET @run_demo = NOT EXISTS (SELECT 1 FROM user WHERE email LIKE 'demo26.%@example.com');
CREATE TEMPORARY TABLE demo_people (
  n INT PRIMARY KEY, fullname VARCHAR(80), gender VARCHAR(8), major VARCHAR(80), faculty VARCHAR(90)
);
INSERT INTO demo_people VALUES
(1,'Đặng Minh Khang','MALE','Kỹ thuật phần mềm','Khoa Khoa học máy tính'),
(2,'Phan Bảo Trân','FEMALE','Marketing số','Khoa Kinh tế số'),
(3,'Võ Đức Hải','MALE','Công nghệ thông tin','Khoa Khoa học máy tính'),
(4,'Lê Ngọc Linh','FEMALE','Khoa học dữ liệu','Khoa Trí tuệ nhân tạo và Khoa học dữ liệu'),
(5,'Nguyễn Quang Huy','MALE','Kỹ thuật máy tính','Khoa Kỹ thuật máy tính và Điện tử'),
(6,'Trương Thùy Dương','FEMALE','Thương mại điện tử','Khoa Kinh tế số'),
(7,'Bùi Anh Tuấn','MALE','Trí tuệ nhân tạo','Khoa Trí tuệ nhân tạo và Khoa học dữ liệu'),
(8,'Hồ Thanh Mai','FEMALE','Kỹ thuật phần mềm','Khoa Khoa học máy tính'),
(9,'Trần Quốc Bảo','MALE','Công nghệ thông tin','Khoa Khoa học máy tính'),
(10,'Đỗ Khánh Vy','FEMALE','Quản trị kinh doanh','Khoa Kinh tế số');

INSERT INTO user(username,email,password_hash,role,created_at,updated_at)
SELECT CONCAT('demo26_',LPAD(n,2,'0')), CONCAT('demo26.',n,'@example.com'),
       '$2a$10$quDUKFOZozu6PG.mOXC2R.gR0G/BVtby/Otnrip/GLhliPOqcZWF6','STUDENT',
       @t - INTERVAL 90 DAY + INTERVAL n HOUR, @t - INTERVAL 90 DAY + INTERVAL n HOUR
FROM demo_people WHERE @run_demo ORDER BY n;

CREATE TEMPORARY TABLE demo_users AS
SELECT d.*,u.user_id FROM demo_people d JOIN user u ON u.email=CONCAT('demo26.',d.n,'@example.com')
WHERE @run_demo;
INSERT INTO student(user_id,fullname,gender,dob,student_code,faculty,major,phone,bio)
SELECT user_id,fullname,gender,DATE_ADD('2003-10-12',INTERVAL (n*73) DAY),
       CONCAT('DEMO26',LPAD(n,4,'0')),faculty,major,CONCAT('00002600',LPAD(n,2,'0')),
       ELT(1+MOD(n,3),'Mình thường giao đồ ở thư viện sau giờ học.','Có thể hẹn xem đồ tại cổng trường.','Mình ở ký túc xá, tiện trao đổi vào buổi tối.')
FROM demo_users;

CREATE TEMPORARY TABLE demo_items (
  n INT PRIMARY KEY, category_name VARCHAR(100), title VARCHAR(160), price INT,
  quality VARCHAR(15), description VARCHAR(400), photo VARCHAR(80), rating INT, feedback VARCHAR(300)
);
INSERT INTO demo_items VALUES
(1,'Phụ kiện máy tính','Bàn phím USB cho phòng thực hành',125000,'GOOD','Bàn phím đủ phím số, dây dài 1,5 m. Có thể thử tại phòng máy.','ban-phim-co-day.jpg',5,'Gõ êm, đủ phím và nhận ngay khi cắm.'),
(2,'Túi và phụ kiện','Ba lô xanh đựng laptop 15 inch',195000,'LIKE_NEW','Ngăn laptop có đệm, hai ngăn nhỏ và quai điều chỉnh.','ba-lo-xanh.jpg',4,'Ngăn máy vừa vặn, khóa hơi cứng.'),
(3,'Đồ điện gia dụng','Đèn LED gập gọn cho bàn ký túc xá',110000,'LIKE_NEW','Ba mức sáng, kèm dây sạc USB và hộp.','den-ban-trang.jpg',5,'Đèn sáng đều, bạn bán hướng dẫn rất kỹ.'),
(4,'Dụng cụ thể thao','Cặp vợt cầu lông kèm túi',210000,'GOOD','Hai vợt đã căng dây, phù hợp tập ở sân trường.','cau-long-01.jpg',3,'Khung chắc nhưng cần thay quấn cán.'),
(5,'Xe đạp','Xe đạp đen có baga sau',850000,'GOOD','Lốp còn gai, đã chỉnh phanh và tra dầu xích.','xe-dap-den-01.jpg',5,'Cho mình đạp thử trước khi nhận, xe chạy nhẹ.'),
(6,'Giáo trình','Giáo trình cấu trúc dữ liệu và giải thuật',75000,'GOOD','Có ví dụ C++ và bài tập cuối chương, vài trang ghi chú bút chì.',NULL,4,'Nội dung đủ, ghi chú hữu ích.'),
(7,'Phụ kiện máy tính','Chuột không dây đầu thu USB',99000,'NEW','Chuột dùng pin AA, có đầu thu trong nắp lưng.',NULL,5,'Chuột nhạy, đóng gói cẩn thận.'),
(8,'Vật dụng hằng ngày','Bình giữ nhiệt inox 600 ml',135000,'NEW','Nắp vặn có gioăng và dây xách, màu bạc.',NULL,2,'Nắp bị rò nước khi để nghiêng, phản hồi hơi chậm.'),
(9,'Phụ kiện dã ngoại','Thảm picnic chống ẩm 2 m',160000,'GOOD','Mặt dưới tráng bạc, gấp gọn có quai xách.',NULL,4,'Đúng kích thước, dễ gấp lại.'),
(10,'Thiết bị điện tử khác','Máy tính khoa học 580 chức năng',320000,'LIKE_NEW','Có nắp trượt, màn hình rõ và pin mới thay.',NULL,5,'Máy tính tốt, bạn giao đúng giờ.'),
(11,'Sách tham khảo','Bộ đề TOEIC kèm đáp án',85000,'FAIR','Hai tập luyện nghe và đọc, đã làm một số đề bằng bút chì.',NULL,3,'Có nhiều nét bút hơn mình nghĩ, vẫn học được.'),
(12,'Nội thất','Bàn gấp chân kim loại 60 x 40 cm',115000,'GOOD','Chân gấp có đệm chống trượt, mặt bàn màu gỗ.',NULL,4,'Bàn chắc, dễ cất dưới giường.'),
(13,'Quần áo','Áo khoác gió hai lớp size L',145000,'NEW','Màu xanh than, có mũ và túi khóa kéo.',NULL,5,'Vừa người, vải nhẹ và cản gió tốt.'),
(14,'Phụ kiện máy tính','Giá đỡ laptop nhôm sáu nấc',120000,'LIKE_NEW','Dùng cho laptop 13 đến 15 inch, có túi vải.',NULL,5,'Đỡ máy chắc và gọn khi mang đi học.'),
(15,'Đồ điện gia dụng','Quạt kẹp bàn sạc USB',90000,'GOOD','Ba tốc độ, đầu quạt xoay được, cáp dài 1 m.',NULL,1,'Pin chỉ chạy vài phút, mình đã nhắn nhưng chưa được hỗ trợ.'),
(16,'Máy tính xách tay','Laptop ThinkPad T480 RAM 16 GB',4650000,'GOOD','SSD 512 GB, màn hình Full HD, kèm sạc 65 W.',NULL,4,'Chạy IDE ổn, pin dùng được khoảng ba giờ.'),
(17,'Điện thoại và máy tính bảng','Máy tính bảng 10 inch học trực tuyến',2550000,'LIKE_NEW','Bộ nhớ 64 GB, có bao da dựng đứng và cáp sạc.',NULL,5,'Màn hình đẹp, đã xóa tài khoản cũ trước khi bàn giao.'),
(18,'Giày dép','Giày chạy bộ size 41',280000,'GOOD','Đế cao su, đã vệ sinh sạch, có dây dự phòng.',NULL,4,'Giày sạch và đúng cỡ.'),
(19,'Thiết bị điện tử khác','Loa Bluetooth bỏ túi',230000,'GOOD','Loa sạc USB-C, kèm cáp và túi chống sốc.',NULL,3,'Lúc đầu thiếu dây, bạn đã mang bổ sung.'),
(20,'Nội thất','Ghế xoay lưng lưới',420000,'FAIR','Điều chỉnh độ cao, tay vịn bên trái hơi trầy.',NULL,4,'Đã nhận đủ linh kiện sau khi liên hệ lại.');

INSERT INTO product(seller_id,category_id,title,description,price,stock_quantity,item_condition,status,created_at,updated_at)
SELECT u.user_id,c.category_id,i.title,i.description,i.price,IF(i.n>15,0,1+MOD(i.n,3)),i.quality,
       IF(i.n>15,'SOLD','ACTIVE'),@t - INTERVAL (89-4*IF(i.n<=10,2*i.n-1,2*i.n-20)) DAY,@t - INTERVAL (84-4*IF(i.n<=10,2*i.n-1,2*i.n-20)) DAY + INTERVAL 3 HOUR
FROM demo_items i JOIN demo_users u ON u.n=1+MOD(i.n-1,10)
JOIN category c ON c.category_name=i.category_name AND c.parent_id IS NOT NULL ORDER BY i.n;
CREATE TEMPORARY TABLE demo_products AS
SELECT i.*,p.product_id,p.seller_id FROM demo_items i JOIN product p ON p.title=i.title
JOIN demo_users u ON u.user_id=p.seller_id AND u.n=1+MOD(i.n-1,10);
INSERT INTO product_detail(product_id,condition_notes,meetup_area)
SELECT product_id,description,ELT(1+MOD(n,4),'Cổng chính VKU','Thư viện','Ký túc xá','Sân thể thao') FROM demo_products;
INSERT INTO product_image(product_id,storage_path,alt_text,sort_order)
SELECT product_id,CONCAT('/images/demo-listings/',photo),title,0 FROM demo_products WHERE photo IS NOT NULL;

-- Mỗi sản phẩm có một lượt bán hoàn tất. 15 tin còn hàng có thêm người mua khác.
CREATE TEMPORARY TABLE demo_sales AS
SELECT p.n,p.product_id,p.seller_id,p.price,p.rating,p.feedback,b.user_id buyer_id,
       CAST('COMPLETED' AS CHAR(30)) state,IF(p.n<=10,'BANK_TRANSFER','COD') method,
       @t - INTERVAL (84-4*IF(p.n<=10,2*p.n-1,2*p.n-20)) DAY AS placed
FROM demo_products p JOIN demo_users b ON b.n=1+MOD(p.n+2,10);
INSERT INTO demo_sales
SELECT p.n+20,p.product_id,p.seller_id,p.price,NULL,NULL,b.user_id,
       ELT(p.n,'DISPUTED','DISPUTED','DISPUTED','DISPUTED','DISPUTED','DISPUTED',
           'PENDING_SELLER','PENDING_SELLER','PENDING_PAYMENT','PAID_COD','AWAITING_CONFIRMATION',
           'CANCELLED','REJECTED','PAID_BANK_TRANSFER','PENDING_PAYMENT'),
       IF(p.n IN (1,3,5,9,14),'BANK_TRANSFER','COD'),
       IF(p.n IN (9,15),@t - INTERVAL 6 MINUTE,@t - INTERVAL (17-p.n) HOUR)
FROM demo_products p JOIN demo_users b ON b.n=1+MOD(p.n+5,10) WHERE p.n<=15;

INSERT INTO market_order(product_id,buyer_id,seller_id,status,payment_method,quantity,unit_price,item_amount,
  stock_reserved_on_accept,accepted_at,payment_due_at,paid_at,buyer_confirmed_at,seller_confirmed_at,
  completed_at,completed_by_admin,cancelled_at,cancel_reason,created_at,updated_at)
SELECT product_id,buyer_id,seller_id,state,method,1,price,price,
  n NOT IN (27,28,32,33),
  IF(n NOT IN (27,28,32,33),placed+INTERVAL 5 MINUTE,NULL),
  IF(n NOT IN (27,28,32,33),placed+INTERVAL 35 MINUTE,NULL),
  IF(n<=26 OR n IN (30,31,34),placed+INTERVAL 12 MINUTE,NULL),
  IF(n<=18 OR n=31,placed+INTERVAL 18 MINUTE,NULL),
  IF(n<=18,placed+INTERVAL 20 MINUTE,NULL),
  CASE WHEN n<=18 THEN placed+INTERVAL 20 MINUTE WHEN n<=20 THEN placed+INTERVAL 3 HOUR END,
  IF(n IN (19,20),@admin_id,NULL),
  IF(n IN (32,33),placed+INTERVAL 4 MINUTE,NULL),
  CASE n WHEN 32 THEN 'Người mua thay đổi lịch học.' WHEN 33 THEN 'Không thống nhất được nơi giao hàng.' END,
  placed,CASE WHEN n<=18 THEN placed+INTERVAL 20 MINUTE WHEN n<=20 THEN placed+INTERVAL 3 HOUR
    WHEN n<=26 THEN placed+INTERVAL 25 MINUTE WHEN n IN (27,28) THEN placed
    WHEN n IN (29,35) THEN placed+INTERVAL 5 MINUTE WHEN n IN (32,33) THEN placed+INTERVAL 4 MINUTE
    WHEN n=31 THEN placed+INTERVAL 18 MINUTE ELSE placed+INTERVAL 12 MINUTE END
FROM demo_sales ORDER BY placed;
CREATE TEMPORARY TABLE demo_orders AS
SELECT s.*,o.order_id,o.accepted_at,o.paid_at,o.completed_at,o.updated_at,o.cancel_reason,o.payment_due_at
FROM demo_sales s JOIN market_order o USING(product_id,buyer_id,seller_id);

INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,buyer_id,NULL,'PENDING_SELLER','Đã gửi yêu cầu mua.',placed FROM demo_orders;
INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,IF(n=32,buyer_id,seller_id),'PENDING_SELLER',IF(accepted_at IS NULL,state,'PENDING_PAYMENT'),
       COALESCE(cancel_reason,'Người bán đã nhận đơn.'),COALESCE(accepted_at,updated_at)
FROM demo_orders WHERE state<>'PENDING_SELLER';
INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,buyer_id,'PENDING_PAYMENT',CONCAT('PAID_',method),IF(method='COD','Tiền mặt (COD)','Chuyển khoản mô phỏng'),paid_at
FROM demo_orders WHERE paid_at IS NOT NULL;
INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,buyer_id,CONCAT('PAID_',method),'AWAITING_CONFIRMATION','Người mua đã xác nhận nhận hàng.',placed+INTERVAL 18 MINUTE
FROM demo_orders WHERE n<=18 OR n=31;
INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,buyer_id,CONCAT('PAID_',method),'DISPUTED','Người mua yêu cầu hỗ trợ.',placed+INTERVAL 25 MINUTE
FROM demo_orders WHERE n BETWEEN 19 AND 26;
INSERT INTO order_status_history(order_id,changed_by,old_status,new_status,note,created_at)
SELECT order_id,IF(n<=18,seller_id,@admin_id),IF(n<=18,'AWAITING_CONFIRMATION','DISPUTED'),'COMPLETED',
       IF(n<=18,'Người bán đã xác nhận giao hàng.','Hai bên đã thống nhất sau khi đối chiếu.'),completed_at
FROM demo_orders WHERE n<=20;

-- Chỉ mô phỏng các mã đã dùng, không tạo mã thanh toán có thể sử dụng.
INSERT INTO payment_code(order_id,code_hash,amount,status,expires_at,used_at,created_at)
SELECT order_id,SHA2(CONCAT('demo26-used-',order_id),256),price,'USED',payment_due_at,paid_at,accepted_at
FROM demo_orders WHERE method='BANK_TRANSFER' AND paid_at IS NOT NULL;
INSERT INTO payment_detail(order_id,payment_code_id,amount,seller_net_amount,confirmed_at)
SELECT o.order_id,c.payment_code_id,o.price,o.price,o.paid_at FROM demo_orders o JOIN payment_code c USING(order_id);
INSERT INTO wallet_transaction(seller_id,order_id,transaction_type,amount,note,created_at)
SELECT seller_id,order_id,'SALE_CREDIT',price,'Giao dịch mô phỏng hoàn tất',completed_at
FROM demo_orders WHERE n<=10;
INSERT INTO withdrawal_request(seller_id,amount,status,requested_at,processed_at,processed_by,seller_note,admin_note)
SELECT seller_id,LEAST(100000,price-10000),ELT(1+MOD(n,3),'PENDING','APPROVED','REJECTED'),
       @t-INTERVAL (11-n) DAY,IF(MOD(n,3)=0,NULL,@t-INTERVAL (11-n) DAY+INTERVAL 2 HOUR),
       IF(MOD(n,3)=0,NULL,@admin_id),'Rút một phần tiền bán hàng.',
       CASE MOD(n,3) WHEN 1 THEN 'Đã đối soát giao dịch.' WHEN 2 THEN 'Vui lòng kiểm tra lại thông tin nhận tiền.' END
FROM demo_orders WHERE n<=10;
INSERT INTO wallet_transaction(seller_id,withdrawal_id,transaction_type,amount,note,created_at)
SELECT w.seller_id,w.withdrawal_id,'WITHDRAWAL_HOLD',w.amount,'Giữ số tiền yêu cầu',w.requested_at
FROM withdrawal_request w JOIN demo_users u ON u.user_id=w.seller_id;
INSERT INTO wallet_transaction(seller_id,withdrawal_id,transaction_type,amount,note,created_at)
SELECT w.seller_id,w.withdrawal_id,IF(w.status='APPROVED','WITHDRAWAL_PAID','WITHDRAWAL_RELEASE'),w.amount,w.admin_note,w.processed_at
FROM withdrawal_request w JOIN demo_users u ON u.user_id=w.seller_id WHERE w.processed_at IS NOT NULL;
INSERT INTO review(order_id,buyer_id,seller_id,reviewer_id,reviewee_id,rating,comment,created_at)
SELECT order_id,buyer_id,seller_id,buyer_id,seller_id,rating,feedback,completed_at+INTERVAL 5 HOUR FROM demo_orders WHERE n<=20;

INSERT INTO order_dispute(order_id,opened_by,reason,evidence,opened_at,investigator_id,assigned_at,recommendation,
  evidence_request,awaiting_evidence,decision,decided_by,resolution,decided_at)
SELECT order_id,buyer_id,
  ELT(n-18,'Thiếu cáp sạc','Thiếu ốc lắp ghế','Phím Enter bị kẹt','Quai đeo bị sờn','Đèn không giữ được pin',
      'Một vợt bị đứt dây','Phanh trước không ăn','Sách thiếu trang'),
  ELT(n-18,'Đã nhận cáp bổ sung tại thư viện.','Đã lắp đủ ốc sau khi người bán gửi bổ sung.',
      'Nhấn Enter hai lần mới nhận.','Đường chỉ quai bên phải bung khoảng 3 cm.',
      'Đèn tắt ngay khi rút dây sạc.','Dây đứt ở góc trên khung khi mở túi.',
      'Tay phanh chạm sát ghi đông.','Thiếu các trang từ 61 đến 68.'),
  placed+INTERVAL 25 MINUTE,IF(n<25,@mod_id,NULL),IF(n<25,placed+INTERVAL 40 MINUTE,NULL),
  CASE WHEN n<=20 THEN 'Đề nghị hoàn tất vì người mua đã nhận đủ phụ kiện.'
       WHEN n<=22 THEN 'Đề nghị quản trị viên đối chiếu tình trạng trước khi bàn giao.' END,
  IF(n=23,'Vui lòng bổ sung video khi rút dây sạc.',NULL),n=23,
  IF(n<=20,'COMPLETE',NULL),IF(n<=20,@admin_id,NULL),IF(n<=20,'Đã khắc phục và bàn giao đầy đủ.',NULL),completed_at
FROM demo_orders WHERE n BETWEEN 19 AND 26;
INSERT INTO admin_audit(actor_id,actor_name,action_name,target_id,detail,created_at)
SELECT @mod_id,'mod','DISPUTE_ESCALATED',d.dispute_id,d.recommendation,d.assigned_at+INTERVAL 25 MINUTE
FROM order_dispute d JOIN demo_orders o USING(order_id) WHERE d.recommendation IS NOT NULL;

INSERT INTO support_ticket(requester_id,subject,description,priority,status,assigned_admin_id,assigned_at,
  resolution_note,created_at,updated_at,resolved_at)
SELECT buyer_id,
  ELT(n,'Không đổi được tên','Liên kết Google VKU','Không thấy tin vừa đăng','Ảnh sản phẩm bị xoay',
      'Cập nhật số điện thoại','Không nhận thông báo','Chỉnh khu vực giao hàng','Đơn chưa chuyển trạng thái',
      'Chưa nhận tiền về ví','Sai số lượng sản phẩm','Không thể gửi ảnh','Không đăng nhập được trên máy mới'),
  ELT(n,'Mình muốn sửa tên bị gõ nhầm trước hạn 30 ngày.','Mình cần chọn lại email trường.',
      'Tin đã lưu nhưng không hiện ở trang tìm kiếm.','Ảnh chụp dọc hiện thành ảnh ngang.',
      'Mình đã đổi SIM và muốn thay số liên hệ.','Mình không thấy thông báo khi có tin nhắn.',
      'Có thể đổi điểm hẹn sang thư viện không?','Người bán đã giao nhưng đơn vẫn đang chờ.',
      'Mình muốn kiểm tra số dư sau khi hoàn tất đơn.','Cần giảm số lượng còn lại sau khi bán trực tiếp.',
      'Tệp PNG của mình không tải lên được.','Mình không thấy màn hình chọn tài khoản Google.'),
  ELT(1+MOD(n,4),'NORMAL','LOW','HIGH','URGENT'),
  IF(n<=9,'IN_PROGRESS','OPEN'),
  IF(n<=9,@mod_id,NULL),IF(n<=9,@t-INTERVAL (13-n) DAY+INTERVAL 20 MINUTE,NULL),
  ELT(n,'Đã giải thích thời hạn đổi tên.','Đã hướng dẫn chọn email trường.','Đã hướng dẫn xuất bản bản nháp.',
      'Đã hướng dẫn xoay ảnh trước khi tải lên.','Đã hướng dẫn cập nhật hồ sơ.','Đã kiểm tra cài đặt thông báo.'),
  @t-INTERVAL (13-n) DAY,@t-INTERVAL (13-n) DAY+INTERVAL (CASE WHEN n<=6 THEN 90 WHEN n<=9 THEN 20 ELSE 0 END) MINUTE,
  IF(n<=6,@t-INTERVAL (13-n) DAY+INTERVAL 90 MINUTE,NULL)
FROM demo_orders WHERE n<=12;
-- Chỉ gửi tin nhắn trước khi đóng phiếu. Trigger cần khóa dòng phiếu gốc.
CREATE TEMPORARY TABLE demo_tickets AS
SELECT t.* FROM support_ticket t JOIN demo_users u ON u.user_id=t.requester_id;
INSERT INTO support_ticket_message(ticket_id,sender_id,body,sent_at,read_at)
SELECT ticket_id,requester_id,description,created_at,assigned_at FROM demo_tickets;
INSERT INTO support_ticket_message(ticket_id,sender_id,body,sent_at)
SELECT ticket_id,@mod_id,resolution_note,resolved_at FROM demo_tickets WHERE resolved_at IS NOT NULL;
UPDATE support_ticket t JOIN demo_tickets d USING(ticket_id)
SET t.status=IF(d.created_at<=@t-INTERVAL 11 DAY,'CLOSED','RESOLVED'),t.updated_at=d.updated_at
WHERE d.resolved_at IS NOT NULL;

INSERT INTO report(reporter_id,target_type,target_product_id,target_user_id,target_review_id,reason,details,
  status,handled_by,assigned_at,handled_at,resolution_note,created_at)
SELECT IF(o.n IN (3,8,15),o.seller_id,o.buyer_id),
  CASE WHEN o.n IN (3,8,15) THEN 'REVIEW' WHEN o.n IN (2,5,9,12,14) THEN 'USER' ELSE 'PRODUCT' END,
  IF(o.n IN (1,4,6,7,10,11,13),o.product_id,NULL),
  IF(o.n IN (2,5,9,12,14),o.seller_id,NULL),IF(o.n IN (3,8,15),r.review_id,NULL),
  ELT(o.n,'Tin trùng lặp','Gửi nhiều tin nhắn','Nội dung không liên quan','Sai tình trạng','Yêu cầu đặt cọc',
      'Mô tả thiếu thông tin','Giá không đúng','Đánh giá thiếu căn cứ','Mạo danh','Sai thông số','Tài liệu sao chép',
      'Nghi ngờ lừa đảo','Sai danh mục','Quấy rối','Đánh giá không chính xác'),
  ELT(o.n,'Có hai bài dùng chung ảnh bàn phím.','Nhận nhiều lời mời mua cùng một món.',
      'Nhờ kiểm tra nội dung phản hồi.','Dây vợt thực tế khác mô tả.','Đề nghị chuyển tiền giữ xe ngoài hệ thống.',
      'Không rõ phiên bản giáo trình.','Giá trao đổi cao hơn giá đăng.','Mình muốn đối chiếu tình trạng bình khi giao.',
      'Tên hiển thị giống tài khoản của câu lạc bộ.','Số chức năng không khớp trên vỏ máy.',
      'Cần kiểm tra nguồn gốc bộ đề.','Người bán gửi liên kết thanh toán lạ.',
      'Nhờ kiểm tra lại nhóm mặt hàng.','Tiếp tục nhắn sau khi mình từ chối.',
      'Mình đã trả lời và đề nghị kiểm tra lại pin.'),
  ELT(1+MOD(o.n,5),'PENDING','RESOLVED','DISMISSED','IN_PROGRESS','ESCALATED'),
  IF(MOD(o.n,5)=0,NULL,@mod_id),IF(MOD(o.n,5)=0,NULL,@t-INTERVAL (16-o.n) DAY+INTERVAL 10 MINUTE),
  IF(MOD(o.n,5) IN (1,2,4),@t-INTERVAL (16-o.n) DAY+INTERVAL 45 MINUTE,NULL),
  CASE MOD(o.n,5) WHEN 1 THEN 'Đã liên hệ người đăng để làm rõ thông tin.'
    WHEN 2 THEN 'Chưa đủ căn cứ xác định vi phạm.' WHEN 4 THEN 'Chuyển quản trị viên kiểm tra thêm bằng chứng.' END,
  @t-INTERVAL (16-o.n) DAY
FROM demo_orders o JOIN review r USING(order_id) WHERE o.n<=15;
INSERT INTO admin_audit(actor_id,actor_name,action_name,target_id,detail,created_at)
SELECT @mod_id,'mod',CONCAT('REPORT_',r.status),r.report_id,r.resolution_note,r.handled_at
FROM report r JOIN demo_users u ON u.user_id=r.reporter_id WHERE r.handled_at IS NOT NULL;

-- Không cho phép ghi một lô thiếu dữ liệu khi danh mục hoặc tài khoản nhân sự không khớp.
CREATE TEMPORARY TABLE demo_check (ok INT NOT NULL CHECK(ok=1));
INSERT INTO demo_check SELECT NOT @run_demo OR (
  @admin_id IS NOT NULL AND @mod_id IS NOT NULL);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM demo_users)=10);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM demo_products)=20);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM demo_orders)=35);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM demo_tickets)=12);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM review JOIN demo_orders USING(order_id))=20);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM order_dispute JOIN demo_orders USING(order_id))=8);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM withdrawal_request w JOIN demo_users d ON d.user_id=w.seller_id)=10);
INSERT INTO demo_check SELECT NOT @run_demo OR ((SELECT COUNT(*) FROM report r JOIN demo_users d ON d.user_id=r.reporter_id)=15
);
COMMIT;
DROP TEMPORARY TABLE demo_check,demo_tickets,demo_orders,demo_sales,demo_products,demo_items,demo_users,demo_people;
