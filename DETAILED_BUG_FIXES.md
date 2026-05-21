# CHI TIẾT LỖ HỔng + GỢI Ý FIX - PHẦN 2

## CRITICAL BUG #1: NO AUTHENTICATION CHECK

### Vấn đề
- UserController, AuctionController, BidController, AdminController **không kiểm tra auth token**
- Bất kỳ client nào gọi API đều được phục vụ
- Attacker có thể: tạo auction cho seller khác, cancel auction, pay, confirm, gọi admin function

### Code hiện tại
```java
// AuctionController.handleCreate() - line 88
private void handleCreate(HttpExchange exchange) throws Exception {
    String body = readBody(exchange);
    Map<String, Object> req = JsonUtil.fromJson(body, Map.class);
    String sellerId = getString(req, "sellerId");  // ← Lấy từ request, không verify
    // ...
    auctionService.createAuction(itemId, sellerId, startPrice, startTime, endTime);
}
```

### Gợi ý fix tối thiểu
```java
// 1. Tạo AuthUtil helper
public class AuthUtil {
    public static String extractUserIdFromRequest(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new SecurityException("Missing or invalid Authorization header");
        }
        String token = authHeader.substring(7);
        return validateAndExtractUserId(token);  // Validate JWT hoặc session
    }
    
    private static String validateAndExtractUserId(String token) {
        // Kiểm tra JWT signature, expiry, extract userId
        // Hoặc kiểm tra session token từ cache
        if (token == null || token.isBlank()) {
            throw new SecurityException("Invalid token");
        }
        return "extracted-user-id";
    }
}

// 2. Thêm auth check vào mỗi controller
public void handleCreate(HttpExchange exchange) throws Exception {
    String currentUserId = AuthUtil.extractUserIdFromRequest(exchange);  // ← NEW
    
    String body = readBody(exchange);
    Map<String, Object> req = JsonUtil.fromJson(body, Map.class);
    String sellerId = getString(req, "sellerId");
    
    // Validate current user = seller
    if (!currentUserId.equals(sellerId)) {
        throw new SecurityException("Seller ID mismatch");
    }
    
    auctionService.createAuction(itemId, sellerId, startPrice, startTime, endTime);
}
```

---

## CRITICAL BUG #2: SELLER CAN EDIT/DELETE OTHER'S AUCTION

### Vấn đề
- AuctionService.updateAuction() và deleteAuction() không check seller ownership
- Seller A có thể PUT /api/auctions/{seller_B_auction_id} để sửa

### Code hiện tại
```java
// AuctionService.updateAuction() - line 114
public AuctionDTO updateAuction(String auctionId, ...) throws SQLException {
    Auction auction = findAuctionOrThrow(auctionId);
    
    if (auction.getStatus() != AuctionStatus.OPEN) {
        throw new IllegalStateException("...");
    }
    // ← NO CHECK nếu auction.getSellerId() == currentSellerId
    // ...
}
```

### Gợi ý fix
```java
public AuctionDTO updateAuction(String auctionId, String currentSellerId, 
                                String itemName, ...) throws SQLException {
    Auction auction = findAuctionOrThrow(auctionId);
    
    // ← NEW: Ownership check
    if (!auction.getSellerId().equals(currentSellerId)) {
        throw new SecurityException("Không được sửa auction của seller khác");
    }
    
    if (auction.getStatus() != AuctionStatus.OPEN) {
        throw new IllegalStateException("Chỉ được sửa phiên OPEN");
    }
    // ...
}
```

---

## CRITICAL BUG #3: RACE CONDITION - BID + FINISH TIME

### Vấn đề
- Khi user bid gần thời gian kết thúc, có race giữa:
  - BiddingService.placeBid() → updateBidStateIfHigher() cập nhật DB
  - AuctionManager.notifyAuctionFinished() → updateStatus(FINISHED) vào DB
- Nếu finish win race, bid sau đó vẫn được accept (cập nhật giá trên FINISHED auction)

### Code hiện tại
```java
// BiddingService.placeBid() - line 88-105
boolean updated = auctionRepo.updateBidStateIfHigher(
    auctionId,
    transaction.getAmount(),
    transaction.getBidderId()
);

if (!updated) {
    throw new InvalidBidException("Giá đặt phải cao hơn giá hiện tại");
}

// updateWalletAfterSuccessfulBid()
updateWalletAfterSuccessfulBid(oldWinnerId, oldPrice, bidderId, amount, auctionId);
// ← Giá có thể được lock vào wallet, nhưng auction đã FINISHED
```

