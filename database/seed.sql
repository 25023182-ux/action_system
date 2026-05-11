-- =============================================
-- SEED DATA: Auction System
-- =============================================
-- IMPORTANT: Before running this script, make sure:
-- 1. You have already run schema.sql
-- 2. You are connected to the auction_db database
-- =============================================

-- Users â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

-- Passwords Ä‘á»u lÃ  "password123" (SHA-256 hash)
INSERT IGNORE INTO users VALUES
('u-admin-001', 'admin',   'ef92b778bafe771207865433456673d8ab73b9c986cb60d7f11b91327af23eb4', 'admin@auction.com',   'ADMIN',  TRUE, NOW(), NOW()),
('u-seller-001','seller1', 'ef92b778bafe771207865433456673d8ab73b9c986cb60d7f11b91327af23eb4', 'seller1@auction.com', 'SELLER', TRUE, NOW(), NOW()),
('u-bidder-001','bidder1', 'ef92b778bafe771207865433456673d8ab73b9c986cb60d7f11b91327af23eb4', 'bidder1@auction.com', 'BIDDER', TRUE, NOW(), NOW()),
('u-bidder-002','bidder2', 'ef92b778bafe771207865433456673d8ab73b9c986cb60d7f11b91327af23eb4', 'bidder2@auction.com', 'BIDDER', TRUE, NOW(), NOW());

-- â”€â”€ Items â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
INSERT IGNORE INTO items VALUES
('i-001', 'MacBook Pro M3', 'Apple MacBook Pro 14-inch M3 chip', 1500.00, 'u-seller-001', 'ELECTRONICS', NOW(), NOW()),
('i-002', 'Starry Night Print', 'High-quality reproduction of Van Gogh', 300.00, 'u-seller-001', 'ART', NOW(), NOW()),
('i-003', 'Toyota GR86 2022', 'Sports car, 50000km', 25000.00, 'u-seller-001', 'VEHICLE', NOW(), NOW());

-- â”€â”€ Auctions â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
INSERT IGNORE INTO auctions VALUES
('a-001', 'i-001', 'u-seller-001', 1500.00, NULL, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 2 HOUR), 'RUNNING', NOW(), NOW()),
('a-002', 'i-002', 'u-seller-001', 300.00,  NULL, DATE_ADD(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 5 HOUR), 'OPEN',    NOW(), NOW()),
('a-003', 'i-003', 'u-seller-001', 25000.00,NULL, DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 1 HOUR),'FINISHED',NOW(), NOW());



-- Multi-role mapping.
INSERT IGNORE INTO user_roles(user_id, role) VALUES
('u-admin-001', 'ADMIN'),
('u-seller-001', 'SELLER'),
('u-seller-001', 'BIDDER'),
('u-seller-002', 'SELLER'),
('u-seller-002', 'BIDDER'),
('u-bidder-001', 'BIDDER'),
('u-bidder-002', 'BIDDER');
