# PHÂN TÍCH LỖ HỔng/RỦI RO - DỰ ÁN ĐẤU GIÁ TRỰC TUYẾN

## 1. DANH SÁCH LỖ HỔng CẦN FIX

| Mức độ | Nhóm | Lỗ hổng/Rủi ro | File/Class/Method liên quan | Vì sao nguy hiểm | Cách kiểm tra | Gợi ý fix tối thiểu |
|-------|------|---|---|---|---|---|
| **CRITICAL** | Auth/User | NO AUTHENTICATION CHECK - Các API endpoint không kiểm tra authorization | UserController, AuctionController, BidController, AdminController | Bất kỳ client nào cũng có thể tạo auction cho seller khác, cancel, pay, confirm, admin function | Call API với bất kỳ sellerId/userId nào để tạo auction, cancel, pay, confirm | Thêm auth token validation, kiểm tra JWT hoặc session token ở mỗi endpoint |
| **CRITICAL** | Auction Mgmt | SELLER EDIT/DELETE AUCTION OF OTHERS - Không validate seller ownership | AuctionController.handleUpdate(), handleDelete() - line 60-64 | Seller A có thể sửa/xóa auction của Seller B | Seller A đăng nhập, call PUT /api/auctions/{other_seller_auction_id} | Thêm kiểm tra: `if (!auction.getSellerId().equals(currentSellerId)) throw error;` |
| **CRITICAL** | Bidding | SELLER CAN BID ON OWN AUCTION - Seller có thể tự bid sản phẩm mình | BiddingService.placeBid() line 76 - check có không đủ | Nếu validation là null hoặc blank sellerId, check sẽ bypass. Seller tự bid để nâng giá | Seller tạo auction, gọi bid với chính auctionId của mình | Thêm check: `if (latestAuction.getSellerId() == null || latestAuction.getSellerId().isBlank())` |
| **CRITICAL** | Concurrency | RACE CONDITION BID + FINISH SAME TIME - Thread race giữa bid update và auction finish | BiddingService.placeBid() + AuctionManager.notifyAuctionFinished() | Bid có thể được accept khi auction đã hết hạn (DB update xảy ra sau finish) | Bid rất gần thời gian end + finish timer chạy cùng lúc | Sau updateBidStateIfHigher, kiểm tra lại auction status, nếu FINISHED thì reject |
| **CRITICAL** | Wallet | PAYMENT NOT ATOMIC - Lock tiền và PAID status update không atomic | WalletService.payFromLocked() line 249-330, AuctionService.payAuction() line 196-231 | Nếu payFromLocked fail sau khi update DB status sang PAID, tiền không bị trừ nhưng status đã PAID | Tạo 2 thread song song pay cùng auction, inject error vào giữa update status | Kết hợp update status + wallet transaction trong 1 DB transaction |
| **CRITICAL** | Wallet | DOUBLE PAYMENT - Có thể gọi pay API 2 lần | AuctionService.payAuction() line 204 - check status PAID nhưng sau đó call wallet.payFromLocked | Nếu cả 2 request gọi trước khi status update xong, lock state sẽ bị release 2 lần | gọi pay API 2 lần nhanh | Check DB trước cập nhật, nếu đã PAID thì return ngay (idempotent) |
| **CRITICAL** | Auto-bid | AUTO-BID VƯỢT MAXBID - Auto-bid có thể đặt giá vượt maxBid | AutoBidStrategy.execute() line 67-70 | nextBid có thể vượt maxBid nếu increment quá lớn. `nextBid = maxBid + 1` sẽ fail, nhưng logic không validate increment vs maxBid lúc register | Register auto-bid với increment > (maxBid - currentPrice), trigger auto-bid | Validate khi registerAutoBid: `if (maxBid <= currentPrice) throw error` |
| **HIGH** | Anti-sniping | ANTI-SNIPING EXTEND VÒNG LẶP - Extend có thể vô hạn nếu bid liên tục trong 30s cuối | AntiSnipingService.checkAndExtend() + BiddingService.placeBid() line 114 | Nếu user bid liên tục trong 30s cuối, mỗi bid sẽ extend +60s, auction không bao giờ kết thúc | Bid liên tục mỗi 20s trong 30s cuối của auction | Thêm limit: max extend 3-5 lần hoặc max extend duration (e.g., +5 minutes total) |
| **HIGH** | Bidding | NO VALIDATE ENOUGH WALLET BALANCE - placeBid kiểm tra balance nhưng bidder không load từ DB | BiddingService.placeBid() line 83 - validateWalletBalance() | Nếu Bidder obj không được refresh, available balance có thể sai | User A có 100k, bid 50k. Server không refresh User obj, bid lại 60k (available=100k còn lưu), total=110k > balance | Trước validateWalletBalance, refresh user từ DB: `bidder = userRepo.findById(bidderId)` |
| **HIGH** | Realtime | MEMORY LEAK - Client disconnect nhưng không remove from observer list | RealtimeServer.onClose() line 30-32 remove từ clients set, nhưng AuctionNotifier có lưu reference đến RealtimeServer | Lâu dài, memory sẽ tăng | Monitor server memory khi client connect/disconnect liên tục | Check AuctionNotifier.unregister() được gọi khi disconnect, đảm bảo clean up |
| **HIGH** | Auction Mgmt | NO VALIDATE EDIT ONLY WHEN OPEN - Sửa auction khi RUNNING hoặc FINISHED | AuctionService.updateAuction() line 124-126 | Check OK nhưng không check nếu auction đã FINISHED hay CANCELED | Tạo auction, start, gọi PUT update khi RUNNING | Hằng số đã check đúng, nhưng test kỹ case FINISHED, CANCELED |
| **HIGH** | Bidding | CURRENTPRICE ROLLBACK - Nếu bid fail sau update DB, currentPrice không rollback | BiddingService.placeBid() line 88-105 | Nếu wallet.lockAmount fail sau updateBidStateIfHigher, DB đã update giá nhưng payment fail | Bid khi user balance đủ lúc check nhưng khác lúc lock | Bước lock phải xảy ra TRƯỚC updateBidStateIfHigher, hoặc wrap trong transaction |
| **MEDIUM** | Bidding | NO FORCE REFRESH AUCTION BEFORE BID - Auction object có thể stale | BiddingService.placeBid() line 73 findById sau updateAuctionStatus, nhưng không lock | 2 bid gần đồng thời, thứ 2 nhìn old currentPrice | Bid 100, bid 101 đồng thời | BidExecutor đã lock, nhưng cần refresh FRESH từ DB trong lock |
| **MEDIUM** | Auto-bid | AUTO-BID SELF TRIGGER - Auto-bid có thể trigger chính nó | AutoBidStrategy line 50-52 check currentWinnerId, nhưng nếu trước đó auto-bid thắng rồi, trigger lại sẽ skip | Nếu auto-bid A đặt 100 tạo bid transaction, nhưng auto-bid B + C đang pending, trigger sẽ skip A | Đa auto-bid, 1 thắng, trigger lại | Logic đúng, nhưng test case cần đầy đủ |
| **MEDIUM** | Auction Mgmt | STALE AUCTION STATUS UI - Client show RUNNING nhưng server đã FINISHED | AuctionDetailController client không auto-refresh hoặc refresh delay lâu | User bid gần end, server finish, UI còn show RUNNING | Client connect realtime nhưng timeout hoặc delay websocket | Refresh auction status trước show detail, add realtime listener update UI |
| **MEDIUM** | Wallet | NO CHECK WALLET EXIST WHEN CREATEUSER - User tạo nhưng wallet chưa được init | UserService.register(), BiddingService không check user có wallet không | User register, gọi ngay bid sẽ fail nếu wallet chưa init | Register new user, bid ngay | Khi register user, đồng thời tạo wallet record với balance=0, locked=0 |
| **MEDIUM** | Concurrency | LOST UPDATE - 2 bid trên cùng auction không locking DB row | BidRepository.save() không INSERT...SELECT FOR UPDATE, AuctionRepository.updateBidStateIfHigher() không lock | Bid 100, bid 101 gần đồng thời, 2 transaction đều thấy currentPrice=start_price, 2 cái đều pass | Concurrent bid stress test | updateBidStateIfHigher cần SELECT...FOR UPDATE hoặc optimistic lock version |
| **MEDIUM** | Realtime | JAVAFX THREAD ISSUE - Notify observers không đảm bảo gọi trên JavaFX thread | AuctionDetailController update UI từ websocket callback | UI thread conflict, crash | Bid realtime, xem chart update | Wrap UI update vào Platform.runLater() |
| **LOW** | Auth | NO PASSWORD STRENGTH VALIDATION - Password 6 ký tự là enough | UserService.validateRegisterInput() line 127-128 | Yếu tuy không critical | Đăng ký password "123456" pass | Tăng tối thiểu 8 ký tự, hoặc kiểm tra uppercase/number |
| **LOW** | Realtime | NO PING/PONG TIMEOUT - Websocket client không auto reconnect | RealtimeClient không track ping/pong timeout | Client disconnect im lặng, UI không biết | Disconnect network, xem UI có notify không | Add ping timeout + auto reconnect |
| **LOW** | Auction Mgmt | TIMEZONE ISSUE - Thời gian gửi client có timezone không? | Auction startTime/endTime so sánh với LocalDateTime.now() | Nếu client gửi time with timezone nhưng server parse as local, sẽ sai | Demo qua multiple timezone | Đảm bảo thống nhất UTC hoặc parse timezone đúng |

