# PHẦN 1: SÁU LỖI CRITICAL PHẢI FIX NGAY

Để demo/test không bị fail, bắt buộc phải fix 6 lỗi này:

## ⚠️ #1: NO AUTHENTICATION (SECURITY CRITICAL)

**Tác động**: Bất kỳ client nào gọi API mà không login đều được phục vụ. Attacker có thể:
- Tạo auction cho seller khác
- Cancel auction
- Pay + confirm
- Gọi admin function

**File cần sửa**:
- server/src/main/java/controller/ - tất cả controller (UserController, AuctionController, BidController, AdminController)

**Cách fix**:
1. Tạo `AuthUtil.java` để extract + validate JWT token từ HTTP header "Authorization"
2. Gọi `AuthUtil.extractUserIdFromRequest(exchange)` đầu tiên trong mỗi handler
3. Validate current user = requester (sellerId/bidderId/adminId)

**Priority**: 🔴 CRITICAL - FIX NGAY


## ⚠️ #2: SELLER EDIT/DELETE OTHER'S AUCTION

**Tác động**: Seller A có thể PUT/DELETE auction của Seller B

**File cần sửa**:
- server/src/main/java/service/AuctionService.java - updateAuction(), deleteAuction()
- server/src/main/java/controller/AuctionController.java - handleUpdate(), handleDelete()

**Cách fix**:
```
Thêm 1 dòng trong updateAuction() lúc đầu:
if (!auction.getSellerId().equals(currentSellerId)) throw SecurityException(...);

Thêm 1 dòng trong deleteAuction():
if (!auction.getSellerId().equals(currentSellerId)) throw SecurityException(...);
```

**Priority**: 🔴 CRITICAL - FIX NGAY


## ⚠️ #3: RACE CONDITION - BID + FINISH

**Tác động**: Nếu user bid gần thời gian end, và timer finish xảy ra cùng lúc:
- Bid có thể được accept trên FINISHED auction
- Tiền bị lock trên auction đã finish

**File cần sửa**:
- server/src/main/java/service/BiddingService.java - placeBid() line 111+

**Cách fix**:
```
Sau updateBidStateIfHigher() success, thêm:
1. Refresh auction từ DB
2. Check nếu status != RUNNING, reject bid
3. Throw AuctionClosedException

Lý do: Nếu finish timer xảy ra trước, status đã FINISHED, bid phải reject
```

**Priority**: 🔴 CRITICAL - FIX NGAY (ảnh hưởng fairness)


## ⚠️ #4: PAYMENT NOT ATOMIC

**Tác động**: Nếu payFromLocked() fail sau updateStatus(PAID):
- Status = PAID nhưng tiền chưa trừ
- Người bán không nhận tiền

**File cần sửa**:
- server/src/main/java/service/AuctionService.java - payAuction()
- server/src/main/java/service/WalletService.java - payFromLocked()

**Cách fix**:
```
Wrap cả payAuction() trong database transaction:
1. Lock auction: SELECT...FOR UPDATE
2. Check status != PAID
3. Call walletService.payFromLockedTx() (pass connection)
4. Update status trong cùng transaction
5. Commit hoặc rollback tất cả
```

**Priority**: 🔴 CRITICAL - FIX NGAY (ảnh hưởng tiền)


## ⚠️ #5: DOUBLE PAYMENT

**Tác động**: Gọi pay API 2 lần nhanh → tiền bị trừ 2 lần

**File cần sửa**:
- server/src/main/java/service/AuctionService.java - payAuction()

**Cách fix**:
```
Trong transaction, sau lock auction:
if (status == PAID || status == COMPLETED) {
    return toDTO(auction);  // Idempotent
}

Lý do: Lần thứ 2 call pay sẽ thấy status đã PAID, return ngay (không trừ tiền)
```

**Priority**: 🔴 CRITICAL - FIX NGAY


## ⚠️ #6: AUTO-BID VƯỢT MAXBID

