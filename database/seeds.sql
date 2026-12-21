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

-- Dev: sau khi nạp dữ liệu gốc, chạy SOURCE database/seeds-demo.sql để thêm 10 sinh viên,
-- 20 sản phẩm, 35 đơn hàng và các tình huống kiểm duyệt, hỗ trợ, đánh giá, rút tiền.
