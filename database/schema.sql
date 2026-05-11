-- =============================================
-- Schema: Auction System
-- =============================================
-- IMPORTANT: Before running this script, make sure:
-- 1. The auction_db database is created on the shared MySQL server
-- 2. You have connected to the correct database using: USE auction_db;
-- 3. This schema only creates tables, not the database itself
--
-- To create the database manually:
-- CREATE DATABASE auction_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- =============================================

CREATE TABLE IF NOT EXISTS users (
                                     id            VARCHAR(36)  PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(64)  NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    role          ENUM('BIDDER','SELLER','ADMIN') NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    );

-- Multi-role mapping. users.role is kept as the primary role for backward compatibility.
CREATE TABLE IF NOT EXISTS user_roles (
    user_id VARCHAR(36) NOT NULL,
    role ENUM('BIDDER','SELLER','ADMIN') NOT NULL,
    PRIMARY KEY (user_id, role),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
    );

-- Items
CREATE TABLE IF NOT EXISTS items (
                                     id            VARCHAR(36)  PRIMARY KEY,
    name          VARCHAR(200) NOT NULL,
    description   TEXT,
    starting_price DECIMAL(15,2) NOT NULL,
    seller_id     VARCHAR(36)  NOT NULL,
    item_type     ENUM('ELECTRONICS','ART','VEHICLE') NOT NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE CASCADE
    );

-- Auctions
CREATE TABLE IF NOT EXISTS auctions (
                                        id                VARCHAR(36)   PRIMARY KEY,
    item_id           VARCHAR(36)   NOT NULL UNIQUE,
    seller_id         VARCHAR(36)   NOT NULL,
    current_price     DECIMAL(15,2) NOT NULL,
    current_winner_id VARCHAR(36)   DEFAULT NULL,
    start_time        DATETIME      NOT NULL,
    end_time          DATETIME      NOT NULL,
    status            ENUM('OPEN','RUNNING','FINISHED','PAID','CANCELED') NOT NULL DEFAULT 'OPEN',
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (item_id)           REFERENCES items(id) ON DELETE CASCADE,
    FOREIGN KEY (seller_id)         REFERENCES users(id),
    FOREIGN KEY (current_winner_id) REFERENCES users(id)
    );

-- Bids
CREATE TABLE IF NOT EXISTS bids (
                                    id         VARCHAR(36)   PRIMARY KEY,
    auction_id VARCHAR(36)   NOT NULL,
    bidder_id  VARCHAR(36)   NOT NULL,
    amount     DECIMAL(15,2) NOT NULL,
    bid_time   DATETIME      NOT NULL,
    FOREIGN KEY (auction_id) REFERENCES auctions(id) ON DELETE CASCADE,
    FOREIGN KEY (bidder_id)  REFERENCES users(id),
    INDEX idx_bids_auction (auction_id),
    INDEX idx_bids_bidder  (bidder_id)
    );

-- Auto-bids
CREATE TABLE IF NOT EXISTS auto_bids (
                                         id         VARCHAR(36)   PRIMARY KEY,
    auction_id VARCHAR(36)   NOT NULL,
    bidder_id  VARCHAR(36)   NOT NULL,
    max_bid    DECIMAL(15,2) NOT NULL,
    increment  DECIMAL(15,2) NOT NULL,
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_auto_bid (auction_id, bidder_id),
    FOREIGN KEY (auction_id) REFERENCES auctions(id) ON DELETE CASCADE,
    FOREIGN KEY (bidder_id)  REFERENCES users(id)
    );