---

## 2. TOP 10 LỖI CẦN FIX TRƯỚC DEMO/TEST

1. **NO AUTHENTICATION** - Thêm auth check ở UserController, AuctionController, AdminController. Bắt buộc: check JWT token hoặc session, validate role (SELLER cho create auction, ADMIN cho cancel).

2. **SELLER EDIT/DELETE OTHER'S AUCTION** - Thêm ownership check: `validateOwnership(auction, currentSellerId)` ở updateAuction, deleteAuction.

3. **RACE CONDITION BID + FINISH** - Sau placeBid thành công, refresh auction status, nếu FINISHED reject bid.

4. **PAYMENT NOT ATOMIC** - Wrap payAuction transaction: nếu lockWalletForUpdate + updateBalance fail, rollback status update.

5. **DOUBLE PAYMENT** - Thêm idempotent check: `if (status == PAID) return; if (status == COMPLETED) return;` ở payAuction trước gọi wallet.

6. **AUTO-BID VƯỢT MAXBID** - Validate logic: `if (maxBid <= currentPrice) throw "maxBid phải > currentPrice"`.

7. **ANTI-SNIPING VÒNG LẶP** - Add max extend limit (3-5 lần) hoặc max total extension time (5 min).

8. **WALLET BALANCE NOT REFRESHED** - Trước validateWalletBalance, call `userRepo.findById(bidderId)` để refresh.