### Gợi ý fix
```java
// BiddingService.placeBid() - AFTER updateBidStateIfHigher
boolean updated = auctionRepo.updateBidStateIfHigher(auctionId, amount, bidderId);

if (!updated) {
    throw new InvalidBidException("Giá đặt phải cao hơn giá hiện tại");
}

// ← NEW: Refresh and check status
Auction freshAuction = auctionRepo.findById(auctionId)
    .orElseThrow(() -> new AuctionNotFoundException("Không tìm thấy phiên"));

if (freshAuction.getStatus() != AuctionStatus.RUNNING) {
    // Rollback bid update nếu có cơ chế, hoặc warn
    throw new AuctionClosedException(
        "Phiên đã kết thúc, bid không hợp lệ"
    );
}

updateWalletAfterSuccessfulBid(...);
```

---

## CRITICAL BUG #4: PAYMENT NOT ATOMIC

### Vấn đề
- AuctionService.payAuction() gọi walletService.payFromLocked() rồi updateStatus()
- Nếu payFromLocked() fail sau khi updateStatus(PAID), tiền không bị trừ nhưng status đã PAID

### Code hiện tại
```java
// AuctionService.payAuction() - line 196-231
public AuctionDTO payAuction(String auctionId, String payerId) throws SQLException {
    Auction auction = findAuctionOrThrow(auctionId);
    validatePayment(auction, payerId);
    
    if (auction.getStatus() == AuctionStatus.PAID) {
        return toDTO(auction);
    }
    
    double paymentAmount = auction.getCurrentPrice();
    
    walletService.payFromLocked(payerId, paymentAmount, auctionId, "...");
    // ← Nếu line này fail, status vẫn update
    
    auctionRepo.updateStatus(auctionId, AuctionStatus.PAID);
    // ← Đã update, không rollback
    
    Auction updated = auctionRepo.findById(auctionId)...
    return toDTO(updated);
}
```

### Gợi ý fix
```java
public AuctionDTO payAuction(String auctionId, String payerId) throws SQLException {
    Auction auction = findAuctionOrThrow(auctionId);
    validatePayment(auction, payerId);
    
    if (auction.getStatus() == AuctionStatus.PAID) {
        return toDTO(auction);
    }
    
    double paymentAmount = auction.getCurrentPrice();
    
    // ← Wrap trong transaction
    try (Connection c = DatabaseConfig.getInstance().getConnection()) {
        c.setAutoCommit(false);
        
        try {
            // Trừ tiền
            walletService.payFromLockedTx(c, payerId, paymentAmount, auctionId, "...");
            
            // Cập nhật status
            auctionRepo.updateStatusTx(c, auctionId, AuctionStatus.PAID);
            
            c.commit();
        } catch (Exception e) {
            c.rollback();
            throw e;
        }
    }
    
    Auction updated = auctionRepo.findById(auctionId)...
    return toDTO(updated);
}
```

---

## CRITICAL BUG #5: DOUBLE PAYMENT

### Vấn đề
- Call pay API 2 lần, cả 2 request check status != PAID, cả 2 pass, trừ tiền 2 lần

### Code hiện tại
```java
// AuctionService.payAuction() - line 204
if (auction.getStatus() == AuctionStatus.PAID) {
    return toDTO(auction);
}
// ← Check, nhưng nếu 2 request gọi song song trước cái đầu update xong DB, 2 cái đều pass
```

### Gợi ý fix
```java
public AuctionDTO payAuction(String auctionId, String payerId) throws SQLException {
    // ← Wrap trong transaction, locking auction
    try (Connection c = DatabaseConfig.getInstance().getConnection()) {
        c.setAutoCommit(false);
        
        Auction auction = auctionRepo.findByIdForUpdate(c, auctionId);  // SELECT FOR UPDATE
        
        if (auction.getStatus() == AuctionStatus.PAID || 
            auction.getStatus() == AuctionStatus.COMPLETED) {
            c.rollback();
            return toDTO(auction);  // Idempotent return
        }
        
        validatePayment(auction, payerId);
        walletService.payFromLockedTx(c, payerId, auction.getCurrentPrice(), auctionId, "...");
        auctionRepo.updateStatusTx(c, auctionId, AuctionStatus.PAID);
        
        c.commit();
    }
    
    return toDTO(auctionRepo.findById(auctionId).get());
}
```

---

