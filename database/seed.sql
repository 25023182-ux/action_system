-- =============================================
-- DỮ LIỆU MẪU: Hệ thống đấu giá trực tuyến
-- =============================================
-- Lưu ý:
-- 1. Chạy schema.sql trước
-- 2. Đã USE auction_db trước khi chạy file này
-- 3. Password mẫu:
--    admin   / admin123
--    seller1 / seller123
--    bidder1 / bidder123
--    bidder2 / bidder123
-- =============================================


-- =============================================
-- USER
-- password_hash dùng SHA-256 hex
-- =============================================

INSERT IGNORE INTO users
(id, username, password_hash, email, role, active, balance, locked_balance, created_at, updated_at)
VALUES
('u-admin-001', 'admin',
 '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9',
 'admin@auction.com', 'ADMIN', TRUE, 0.00, 0.00, NOW(), NOW()),

('u-seller-001', 'seller1',
 '2a76110d06bcc4fd437337b984131cfa82db9f792e3e2340acef9f3066b264e0',
 'seller1@auction.com', 'SELLER', TRUE, 0.00, 0.00, NOW(), NOW()),

('u-bidder-001', 'bidder1',
 '82999bdb3f4b56da65302fd98520194d65003a942c19a6fe30ecdc61bbdd42dd',
 'bidder1@auction.com', 'BIDDER', TRUE, 100000000.00, 0.00, NOW(), NOW()),

('u-bidder-002', 'bidder2',
 '82999bdb3f4b56da65302fd98520194d65003a942c19a6fe30ecdc61bbdd42dd',
 'bidder2@auction.com', 'BIDDER', TRUE, 100000000.00, 0.00, NOW(), NOW());


-- =============================================
-- ROLE MAPPING
-- Seller được gán thêm BIDDER để có thể test đủ quyền nếu hệ thống hỗ trợ multi-role
-- =============================================

INSERT IGNORE INTO user_roles
(user_id, role)
VALUES
('u-admin-001', 'ADMIN'),
('u-seller-001', 'SELLER'),
('u-seller-001', 'BIDDER'),
('u-bidder-001', 'BIDDER'),
('u-bidder-002', 'BIDDER');


-- =============================================
-- ITEM
-- image_url để NULL, client sẽ dùng ảnh mặc định/gradient
-- =============================================

INSERT IGNORE INTO items
(id, name, description, starting_price, seller_id, item_type, image_url, created_at, updated_at)
VALUES
('item-001',
 'iPhone 15 Pro Max',
 'Dien thoai Apple chinh hang, tinh trang tot.',
 15000000.00,
 'u-seller-001',
 'ELECTRONICS',
 NULL,
 NOW(),
 NOW()),

('item-002',
 'Tranh son dau phong canh',
 'Tranh nghe thuat phu hop trang tri phong khach.',
 3000000.00,
 'u-seller-001',
 'ART',
 NULL,
 NOW(),
 NOW()),

('item-003',
 'Xe may Honda SH',
 'Xe da qua su dung, giay to day du.',
 50000000.00,
 'u-seller-001',
 'VEHICLE',
 NULL,
 NOW(),
 NOW());


-- =============================================
-- AUCTION
-- anti_sniping_extensions đặt rõ để tránh lệch cột với schema
-- =============================================

INSERT IGNORE INTO auctions
(id, item_id, seller_id, current_price, current_winner_id, start_time, end_time, anti_sniping_extensions, status, created_at, updated_at)
VALUES
('auc-001',
 'item-001',
 'u-seller-001',
 15000000.00,
 NULL,
 DATE_SUB(NOW(), INTERVAL 10 MINUTE),
 DATE_ADD(NOW(), INTERVAL 2 HOUR),
 0,
 'RUNNING',
 NOW(),
 NOW()),

('auc-002',
 'item-002',
 'u-seller-001',
 3000000.00,
 NULL,
 DATE_ADD(NOW(), INTERVAL 1 HOUR),
 DATE_ADD(NOW(), INTERVAL 5 HOUR),
 0,
 'OPEN',
 NOW(),
 NOW()),

('auc-003',
 'item-003',
 'u-seller-001',
 50000000.00,
 NULL,
 DATE_SUB(NOW(), INTERVAL 30 MINUTE),
 DATE_ADD(NOW(), INTERVAL 3 HOUR),
 0,
 'RUNNING',
 NOW(),
 NOW());


-- =============================================
-- WALLET TRANSACTION
-- Dữ liệu này giúp màn ví có lịch sử nạp tiền mẫu, khớp với balance của bidder
-- Dùng không dấu để tránh lỗi font trên MySQL console/JavaFX
-- =============================================

INSERT IGNORE INTO wallet_transactions
(id, user_id, type, amount, balance_before, balance_after, locked_before, locked_after, auction_id, description, created_at)
VALUES
('wt-seed-001',
 'u-bidder-001',
 'DEPOSIT',
 100000000.00,
 0.00,
 100000000.00,
 0.00,
 0.00,
 NULL,
 'Nap tien mau cho bidder1',
 NOW()),

('wt-seed-002',
 'u-bidder-002',
 'DEPOSIT',
 100000000.00,
 0.00,
 100000000.00,
 0.00,
 0.00,
 NULL,
 'Nap tien mau cho bidder2',
 NOW());