**Tác động**: Auto-bid có thể đặt giá vượt quá maxBid mà user đã set

**File cần sửa**:
- server/src/main/java/service/AutoBidService.java - registerAutoBid() line 50+

**Cách fix**:
```
Thêm 3 dòng validation trong registerAutoBid():
Auction auction = auctionRepo.findById(auctionId)...;
if (maxBid <= auction.getCurrentPrice()) {
    throw new IllegalArgumentException("maxBid phải > currentPrice");
}
```

**Priority**: 🔴 CRITICAL - FIX NGAY


---

# PHẦN 2: BỐN LỖI HIGH CẦN FIX TRƯỚC DEMO

## 🔶 #7: ANTI-SNIPING VÒNG LẶP VÔ HẠN

**Tác động**: Bid liên tục mỗi 20s trong 30s cuối → extend vô hạn → auction không bao giờ kết thúc

**File cần sửa**:
- server/src/main/java/model/auction/Auction.java
- server/src/main/java/service/AntiSnipingService.java

**Cách fix**:
```
Thêm field trong Auction:
private int extensionCount = 0;
public boolean canExtend() { return extensionCount < 3; }  // Max 3 extend

Thêm check trong AntiSnipingService.checkAndExtend():
if (!auction.canExtend()) return false;

Ghi nhận khi extend:
auction.recordExtension();
```

**Priority**: 🟠 HIGH - FIX TRƯỚC DEMO


## 🔶 #8: WALLET BALANCE NOT REFRESHED

**Tác động**: Bid 2 lần nhanh → lần 2 check balance sai (lấy old value)

**File cần sửa**:
- server/src/main/java/service/BiddingService.java - validateWalletBalance() line 201

**Cách fix**:
```
Thay vì dùng Bidder object:
    double available = realBidder.getAvailableBalance();

Dùng WalletService để lấy real-time:
    WalletSnapshot wallet = walletService.getWallet(bidderId);
    double available = wallet.getBalance() - wallet.getLockedBalance();
```

**Priority**: 🟠 HIGH - FIX TRƯỚC DEMO


## 🔶 #9: NO WALLET INIT ON USER REGISTER

**Tác động**: User register, nhưng wallet chưa tạo → bid sẽ fail

**File cần sửa**:
- server/src/main/java/service/UserService.java - register()

**Cách fix**:
```
Sau userRepo.save(user), thêm:
    WalletService walletService = new WalletService();
    walletService.initializeWallet(user.getId(), 0.0);
```

**Priority**: 🟠 HIGH - FIX TRƯỚC DEMO


## 🔶 #10: JAVAFX THREAD SAFETY

**Tác động**: WebSocket update UI ngoài JavaFX thread → crash GUI

**File cần sửa**:
- client/src/main/java/controller/AuctionDetailController.java (hoặc controller nào listen realtime)

**Cách fix**:
```
Wrap UI update:
@Override
public void onBidUpdate(String auctionId, BidDTO bidDTO) {
    Platform.runLater(() -> {
        updateChartUI(bidDTO);
        updatePriceLabel();
    });
}
```

**Priority**: 🟠 HIGH - FIX TRƯỚC DEMO


---

# PHẦN 3: CHECKLIST PRE-DEMO

Trước khi demo, chạy lại các test này để đảm bảo không có obvious bug:

- [ ] Test Authentication - Call API mà không login → reject
- [ ] Test Seller Ownership - Seller A edit Seller B auction → reject
- [ ] Test Bidding - Bid 2 lần nhanh, balance lock đúng
- [ ] Test Payment - Pay, check wallet balance đúng
- [ ] Test Double Payment - Pay 2 lần, lần 2 return ok (không trừ)
- [ ] Test Anti-Sniping - Bid mỗi 20s trong 30s cuối 5 lần → max 3 extend only
- [ ] Test Auto-Bid Register - Register maxBid = currentPrice → reject
- [ ] Test Wallet Init - Register user, bid ngay → không fail
- [ ] Test Realtime UI - WebSocket update chart → không crash
- [ ] Test Race Bid+Finish - Bid khi 2s end, timer finish khi 0.5s → bid reject