## CRITICAL BUG #6: AUTO-BID CAN EXCEED MAXBID

### Vấn đề
- registerAutoBid không validate maxBid > currentPrice
- Nếu currentPrice = 1000, maxBid = 1000, increment = 100, nextBid = 1100 > maxBid

### Code hiện tại
```java
// AutoBidService.registerAutoBid() - line 50-83
public void registerAutoBid(String auctionId, String bidderId, 
                            double maxBid, double increment) throws SQLException {
    if (maxBid <= 0) {
        throw new IllegalArgumentException("maxBid phải lớn hơn 0");
    }
    if (increment <= 0) {
        throw new IllegalArgumentException("increment phải lớn hơn 0");
    }
    
    Auction auction = auctionRepo.findById(auctionId)...
    
    if (auction.getSellerId() != null && auction.getSellerId().equals(bidderId)) {
        throw new InvalidBidException("Seller không được auto-bid");
    }
    
    // ← NO CHECK: maxBid > currentPrice
    
    AutoBid autoBid = new AutoBid(auctionId, bidderId, maxBid, increment);
    autoBidRepo.save(autoBid);
    triggerAutoBids(auctionId);
}
```

### Gợi ý fix
```java
public void registerAutoBid(String auctionId, String bidderId, 
                            double maxBid, double increment) throws SQLException {
    if (maxBid <= 0) {
        throw new IllegalArgumentException("maxBid phải lớn hơn 0");
    }
    if (increment <= 0) {
        throw new IllegalArgumentException("increment phải lớn hơn 0");
    }
    
    Auction auction = auctionRepo.findById(auctionId)...
    
    if (auction.getSellerId() != null && auction.getSellerId().equals(bidderId)) {
        throw new InvalidBidException("Seller không được auto-bid");
    }
    
    // ← NEW: Validation
    if (maxBid <= auction.getCurrentPrice()) {
        throw new IllegalArgumentException(
            "maxBid phải cao hơn giá hiện tại: " + auction.getCurrentPrice()
        );
    }
    
    AutoBid autoBid = new AutoBid(auctionId, bidderId, maxBid, increment);
    autoBidRepo.save(autoBid);
    triggerAutoBids(auctionId);
}
```

---

## HIGH BUG #1: ANTI-SNIPING INFINITE EXTEND LOOP

### Vấn đề
- Nếu user bid liên tục mỗi 20s, và threshold=30s, mỗi bid trigger extend+60s
- Auction không bao giờ kết thúc

### Code hiện tại
```java
// AntiSnipingService.checkAndExtend() - line 32
public boolean checkAndExtend(Auction auction, long thresholdSec, long extensionSec) {
    // ...
    long secondsLeft = ChronoUnit.SECONDS.between(LocalDateTime.now(), auction.getEndTime());
    if (secondsLeft <= 0 || secondsLeft > thresholdSec) return false;
    
    auctionManager.extendAuction(auction, extensionSec);
    // ← Không limit số lần extend
    return true;
}
```

### Gợi ý fix
```java
// Thêm field vào Auction model
public class Auction extends Entity {
    private int extensionCount = 0;
    private static final int MAX_EXTENSIONS = 3;
    
    public void recordExtension() {
        extensionCount++;
    }
    
    public boolean canExtend() {
        return extensionCount < MAX_EXTENSIONS;
    }
}

// AntiSnipingService
public boolean checkAndExtend(Auction auction, long thresholdSec, long extensionSec) {
    if (auction == null) return false;
    if (auction.getStatus() != AuctionStatus.RUNNING) return false;
    if (!auction.canExtend()) return false;  // ← Check limit
    
    long secondsLeft = ChronoUnit.SECONDS.between(LocalDateTime.now(), auction.getEndTime());
    if (secondsLeft <= 0 || secondsLeft > thresholdSec) return false;
    
    try {
        auctionManager.extendAuction(auction, extensionSec);
        auction.recordExtension();  // ← Track
        return true;
    } catch (Exception e) {
        logger.warning("[AntiSniping] Error extending: " + e.getMessage());
        return false;
    }
}
```

---

## HIGH BUG #2: WALLET BALANCE NOT REFRESHED BEFORE CHECK

### Vấn đề
- validateWalletBalance() dùng Bidder object đã load từ constructor
- Nếu user bid 2 lần nhanh, lần 2 nhìn available balance lầu

