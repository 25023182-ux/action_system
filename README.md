# AuctionHub - Online Auction System

## 1. Giới thiệu

AuctionHub là hệ thống đấu giá trực tuyến được xây dựng bằng Java, JavaFX, Maven, MySQL, REST API và WebSocket. Hệ thống hỗ trợ các vai trò Bidder, Seller và Admin.

## 2. Chức năng chính

- Đăng ký, đăng nhập tài khoản.
- Phân quyền người dùng: Bidder, Seller, Admin.
- Xem danh sách phiên đấu giá.
- Tìm kiếm, lọc, sắp xếp phiên đấu giá.
- Seller tạo, sửa, xoá phiên đấu giá.
- Bidder đặt giá trong phiên đang diễn ra.
- Kiểm tra giá đặt hợp lệ.
- Kiểm tra số dư ví trước khi đặt giá.
- Tự động chuyển trạng thái phiên: OPEN, RUNNING, FINISHED, PAID, COMPLETED.
- Admin quản lý người dùng và huỷ phiên đấu giá.
- Thanh toán phiên thắng và xác nhận nhận hàng.

## 3. Chức năng nâng cao

- Auto-Bidding với maxBid và increment.
- Concurrent Bidding để xử lý nhiều người đặt giá đồng thời.
- Anti-sniping: tự động gia hạn phiên nếu có bid trong những giây cuối.
- Realtime update qua WebSocket.
- Biểu đồ lịch sử giá.
- Ví điện tử: nạp tiền, khoá tiền, thanh toán và giải phóng tiền.

## 4. Kiến trúc

- Client: JavaFX, FXML, CSS.
- Server: Controller, Service, Repository, Model.
- Database: MySQL.
- Giao tiếp Client-Server qua REST API JSON.
- Cập nhật realtime qua WebSocket.

## 5. Design Pattern

- Singleton: AuctionManager, ApiClient, RealtimeClient.
- Factory Method: ItemFactory và các ItemCreator.
- Observer: AuctionNotifier, AuctionObserver, RealtimeServer.
- Strategy: BidStrategy, NormalBidStrategy, AutoBidStrategy.

## 6. Công nghệ sử dụng

- Java 21
- JavaFX 21
- Maven
- MySQL
- JUnit 5
- Mockito
- GitHub Actions

## 7. Cách chạy database

Tạo database:

```sql
CREATE DATABASE auction_db;
USE auction_db;