9. **AUCTION STALE STATUS** - Client refresh auction detail từ API trước show, thêm realtime listener để auto-update UI.

10. **NO WALLET INIT ON USER CREATE** - UserService.register() đồng thời gọi walletService.createWallet(userId) hoặc tạo DB record.

---

## 3. NHỮNG PHẦN KHÔNG CẦN FIX NGAY

✅ **AuctionManager + Scheduler** - Logic OK, có lock, có cancel timer đúng, startup sync OK.

✅ **NormalBidStrategy** - Validate đủ: check status, time, amount > currentPrice.

✅ **AutoBidStrategy** - Logic tính toán increment, maxBid OK. Chỉ cần validate maxBid > currentPrice lúc register.

✅ **AntiSnipingService** - Cơ chế extend OK, chỉ cần add limit để tránh vòng lặp vô hạn.

✅ **WalletService** - Transaction lock OK, rollback đúng. Chỉ cần atomic giữa wallet + status.

✅ **BidRepository** - Query đúng WHERE, ORDER đúng.

✅ **UserService hash password** - SHA-256 OK (tuy lý tưởng hơn nên dùng bcrypt, nhưng không critical).

✅ **Role validation** - Không cho register ADMIN OK, SELLER tự động thêm BIDDER role OK.

✅ **Bid History** - Lưu đủ bid hợp lệ, không lưu reject bid (OK, design chấp nhận).

---

## 4. CÁC TEST CẦN CHẠY TRƯỚC DEMO

### 4.1 Test Authentication & Authorization

