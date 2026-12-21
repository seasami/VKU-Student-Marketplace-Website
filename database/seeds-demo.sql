-- Dữ liệu mở rộng chỉ dành cho dev. Chạy sau seeds.sql trong một kết nối mới.
-- Tài khoản demo26_01 ... demo26_10 dùng mật khẩu mẫu của seeds.sql.
-- Không chạy với --force. Nếu có lỗi, ngắt kết nối để hủy giao dịch.
USE marketplace;
SET NAMES utf8mb4;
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

