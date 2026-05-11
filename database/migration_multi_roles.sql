-- Migration: cho phép 1 tài khoản có nhiều quyền, ví dụ BIDDER + SELLER.
-- Chạy sau schema.sql cũ. Script này an toàn với dữ liệu cũ.

CREATE TABLE IF NOT EXISTS user_roles (
    user_id VARCHAR(36) NOT NULL,
    role ENUM('BIDDER','SELLER','ADMIN') NOT NULL,
    PRIMARY KEY (user_id, role),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

INSERT IGNORE INTO user_roles(user_id, role)
SELECT id, role FROM users;

-- Seller vẫn là người dùng có thể tham gia đấu giá, nên tự động có thêm BIDDER.
INSERT IGNORE INTO user_roles(user_id, role)
SELECT id, 'BIDDER' FROM users WHERE role = 'SELLER';