```
[TEST-AUTH-1] Login với username/password đúng → return user + token ✓
[TEST-AUTH-2] Login với password sai → throw error ✓
[TEST-AUTH-3] Call API /api/auctions/create mà không send token → MUST REJECT (HIỆN TẠI KHÔNG CÓ CHECK)
[TEST-AUTH-4] Seller A tạo auction của Seller B (khác sellerId) → MUST REJECT
[TEST-AUTH-5] Bidder call DELETE /api/auctions/{id} → MUST REJECT (chỉ seller/admin)
[TEST-AUTH-6] Admin call /api/admin/auctions/cancel → allow ✓
```

### 4.2 Test Seller Auction Management

```
[TEST-SELLER-1] Create auction khi OPEN → allow ✓
[TEST-SELLER-2] Edit auction khi OPEN → allow ✓
[TEST-SELLER-3] Edit auction khi RUNNING → reject ✓
[TEST-SELLER-4] Edit auction khi FINISHED → reject ✓
[TEST-SELLER-5] Delete auction khi OPEN → allow ✓
[TEST-SELLER-6] Delete auction khi RUNNING → reject ✓
[TEST-SELLER-7] Create auction với startPrice ≤ 0 → reject ✓
[TEST-SELLER-8] Seller A edit auction của Seller B → MUST REJECT
[TEST-SELLER-9] Seller A delete auction của Seller B → MUST REJECT
```

### 4.3 Test Bidding

```
[TEST-BID-1] Place bid khi auction OPEN (chưa RUNNING) → reject ✓
[TEST-BID-2] Place bid khi auction RUNNING → allow ✓
[TEST-BID-3] Place bid khi auction FINISHED → reject ✓
[TEST-BID-4] Place bid < currentPrice → reject ✓
[TEST-BID-5] Place bid = currentPrice → reject ✓
[TEST-BID-6] Place bid > currentPrice → allow ✓
[TEST-BID-7] Place bid > wallet balance → reject ✓
[TEST-BID-8] Place bid lúc wallet balance = bid amount → allow ✓
[TEST-BID-9] Seller tự bid auction của mình → MUST REJECT
[TEST-BID-10] 2 bid gần đồng thời (race condition) → cái cao hơn thắng ✓
[TEST-BID-11] Bid gần time end → trigger anti-sniping extend ✓
[TEST-BID-12] Bid vào lúc auction tự động finish → MUST REJECT (race condition fix)
```

### 4.4 Test Auto-Bidding

```
[TEST-AUTOBID-1] Register auto-bid với maxBid > currentPrice → allow ✓
[TEST-AUTOBID-2] Register auto-bid với maxBid ≤ currentPrice → MUST REJECT
[TEST-AUTOBID-3] Manual bid trigger auto-bid → auto-bid auto place bid ✓
[TEST-AUTOBID-4] Auto-bid place bid > currentPrice nhưng ≤ maxBid → allow ✓
[TEST-AUTOBID-5] Auto-bid place bid > maxBid → MUST REJECT
[TEST-AUTOBID-6] Seller register auto-bid trên auction của mình → MUST REJECT ✓
[TEST-AUTOBID-7] 2 auto-bid cùng maxBid → ai ID lớn hơn thắng? (PriorityQueue)
[TEST-AUTOBID-8] Auto-bid trigger vòng lặp (A→B→A) → MUST NOT HAPPEN (A skip vì đang winning)
```

### 4.5 Test Anti-Sniping

```
[TEST-ANTISNIPING-1] Bid khi >30s còn lại → không extend
[TEST-ANTISNIPING-2] Bid khi 15s còn lại → extend +60s
[TEST-ANTISNIPING-3] Bid liên tục mỗi 20s trong 30s cuối → MUST CAP số lần extend (HIỆN TẠI KHÔNG)
[TEST-ANTISNIPING-4] Bid sau extend → timer cũ cancel, schedule timer mới ✓
```

### 4.6 Test Wallet & Payment

