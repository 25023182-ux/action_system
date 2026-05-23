# Online Auction System

## 1. Giới thiệu

Online Auction System là hệ thống đấu giá trực tuyến được xây dựng cho bài tập lớn môn Lập trình nâng cao.

Hệ thống cho phép nhiều người dùng tham gia đấu giá sản phẩm theo thời gian thực. Người dùng có thể đăng ký, đăng nhập, xem danh sách phiên đấu giá, đặt giá, theo dõi lịch sử đấu giá và quản lý sản phẩm tùy theo vai trò.

Phạm vi hệ thống bao gồm:

- Quản lý người dùng với các vai trò Bidder, Seller và Admin
- Quản lý sản phẩm đấu giá
- Tham gia đấu giá trực tiếp
- Cập nhật giá đấu theo thời gian thực
- Xử lý đồng thời khi nhiều người đặt giá
- Tự động xử lý kết thúc phiên đấu giá
- Một số chức năng nâng cao như Auto-Bidding, Anti-sniping và biểu đồ lịch sử giá

## 2. Công nghệ sử dụng

- Ngôn ngữ lập trình: Java
- Giao diện người dùng: JavaFX, FXML, CSS
- Kiến trúc: Client-Server, MVC
- Giao tiếp dữ liệu: Socket / JSON
- Cơ sở dữ liệu: MySQL / JDBC
- Build tool: Maven
- Unit Test: JUnit, Mockito
- CI/CD: GitHub Actions
- Đóng gói ứng dụng: Maven Shade Plugin

## 3. Môi trường chạy

Yêu cầu cài đặt:

- JDK 21 trở lên
- Maven hoặc Maven Wrapper có sẵn trong project
- Hệ điều hành: Windows / Linux / macOS

Kiểm tra phiên bản Java:

```bash
java -version
```

Kiểm tra Maven Wrapper trên Windows:

```bash
mvnw.cmd -version
```

Hoặc trên PowerShell:

```powershell
.\mvnw.cmd -version
```

## 4. Cấu trúc thư mục

```text
.
├── .github/
│   └── workflows/              # Cấu hình GitHub Actions CI/CD
│
├── client/
│   ├── src/main/java/           # Mã nguồn phía client
│   ├── src/main/resources/      # FXML, CSS, tài nguyên giao diện
│   └── pom.xml                  # Cấu hình Maven cho client
│
├── server/
│   ├── src/main/java/           # Mã nguồn phía server
│   ├── src/main/resources/      # Tài nguyên phía server
│   └── pom.xml                  # Cấu hình Maven cho server
│
├── shared/                      # Các class dùng chung giữa client và server
├── database/                    # File/script liên quan đến cơ sở dữ liệu
├── tests/                       # Unit test cho logic quan trọng
├── jar/                         # File JAR dùng để nộp và chạy trực tiếp
│   ├── server.jar               # File JAR chạy server
│   └── client.jar               # File JAR chạy client
│
├── client-config.properties     # Cấu hình phía client
├── client-image-map.properties  # Cấu hình ánh xạ ảnh sản phẩm phía client
├── pom.xml                      # Cấu hình Maven ở thư mục gốc
├── README.md
└── mvnw.cmd                     # Maven Wrapper cho Windows
```

## 5. Vị trí file JAR

Hai file JAR dùng để nộp bài nằm tại:

```text
jar/server.jar
jar/client.jar
```

Trong đó:

- `server.jar`: chạy server của hệ thống
- `client.jar`: chạy giao diện client JavaFX

Hai file này đã được đóng gói theo dạng executable fat JAR / uber JAR, có thể chạy trực tiếp bằng lệnh:

```powershell
java -jar jar\server.jar
java -jar jar\client.jar
```

Ngoài ra, nếu build lại project, Maven sẽ sinh file JAR tại:

```text
server/target/server.jar
client/target/client.jar
```

## 6. Cách build project

Tại thư mục gốc của project, build server bằng lệnh:

```powershell
.\mvnw.cmd -f server\pom.xml clean package
```

Build client bằng lệnh:

```powershell
.\mvnw.cmd -f client\pom.xml clean package
```

Sau khi build thành công, kiểm tra file JAR:

```powershell
Get-ChildItem -Recurse -Filter *.jar
```

Kết quả cần có:

```text
server\target\server.jar
client\target\client.jar
```

Nếu cần cập nhật lại file JAR dùng để nộp trong thư mục `jar/`, copy từ `target` sang `jar` bằng lệnh:

```powershell
Copy-Item server\target\server.jar jar\server.jar -Force
Copy-Item client\target\client.jar jar\client.jar -Force
```

## 7. Cách chạy chương trình

Cần chạy server trước, sau đó mới chạy client.

### Bước 1: Chạy server

Mở terminal thứ nhất tại thư mục gốc project:

```powershell
java -jar jar\server.jar
```

Giữ terminal server đang chạy.

### Bước 2: Chạy client

Mở terminal thứ hai tại thư mục gốc project:

```powershell
java -jar jar\client.jar
```

Sau khi chạy, giao diện JavaFX của hệ thống sẽ được mở.

### Bước 3: Chạy nhiều client

Để kiểm thử realtime update hoặc concurrent bidding, mở thêm các terminal khác và chạy lại lệnh client:

```powershell
java -jar jar\client.jar
```

Ví dụ khi demo:

```text
Terminal 1: java -jar jar\server.jar
Terminal 2: java -jar jar\client.jar
Terminal 3: java -jar jar\client.jar
```

## 8. Danh sách chức năng đã hoàn thành

### 8.1 Quản lý người dùng

- Đăng ký tài khoản
- Đăng nhập tài khoản
- Phân quyền theo vai trò:
  - Bidder
  - Seller
  - Admin
- Kiểm tra dữ liệu đăng nhập, đăng ký
- Hiển thị thông báo lỗi khi thông tin không hợp lệ

### 8.2 Quản lý sản phẩm đấu giá

- Seller có thể thêm sản phẩm đấu giá
- Seller có thể sửa thông tin sản phẩm
- Seller có thể xóa sản phẩm
- Hiển thị danh sách phiên đấu giá
- Hiển thị chi tiết sản phẩm đấu giá
- Quản lý thông tin sản phẩm gồm tên, mô tả, giá khởi điểm, giá hiện tại, thời gian bắt đầu và kết thúc

### 8.3 Tham gia đấu giá

- Bidder có thể đặt giá trong phiên đấu giá
- Kiểm tra giá đặt phải cao hơn giá hiện tại
- Cập nhật giá cao nhất sau mỗi lượt bid hợp lệ
- Cập nhật người đang dẫn đầu phiên đấu giá
- Lưu lịch sử các lượt đặt giá

### 8.4 Kết thúc phiên đấu giá

- Tự động xử lý phiên khi hết thời gian
- Xác định người thắng cuộc
- Cập nhật trạng thái phiên đấu giá
- Không cho đặt giá khi phiên đã kết thúc

### 8.5 Xử lý lỗi và ngoại lệ

- Không cho đặt giá thấp hơn hoặc bằng giá hiện tại
- Không cho đấu giá khi phiên đã đóng
- Kiểm tra dữ liệu nhập không hợp lệ
- Xử lý lỗi kết nối giữa client và server
- Hiển thị thông báo phù hợp với ngữ cảnh hệ thống

### 8.6 Realtime update

- Khi có bid mới, các client đang xem phiên được cập nhật dữ liệu
- Cập nhật giá hiện tại, người dẫn đầu và lịch sử bid
- Không cần refresh thủ công liên tục

### 8.7 Concurrent bidding

- Hệ thống xử lý nhiều bidder đặt giá gần như cùng lúc
- Tránh lost update
- Tránh rollback giá
- Tránh trường hợp hai người cùng thắng
- Có unit test kiểm tra tình huống concurrent bidding

### 8.8 Chức năng nâng cao

- Auto-Bidding: người dùng thiết lập giá tối đa và bước giá
- Anti-sniping: tự động gia hạn phiên nếu có bid ở những giây cuối
- Bid History Visualization: hiển thị biểu đồ lịch sử giá đấu theo thời gian

## 9. Kiến trúc và thiết kế

Hệ thống được xây dựng theo kiến trúc Client-Server.

### Client

Client sử dụng JavaFX, FXML và CSS để xây dựng giao diện người dùng. Phía client được tổ chức theo mô hình MVC:

- View: các file FXML và CSS
- Controller: xử lý sự kiện giao diện
- Service: gửi yêu cầu tới server và nhận phản hồi

### Server

Server chịu trách nhiệm xử lý nghiệp vụ chính, quản lý dữ liệu và đảm bảo tính nhất quán của phiên đấu giá.

Server được tổ chức theo hướng:

- Controller: nhận và phân phối request
- Service/Manager: xử lý logic nghiệp vụ
- DAO/Database: truy cập và lưu trữ dữ liệu

Chỉ server trực tiếp làm việc với database. Client không truy cập database trực tiếp.

## 10. OOP và Design Pattern

Hệ thống áp dụng các nguyên tắc lập trình hướng đối tượng:

- Encapsulation: đóng gói dữ liệu trong các class model/entity
- Inheritance: phân cấp người dùng và sản phẩm
- Polymorphism: xử lý hành vi khác nhau theo từng loại đối tượng
- Abstraction: tách các hành vi chung thông qua class/interface

Các design pattern đã áp dụng:

- Singleton: quản lý các manager hoặc service dùng chung
- Factory Method: tạo đối tượng theo loại sản phẩm hoặc vai trò
- Observer: cập nhật realtime khi có bid mới
- Strategy/Command: hỗ trợ xử lý các dạng nghiệp vụ đấu giá

## 11. Unit Test

Project có unit test cho các logic quan trọng, bao gồm:

- AuctionManagerTest
- AuctionServiceTest
- BiddingServiceTest
- ConcurrentBiddingTest

Kết quả build server gần nhất:

```text
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## 12. CI/CD

Project đã cấu hình GitHub Actions trong thư mục:

```text
.github/workflows/
```

Workflow Java CI tự động chạy khi push code lên repository. Các bước chính:

- Checkout source code
- Thiết lập JDK 21
- Build project bằng Maven
- Chạy test tự động

Run mới nhất trên GitHub Actions đã pass thành công.

## 13. Link báo cáo PDF và video demo

- Báo cáo PDF: cập nhật sau
- Video demo: cập nhật sau

## 14. Thành viên nhóm

| STT | Họ tên | Mã sinh viên | Công việc chính |
|-----|--------|--------------|-----------------|
| 1 | ... | ... | ... |
| 2 | ... | ... | ... |
| 3 | ... | ... | ... |
| 4 | ... | ... | ... |