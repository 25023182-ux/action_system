-- =============================================
-- SCHEMA: Hệ thống đấu giá trực tuyến
-- =============================================
-- Lưu ý:
-- 1. Chạy file này sau khi đã CREATE DATABASE auction_db
-- 2. Nên dùng charset utf8mb4 cho database
-- =============================================


-- =============================================
-- BẢNG USERS
-- Lưu thông tin tài khoản người dùng
-- =============================================
CREATE TABLE IF NOT EXISTS users (
                                     id                VARCHAR(36) PRIMARY KEY,

    username          VARCHAR(50) NOT NULL UNIQUE,
    password_hash     VARCHAR(64) NOT NULL,
    email             VARCHAR(100) NOT NULL UNIQUE,

    -- Vai trò chính của tài khoản
    role              ENUM('BIDDER','SELLER','ADMIN') NOT NULL,

    -- Trạng thái hoạt động của tài khoản
    active            BOOLEAN NOT NULL DEFAULT TRUE,

    -- Số dư ví demo
    balance           DECIMAL(15,2) NOT NULL DEFAULT 0,

    -- Số tiền đang bị khóa do đấu giá
    locked_balance    DECIMAL(15,2) NOT NULL DEFAULT 0,

    created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP
    );


-- =============================================
-- BẢNG USER_ROLES
-- Cho phép 1 tài khoản có nhiều role
-- users.role vẫn được giữ để tương thích code cũ
-- =============================================
CREATE TABLE IF NOT EXISTS user_roles (
                                          user_id VARCHAR(36) NOT NULL,

    role ENUM('BIDDER','SELLER','ADMIN') NOT NULL,

    PRIMARY KEY (user_id, role),

    FOREIGN KEY (user_id)
    REFERENCES users(id)
    ON DELETE CASCADE
    );


-- =============================================
-- BẢNG ITEMS
-- Lưu thông tin sản phẩm được đăng bán
-- image_url có thể NULL, nếu không có ảnh thì client dùng ảnh mặc định
-- =============================================
CREATE TABLE IF NOT EXISTS items (
                                     id                VARCHAR(36) PRIMARY KEY,

    name              VARCHAR(200) NOT NULL,

    description       TEXT,

    -- Giá khởi điểm của sản phẩm
    starting_price    DECIMAL(15,2) NOT NULL,

    -- Người bán sản phẩm
    seller_id         VARCHAR(36) NOT NULL,

    item_type         ENUM('ELECTRONICS','ART','VEHICLE') NOT NULL,

    -- Ảnh sản phẩm, có thể để trống
    image_url         VARCHAR(500) NULL,

    created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP,

    FOREIGN KEY (seller_id)
    REFERENCES users(id)
    ON DELETE CASCADE
    );


-- =============================================
-- BẢNG AUCTIONS
-- Lưu thông tin phiên đấu giá
-- =============================================
CREATE TABLE IF NOT EXISTS auctions (
                                        id                        VARCHAR(36) PRIMARY KEY,

    -- Sản phẩm được đấu giá
    item_id                   VARCHAR(36) NOT NULL UNIQUE,

    -- Người tạo phiên đấu giá
    seller_id                 VARCHAR(36) NOT NULL,

    -- Giá hiện tại cao nhất
    current_price             DECIMAL(15,2) NOT NULL,

    -- Người đang dẫn đầu phiên đấu giá
    current_winner_id         VARCHAR(36) DEFAULT NULL,

    start_time                DATETIME NOT NULL,

    end_time                  DATETIME NOT NULL,

    -- Số lần đã gia hạn do anti-sniping
    anti_sniping_extensions   INT NOT NULL DEFAULT 0,

    -- Trạng thái phiên đấu giá
    status                    ENUM('OPEN','RUNNING','FINISHED','PAID','COMPLETED','CANCELED')
    NOT NULL DEFAULT 'OPEN',

    created_at                DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at                DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP,

    FOREIGN KEY (item_id)
    REFERENCES items(id)
    ON DELETE CASCADE,

    FOREIGN KEY (seller_id)
    REFERENCES users(id),

    FOREIGN KEY (current_winner_id)
    REFERENCES users(id)
    );


-- =============================================
-- BẢNG BIDS
-- Lưu lịch sử các lượt đặt giá
-- =============================================
CREATE TABLE IF NOT EXISTS bids (
                                    id              VARCHAR(36) PRIMARY KEY,

    auction_id      VARCHAR(36) NOT NULL,

    bidder_id       VARCHAR(36) NOT NULL,

    -- Giá mà người dùng đặt
    amount          DECIMAL(15,2) NOT NULL,

    bid_time        DATETIME NOT NULL,

    FOREIGN KEY (auction_id)
    REFERENCES auctions(id)
    ON DELETE CASCADE,

    FOREIGN KEY (bidder_id)
    REFERENCES users(id),

    INDEX idx_bids_auction (auction_id),
    INDEX idx_bids_bidder (bidder_id)
    );


-- =============================================
-- BẢNG AUTO_BIDS
-- Lưu cấu hình auto bid của người dùng
-- =============================================
CREATE TABLE IF NOT EXISTS auto_bids (
                                         id              VARCHAR(36) PRIMARY KEY,

    auction_id      VARCHAR(36) NOT NULL,

    bidder_id       VARCHAR(36) NOT NULL,

    -- Mức giá tối đa auto bid được phép đặt
    max_bid         DECIMAL(15,2) NOT NULL,

    -- Bước nhảy giá mỗi lần auto bid
    increment       DECIMAL(15,2) NOT NULL,

    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uq_auto_bid (auction_id, bidder_id),

    FOREIGN KEY (auction_id)
    REFERENCES auctions(id)
    ON DELETE CASCADE,

    FOREIGN KEY (bidder_id)
    REFERENCES users(id)
    );


-- =============================================
-- BẢNG WALLET_TRANSACTIONS
-- Lưu lịch sử giao dịch ví:
-- nạp tiền, khóa tiền, mở khóa, thanh toán, chuyển tiền cho seller
-- =============================================
CREATE TABLE IF NOT EXISTS wallet_transactions (
                                                   id                  VARCHAR(36) PRIMARY KEY,

    -- Người thực hiện giao dịch
    user_id             VARCHAR(36) NOT NULL,

    -- Loại giao dịch
    type                ENUM('DEPOSIT','LOCK','UNLOCK','PAYMENT','RELEASE') NOT NULL,

    -- Số tiền thay đổi
    amount              DECIMAL(15,2) NOT NULL,

    -- Số dư trước giao dịch
    balance_before      DECIMAL(15,2),

    -- Số dư sau giao dịch
    balance_after       DECIMAL(15,2),

    -- Tiền bị khóa trước giao dịch
    locked_before       DECIMAL(15,2),

    -- Tiền bị khóa sau giao dịch
    locked_after        DECIMAL(15,2),

    -- Phiên đấu giá liên quan
    auction_id          VARCHAR(36) NULL,

    -- Mô tả giao dịch
    description         TEXT,

    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (user_id)
    REFERENCES users(id)
    ON DELETE CASCADE,

    FOREIGN KEY (auction_id)
    REFERENCES auctions(id)
    ON DELETE SET NULL,

    INDEX idx_wallet_user_created (user_id, created_at),
    INDEX idx_wallet_auction (auction_id)
    );