```
[TEST-WALLET-1] Deposit vào wallet → balance tăng ✓
[TEST-WALLET-2] Place bid → locked balance tăng, available = balance - locked ✓
[TEST-WALLET-3] Outbid → old winner unlocked ✓
[TEST-WALLET-4] Payment → balance trừ, locked trừ, status → PAID ✓
[TEST-WALLET-5] Call pay 2 lần → lần 2 phải idempotent (return ok, không trừ lại) (HIỆN TẠI KHÔNG)
[TEST-WALLET-6] Call pay vào lúc wallet transaction fail → status phải rollback (HIỆN TẠI KHÔNG)
[TEST-WALLET-7] New user register → wallet auto init với balance=0 (HIỆN TẠI KHÔNG)
[TEST-WALLET-8] Place bid rồi immediately pay auction khác → locked balance của 2 phiên đúng ✓
```

### 4.7 Test Auction Lifecycle

```
[TEST-LIFECYCLE-1] OPEN → khi time reach startTime → RUNNING (server update) ✓
[TEST-LIFECYCLE-2] RUNNING → khi time reach endTime → FINISHED (scheduler) ✓
[TEST-LIFECYCLE-3] FINISHED → pay → PAID ✓
[TEST-LIFECYCLE-4] PAID → confirm received → COMPLETED ✓
[TEST-LIFECYCLE-5] Server restart → RUNNING auction có scheduler resume ✓
[TEST-LIFECYCLE-6] OPEN khi server restart → sync status đúng ✓
[TEST-LIFECYCLE-7] Admin cancel RUNNING → status → CANCELED ✓
[TEST-LIFECYCLE-8] Can't cancel FINISHED → reject ✓
```

### 4.8 Test Concurrency

```
[TEST-CONCURRENT-1] 2 bid gần lúc same time (1ms interval) → 1 cái reject, 1 cái accept ✓
[TEST-CONCURRENT-2] Bid + Finish gần lúc same time → bid reject nếu finish xảy ra trước (FIX NEEDED)
[TEST-CONCURRENT-3] Bid + Extension gần lúc same time → bid accept, end time extend ✓
[TEST-CONCURRENT-4] 2 payment gần lúc same time → 1 cái reject, 1 cái accept (idempotent FIX NEEDED)
```

### 4.9 Test Client UI

```
[TEST-CLIENT-1] Login → navigate dashboard ✓
[TEST-CLIENT-2] View auction detail → data from API match DB ✓
[TEST-CLIENT-3] Realtime bid update → UI chart update mà không crash ✓
[TEST-CLIENT-4] Network disconnect → show error, allow retry ✓
[TEST-CLIENT-5] Back từ bid history → return auction detail (check navigation)
[TEST-CLIENT-6] Refresh data → chart reload ✓
```

---

## 5. ESTIMATE EFFORT & PRIORITY

| Fix | Khó độ | Thời gian | Ưu tiên | 
|-----|--------|----------|--------|
| Add Auth Check | Trung | 2-3h | 1 (gây lỗi security critical) |
| Seller Ownership Check | Dễ | 30 min | 2 (1 line check mỗi method) |
| Race Bid+Finish | Khó | 1-2h | 3 (cần refresh + check) |
| Payment Atomic | Khó | 2h | 4 (transaction refactor) |
| Double Payment Idempotent | Dễ | 30 min | 5 (3 line check) |
| Auto-Bid MaxBid | Dễ | 15 min | 6 (1 validation) |
| Anti-Sniping Limit | Dễ | 30 min | 7 (counter + check) |
| Wallet Refresh | Dễ | 15 min | 8 (1 line) |
| Wallet Init on Register | Dễ | 30 min | 9 (1 call) |
| Client Realtime UI | Trung | 1h | 10 (Platform.runLater) |

---

## KHUYẾN CÁO

1. **Auth là bắt buộc** - Hiện tại không có token validation, bất kỳ ai gọi API đều được. Phải thêm ngay.

2. **Test Concurrency** - Chạy JMeter hoặc stress test ít nhất 100 concurrent bid vào cùng 1 auction.

3. **Database Lock** - updateBidStateIfHigher nên dùng SELECT...FOR UPDATE để tránh lost update.

4. **Transaction Isolation** - Set transaction level = REPEATABLE_READ hoặc SERIALIZABLE để tránh dirty read.

5. **Logging** - Thêm detailed log vào placeBid, payAuction, updateBid để track issue.

---

**Generated**: May 21, 2026
**Analyzer**: GitHub Copilot
**Project**: Online Auction System