### Code hiện tại
```java
// BiddingService.placeBid() - line 83
validateWalletBalance(bidderId, amount, oldWinnerId, oldPrice);
// validateWalletBalance() dùng user từ constructor, không refresh

// BiddingService.validateWalletBalance() - line 201-235
private void validateWalletBalance(String bidderId, ...) throws SQLException {
    User bidder = userRepo.findById(bidderId)  // ← Đọc từ DB
        .orElseThrow(() -> new InvalidBidException("Không tìm thấy bidder"));
    
    if (!(bidder instanceof Bidder realBidder)) {
        return;
    }
    
    double available = realBidder.getAvailableBalance();  // ← NHƯNG Bidder.getAvailableBalance() tính từ fields
    // Nếu model lưu cache, sẽ sai
}
```

### Gợi ý fix
```java
// Trong BiddingService.placeBid()
private void validateWalletBalance(String bidderId, ...) throws SQLException {
    // ← Lấy WalletSnapshot từ DB, tính real-time
    WalletSnapshot wallet = walletService.getWallet(bidderId);
    
    double available = wallet.getBalance() - wallet.getLockedBalance();
    
    double requiredAmount;
    if (oldWinnerId != null && oldWinnerId.equals(bidderId)) {
        requiredAmount = amount - oldPrice;
    } else {
        requiredAmount = amount;
    }
    
    if (requiredAmount <= 0) return;
    
    if (available < requiredAmount) {
        throw new InvalidBidException(
            String.format(
                "Số dư khả dụng không đủ. Cần: %.2f, khả dụng: %.2f",
                requiredAmount, available
            )
        );
    }
}
```

---

## MEDIUM BUG #1: NO WALLET INIT ON USER CREATE

### Vấn đề
- User register, nhưng wallet chưa được tạo
- Gọi bid ngay sẽ fail nếu wallet chưa init

### Gợi ý fix
```java
// UserService.register() - add wallet init
public UserDTO register(String username, String password, String email,
                        Collection<Role> requestedRoles, String extraParam,
                        boolean allowAdmin) throws SQLException {
    validateRegisterInput(username, password, email);
    
    // ... tạo user ...
    user.setRoles(roles);
    userRepo.save(user);
    
    // ← NEW: Init wallet
    WalletService walletService = new WalletService();
    walletService.initializeWallet(user.getId(), 0.0);  // balance=0 lúc đầu
    
    return toDTO(user);
}

// WalletService.initializeWallet()
public void initializeWallet(String userId, double initialBalance) throws SQLException {
    try (Connection c = DatabaseConfig.getInstance().getConnection()) {
        String sql = "INSERT INTO wallets(user_id, balance, locked_balance) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            stmt.setString(1, userId);
            stmt.setDouble(2, initialBalance);
            stmt.setDouble(3, 0.0);
            stmt.executeUpdate();
        }
    }
}
```

---

## MEDIUM BUG #2: JAVAFX THREAD SAFETY - UI UPDATE FROM WEBSOCKET

### Vấn đề
- RealtimeServer broadcast update → RealtimeClient.onMessage() → AuctionDetailController.update()
- Update UI ngoài JavaFX Application Thread → crash

### Gợi ý fix
```java
// AuctionDetailController - trong websocket callback
@Override
public void onBidUpdate(String auctionId, BidDTO bidDTO) {
    if (!auctionId.equals(currentAuctionId)) return;
    
    // ← Wrap UI update vào JavaFX thread
    Platform.runLater(() -> {
        // Update UI elements
        updateChart(bidDTO);
        updatePriceLabel(bidDTO.getAmount());
        updateWinnerLabel(bidDTO.getBidderUsername());
    });
}
```

---

## Test script gợi ý

```bash
# Test auth
curl -X POST http://localhost:8080/api/auctions \
  -H "Content-Type: application/json" \
  -d '{"sellerId":"seller1","itemId":"item1",...}'
  # Should reject nếu không có Authorization header

# Test seller ownership
curl -X PUT http://localhost:8080/api/auctions/auction_of_seller_B \
  -H "Authorization: Bearer token_of_seller_A" \
  -H "Content-Type: application/json" \
  -d '{...}'
  # Should reject

# Test race condition bid+finish
# Script: bid khi 5s còn lại, timer finish khi 3s còn lại
# Kết quả: bid phải reject

# Test double payment
# Script: pay(auctionId) x 2 song song
# Kết quả: 1 cái success, 1 cái return ok (idempotent)
```

---

**Tài liệu này chứa chi tiết từng lỗi critical + high + gợi ý fix code cụ thể**