---

# PHẦN 4: ƯỚC TÍNH CÔNG SỨC

| Lỗi | Độ khó | Thời gian | Ghi chú |
|-----|--------|----------|---------|
| #1 Auth | Trung | 2-3h | Cần tạo JWT/token validation, thêm vào tất cả controller |
| #2 Seller Ownership | Dễ | 30 min | Thêm 1 if-check mỗi method (4 chỗ) |
| #3 Race Bid+Finish | Trung | 1-2h | Refresh + check status |
| #4 Payment Atomic | Khó | 2h | Refactor thành transaction |
| #5 Double Payment | Dễ | 30 min | Thêm idempotent check |
| #6 Auto-Bid MaxBid | Dễ | 15 min | 1 validation |
| #7 Anti-Sniping Limit | Dễ | 30 min | Counter + check |
| #8 Wallet Refresh | Dễ | 15 min | Gọi walletService thay Bidder obj |
| #9 Wallet Init | Dễ | 20 min | 1 line trong register |
| #10 JavaFX Thread | Dễ | 15 min | Wrap UI update vào Platform.runLater |
| **Tổng cộng** | | **~8-9h** | |

---

# PHẦN 5: CÁCH DETECT BUG (MANUAL TEST)

## Test #1: Authentication
```
Tool: Postman hoặc curl
Request: POST http://localhost:8080/api/auctions \
  -H "Content-Type: application/json" \
  -d '{"sellerId":"seller1","itemId":"item1",...}'

Hiện tại: 201 OK → BUG
Mong muốn: 401 Unauthorized
```

## Test #2: Seller Ownership
```
Scenario:
1. Login Seller A
2. Create auction A1
3. Logout, login Seller B
4. Try PUT /api/auctions/A1 với authorization của Seller B

Hiện tại: 200 OK update → BUG
Mong muốn: 403 Forbidden
```

## Test #3: Race Bid+Finish
```
Tool: 2 terminal
Terminal 1: Tạo auction, set end time = now + 5 sec
Terminal 2: Wait 4 sec, bid
Kết quả: Nếu bid accept → BUG, mong muốn reject
```

## Test #4: Double Payment
```
Tool: JMeter hoặc 2 curl song song
curl1 & curl2: POST /api/auctions/{id}/pay (cùng lúc)

Hiện tại: Có thể trừ tiền 2 lần → BUG
Mong muốn: Lần 2 return ok, không trừ
```

## Test #5: Anti-Sniping Loop
```
Script: Bid mỗi 20 giây, auction endTime = now + 100 sec
Sau 5 lần bid (mỗi bid extend +60s):
- Hiện tại: end time = now + 100 + 300 = 400s → vô hạn
- Mong muốn: extend tối đa 3 lần, end time max = now + 100 + 180 = 280s
```

---

# PHẦN 6: RECOMMENDATION PRIORITIZATION

**Thứ tự fix để minimize risk:**

1. **Auth** (2-3h) - PHẢI FIRST để security
2. **Seller Ownership** (30 min) - Dễ, critical
3. **Double Payment** (30 min) - Dễ, critical  
4. **Payment Atomic** (2h) - Khó nhưng cần
5. **Race Bid+Finish** (1-2h) - Khó nhưng cần
6. **Auto-Bid MaxBid** (15 min) - Dễ
7. **Wallet Init** (20 min) - Dễ
8. **Anti-Sniping Limit** (30 min) - Dễ
9. **Wallet Refresh** (15 min) - Dễ
10. **JavaFX Thread** (15 min) - Dễ

**Estimated timeline**: 8-9 giờ development + 2-3 giờ testing = ~11-12 giờ total

**Khuyến cáo**: Nếu demo trong 1-2 ngày, focus top 5. Các lỗi remaining (7-10) có thể fix sau khi demo để stabilize.

