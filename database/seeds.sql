INSERT INTO category (parent_id, category_name, description) VALUES
-- Danh mục cấp 1
(NULL, 'Electronics', 'Electronic devices and accessories'),
(NULL, 'Books & Study Materials', 'Books, textbooks and learning materials'),
(NULL, 'Fashion', 'Clothing, shoes and fashion accessories'),
(NULL, 'Home & Living', 'Furniture, household items and decorations'),
(NULL, 'Sports & Outdoors', 'Sports equipment and outdoor accessories'),
(NULL, 'Vehicles', 'Bicycles, motorbikes and vehicle accessories'),
(NULL, 'Services', 'Services offered by students'),
(NULL, 'Others', 'Products that do not belong to other categories');


-- Electronics
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Laptops', 'Laptops and notebooks'
FROM category WHERE category_name = 'Electronics' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Phones & Tablets', 'Smartphones and tablets'
FROM category WHERE category_name = 'Electronics' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Computer Accessories', 'Keyboards, mice, monitors and other accessories'
FROM category WHERE category_name = 'Electronics' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Other Electronics', 'Other electronic devices'
FROM category WHERE category_name = 'Electronics' AND parent_id IS NULL;


-- Books & Study Materials
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Textbooks', 'University textbooks and course books'
FROM category WHERE category_name = 'Books & Study Materials' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Reference Books', 'Reference and supplementary books'
FROM category WHERE category_name = 'Books & Study Materials' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Notes & Documents', 'Study notes, lecture materials and documents'
FROM category WHERE category_name = 'Books & Study Materials' AND parent_id IS NULL;


-- Fashion
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Clothing', 'New and second-hand clothing'
FROM category WHERE category_name = 'Fashion' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Shoes', 'Shoes and sandals'
FROM category WHERE category_name = 'Fashion' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Bags & Accessories', 'Bags, wallets and fashion accessories'
FROM category WHERE category_name = 'Fashion' AND parent_id IS NULL;


-- Home & Living
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Furniture', 'Desks, chairs, shelves and other furniture'
FROM category WHERE category_name = 'Home & Living' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Appliances', 'Fans, lamps and household appliances'
FROM category WHERE category_name = 'Home & Living' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Daily Essentials', 'Daily-use household items'
FROM category WHERE category_name = 'Home & Living' AND parent_id IS NULL;


-- Sports & Outdoors
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Sports Equipment', 'Equipment for sports and exercise'
FROM category WHERE category_name = 'Sports & Outdoors' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Outdoor Accessories', 'Camping and outdoor equipment'
FROM category WHERE category_name = 'Sports & Outdoors' AND parent_id IS NULL;


-- Vehicles
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Bicycles', 'New and second-hand bicycles'
FROM category WHERE category_name = 'Vehicles' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Motorbikes', 'Motorbikes and related accessories'
FROM category WHERE category_name = 'Vehicles' AND parent_id IS NULL;


-- Services
INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Tutoring', 'Academic tutoring and teaching'
FROM category WHERE category_name = 'Services' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Design & Creative', 'Graphic design and creative services'
FROM category WHERE category_name = 'Services' AND parent_id IS NULL;

INSERT INTO category (parent_id, category_name, description)
SELECT category_id, 'Technology Services', 'Programming, technical support and IT services'
FROM category WHERE category_name = 'Services' AND parent_id IS NULL;