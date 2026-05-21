# TEST PLAN - ĐẤU GIÁ TRỰC TUYẾN

## EXECUTIVE SUMMARY

Dự án đấu giá trực tuyến hiện có **23 lỗ hổng/rủi ro**:
- **6 CRITICAL** - Gây sai tiền, bảo mật, crash
- **4 HIGH** - Gây logic sai
- **13 MEDIUM/LOW** - Ảnh hưởng nhỏ

**Phải fix ≥10 lỗi CRITICAL+HIGH trước demo**, sau đó test lại với cases dưới.

---

## I. TEST SUITE: AUTH & SECURITY

### Test Case 1.1: Anonymous User Cannot Create Auction
```
GIVEN: Client chưa login
WHEN: POST /api/auctions
       Body: {"sellerId":"seller1","itemId":"item1",...}
THEN: Response 401 Unauthorized (hoặc 403 Forbidden)

CURRENT: ❌ 201 Created (BUG)
EXPECTED: ✅ 401 Unauthorized
```

### Test Case 1.2: Token Validation
```
GIVEN: Client login, get token
WHEN: POST /api/auctions with header Authorization: Bearer invalid_token
THEN: Response 401 Unauthorized

CURRENT: ❌ Không kiểm tra token (BUG)
EXPECTED: ✅ 401 Unauthorized
```

### Test Case 1.3: Seller A Cannot Edit Seller B Auction
```
GIVEN: 
  - Seller A login, create auction A1
  - Seller B login
WHEN: PUT /api/auctions/{A1_id}
      Header: Authorization: Bearer token_of_B
THEN: Response 403 Forbidden

CURRENT: ❌ 200 OK (BUG)
EXPECTED: ✅ 403 Forbidden
```

### Test Case 1.4: Admin Only Can Cancel Auction
```
GIVEN: Bidder login
WHEN: POST /api/admin/auctions/{id}/cancel
THEN: Response 403 Forbidden

CURRENT: ❌ Không kiểm tra role (BUG)
EXPECTED: ✅ 403 Forbidden
```

---

## II. TEST SUITE: AUCTION MANAGEMENT

### Test Case 2.1: Create Auction with Positive Price
```
GIVEN: Seller login
WHEN: POST /api/auctions
      Body: {"startPrice":500,...}
THEN: Response 201 Created with auctionId

CURRENT: ✅ OK
EXPECTED: ✅ OK
```

### Test Case 2.2: Create Auction with Zero/Negative Price
```
GIVEN: Seller login
WHEN: POST /api/auctions
      Body: {"startPrice":-100,...}
THEN: Response 400 Bad Request

CURRENT: ✅ OK (check line 112)
EXPECTED: ✅ 400 Bad Request
```

### Test Case 2.3: Edit Auction Only When OPEN
```
GIVEN: Seller create auction A1 (status=OPEN)
WHEN: Wait until startTime, auction becomes RUNNING
      PUT /api/auctions/{A1_id}
THEN: Response 400 "Chỉ được sửa phiên OPEN"

CURRENT: ✅ OK (check line 124-126)
EXPECTED: ✅ 400 Error
```

### Test Case 2.4: Delete Auction Only When Not RUNNING
```
GIVEN: Auction status=RUNNING
WHEN: DELETE /api/auctions/{id}
THEN: Response 400 "Không thể xóa phiên đang diễn ra"

CURRENT: ✅ OK (check line 158-160)
EXPECTED: ✅ 400 Error
```

---

## III. TEST SUITE: BIDDING LOGIC

### Test Case 3.1: Bid Only When RUNNING
```
GIVEN: Auction status=OPEN
WHEN: POST /api/bids (auctionId, bidderId, amount)
THEN: Response 400 "Phiên chưa RUNNING"

CURRENT: ✅ OK (NormalBidStrategy line 34-38)
EXPECTED: ✅ OK
```

### Test Case 3.2: Bid Amount Must > Current Price
```
GIVEN: currentPrice=100
WHEN: POST /api/bids (amount=100)
THEN: Response 400 "Giá phải cao hơn giá hiện tại"

CURRENT: ✅ OK (line 64-71)
EXPECTED: ✅ OK
```

### Test Case 3.3: Seller Cannot Bid Own Auction
```
GIVEN: Seller A create auction A1
WHEN: POST /api/bids (auctionId=A1, bidderId=Seller_A)
THEN: Response 400 "Seller không được đặt giá"

CURRENT: ✅ OK (line 76-78)
EXPECTED: ✅ OK
```

### Test Case 3.4: Update Current Winner on Higher Bid
```
GIVEN: Auction with currentWinner=User1, currentPrice=100
WHEN: POST /api/bids (bidderId=User2, amount=150)
THEN: 
  - Response 200 OK
  - currentWinner=User2
  - currentPrice=150

CURRENT: ✅ OK (updateBid line 79-82)
EXPECTED: ✅ OK
```

### Test Case 3.5: Race Condition - 2 Bid Same Time
```
GIVEN: currentPrice=100
WHEN: Thread1: bid 150, Thread2: bid 120 (cùng lúc)
THEN: 
  - Thread1 succeed (150 > 100)
  - Thread2 fail (120 < 150)

CURRENT: ✅ OK (BidExecutor lock + updateBidStateIfHigher)
EXPECTED: ✅ OK
```

### Test Case 3.6: Bid When Auction Just Finished (RACE BUG)
```
GIVEN: Auction endTime = now + 2 sec
WHEN: User bid at now + 1.5 sec
      Scheduler finish at now + 1.8 sec (tìm random sleep)
THEN: Bid should reject "Phiên đã kết thúc"

CURRENT: ❌ Bid accept (BUG - race condition)
EXPECTED: ✅ Reject
FIX: After updateBidStateIfHigher, refresh + check status
```

---

## IV. TEST SUITE: AUTO-BIDDING

### Test Case 4.1: Register Auto-Bid with Valid MaxBid
```
GIVEN: currentPrice=100
WHEN: POST /api/auto-bids (maxBid=200, increment=20)
THEN: Response 201 Created

CURRENT: ✅ OK
EXPECTED: ✅ OK
```

### Test Case 4.2: Register Auto-Bid with Invalid MaxBid (BUG)
```
GIVEN: currentPrice=100
WHEN: POST /api/auto-bids (maxBid=100, increment=20)
THEN: Response 400 "maxBid phải > currentPrice"

CURRENT: ❌ Accept (BUG)
EXPECTED: ✅ 400 Error
FIX: Add validation in registerAutoBid line 70+
```

### Test Case 4.3: Auto-Bid Auto-Trigger on Manual Bid
```
GIVEN: 
  - Auction with auto-bid from User2 (maxBid=200)
  - Manual bid from User1 (amount=120)
WHEN: User1 bid (trigger auto-bid)
THEN: 
  - User1 bid accepted (120)
  - User2 auto-bid auto-trigger (140)
  - currentWinner=User2

CURRENT: ✅ OK (BiddingService line 120, triggerAutoBidSafely)
EXPECTED: ✅ OK
```

### Test Case 4.4: Auto-Bid Won't Exceed MaxBid
```
GIVEN: 
  - auto-bid maxBid=200, increment=100
  - currentPrice=150
WHEN: Auto-bid trigger
THEN: 
  - nextBid = 200 (capped at maxBid)
  - NOT 250

CURRENT: ✅ OK (AutoBidStrategy line 67-70)
EXPECTED: ✅ OK
```

### Test Case 4.5: Seller Cannot Register Auto-Bid on Own Auction
```
GIVEN: Seller A create auction A1
WHEN: POST /api/auto-bids (auctionId=A1, bidderId=A, maxBid=500)
THEN: Response 400 "Seller không được auto-bid"

CURRENT: ✅ OK (line 73-77)
EXPECTED: ✅ OK
```

---

## V. TEST SUITE: ANTI-SNIPING

### Test Case 5.1: No Extension When >30 Seconds Left
```
GIVEN: endTime = now + 45 sec
WHEN: User bid
THEN: No extension (>30s)

CURRENT: ✅ OK (AntiSnipingService line 37)
EXPECTED: ✅ OK
```

### Test Case 5.2: Extension When <30 Seconds Left
```
GIVEN: endTime = now + 15 sec
WHEN: User bid
THEN: endTime = now + 15 + 60 = now + 75 sec

CURRENT: ✅ OK (line 41)
EXPECTED: ✅ OK
```

### Test Case 5.3: Max Extension Limit (BUG)
```
GIVEN: endTime = now + 100 sec
WHEN: User bid every 20 sec for 5 times (mỗi lần trigger extend)
      Mỗi extend +60s
THEN: totalExtension = 300s vô hạn? BUG

CURRENT: ❌ Extend vô hạn (BUG)
EXPECTED: ✅ Max extend 3 times = 180s (endTime = now + 100 + 180 = 280s)
FIX: Add extensionCount field + check in AntiSnipingService
```

---

## VI. TEST SUITE: WALLET & PAYMENT

### Test Case 6.1: Deposit Increases Balance
```
GIVEN: Initial balance=0
WHEN: Deposit 1000
THEN: balance=1000, locked=0, available=1000

CURRENT: ✅ OK
EXPECTED: ✅ OK
```

### Test Case 6.2: Bid Locks Amount
```
GIVEN: balance=1000, locked=0
WHEN: Bid 200
THEN: balance=1000, locked=200, available=800

CURRENT: ✅ OK (WalletService.lockAmount line 105-174)
EXPECTED: ✅ OK
```

### Test Case 6.3: Outbid Unlocks Old Winner
```
GIVEN: 
  - User1 win with bid 200, locked=200
  - User2 bid 300
WHEN: User2 bid accepted
THEN: 
  - User1: locked=0 (unlocked)
  - User2: locked=300 (new lock)

CURRENT: ✅ OK (updateWalletAfterSuccessfulBid line 247-253)
EXPECTED: ✅ OK
```

### Test Case 6.4: Payment from Locked Amount
```
GIVEN: 
  - Auction finished
  - Winner locked=300
WHEN: POST /api/auctions/{id}/pay (winnerId, amount=300)
THEN: 
  - balance=700 (1000-300)
  - locked=0
  - status=PAID

CURRENT: ✅ OK (WalletService.payFromLocked line 249-330)
EXPECTED: ✅ OK
```

### Test Case 6.5: Double Payment (BUG)
```
GIVEN: Auction status=FINISHED
WHEN: 
  - Call1: POST /api/auctions/{id}/pay
  - Call2: POST /api/auctions/{id}/pay (cùng lúc)
THEN: 
  - Call1: success, balance -= amount
  - Call2: return ok (idempotent), balance not change

CURRENT: ❌ Có thể trừ tiền 2 lần (BUG)
EXPECTED: ✅ Idempotent
FIX: Check status = PAID before payment, use transaction lock
```

### Test Case 6.6: Payment Atomic with Status (BUG)
```
GIVEN: Trying to pay, walletService throw Exception
WHEN: payAuction() call payFromLocked() fail after updateStatus(PAID)
THEN: Status = PAID nhưng tiền chưa trừ (BUG)

CURRENT: ❌ Not atomic (BUG)
EXPECTED: ✅ Rollback status if wallet fail
FIX: Use database transaction
```

### Test Case 6.7: Insufficient Balance
```
GIVEN: balance=50, bid=100
WHEN: POST /api/bids (amount=100)
THEN: Response 400 "Số dư không đủ"

CURRENT: ✅ OK (validateWalletBalance line 226-234)
EXPECTED: ✅ OK
```

### Test Case 6.8: Wallet Not Initialized (BUG)
```
GIVEN: User register new account
WHEN: Immediately POST /api/bids
THEN: Response 400 "Wallet not found"

CURRENT: ❌ Wallet not auto-created (BUG)
EXPECTED: ✅ Auto-create wallet on register
FIX: Call walletService.initializeWallet() in UserService.register()
```

---

## VII. TEST SUITE: AUCTION LIFECYCLE

### Test Case 7.1: OPEN → RUNNING Transition
```
GIVEN: Auction with startTime=now+5sec, endTime=now+3600sec
WHEN: Wait 5 sec
      GET /api/auctions/{id}
THEN: status=RUNNING (auto-updated by service)

CURRENT: ✅ OK (AuctionService.updateAuctionStatus line 75-76)
EXPECTED: ✅ OK
```

### Test Case 7.2: RUNNING → FINISHED Transition
```
GIVEN: Auction status=RUNNING, endTime=now+5sec
WHEN: Wait 5 sec
      Scheduler trigger notifyAuctionFinished()
THEN: status=FINISHED (auto-closed)

CURRENT: ✅ OK (AuctionManager.scheduleAuctionEnd line 101-111)
EXPECTED: ✅ OK
```

### Test Case 7.3: FINISHED → PAID Transition
```
GIVEN: Auction status=FINISHED
WHEN: POST /api/auctions/{id}/pay (winnerId, amount)
THEN: status=PAID

CURRENT: ✅ OK (AuctionService.payAuction line 217-220)
EXPECTED: ✅ OK
```

### Test Case 7.4: PAID → COMPLETED Transition
```
GIVEN: Auction status=PAID
WHEN: POST /api/auctions/{id}/confirm-received (winnerId)
THEN: status=COMPLETED

CURRENT: ✅ OK (AuctionService.confirmReceived line 256-259)
EXPECTED: ✅ OK
```

### Test Case 7.5: Server Restart - RUNNING Auction Resume
```
GIVEN: 
  - Auction status=RUNNING, endTime=now+100sec
  - Server shutdown + restart
WHEN: Server startup, synchronizeAuctionStatesOnStartup()
THEN: 
  - Auction still RUNNING
  - Timer resume (schedule end after 100s)

CURRENT: ✅ OK (AuctionManager.synchronizeAuctionStatesOnStartup line 181-210)
EXPECTED: ✅ OK
```

---

## VIII. TEST SUITE: CONCURRENCY STRESS TEST

### Test Case 8.1: 100 Concurrent Bids on Same Auction
```
Tool: JMeter or Apache AB
Config:
  - Num Threads: 100
  - Ramp-up: 1s
  - Loop: 1
  - Payload: auctionId, bidderId={1..100}, amount={100..10000}

Expected:
  - All bid process without error
  - Only 1 winner (highest bid)
  - All rejected bids fail with proper error
  - No deadlock
  - Response time: <100ms per bid

CURRENT: Likely OK (BidExecutor lock per auction)
EXPECTED: ✅ Pass
```

### Test Case 8.2: Concurrent Bid + Payment
```
Given: 2 auctions A1, A2
When: 
  - Thread1: bid on A1 (amount=500)
  - Thread2: pay on A2 (amount=300) - cùng user, cùng lúc
Then:
  - A1: bid ok, locked=500
  - A2: pay ok, locked=0
  - balance = 1000 - 500 - 300 = 200 ✅

Current: ✅ OK (wallet lock per user)
Expected: ✅ OK
```

### Test Case 8.3: Concurrent Auto-Bid Trigger
```
Given: 
  - Auction with 3 auto-bid (A, B, C)
  - Manual bid from User1
When: bid trigger auto-bid simultaneously
Then:
  - Only 1 auto-bid execute (highest maxBid)
  - No loop between auto-bids

Current: ✅ OK (AutoBidStrategy process once per trigger)
Expected: ✅ OK
```

---

## IX. TEST SUITE: CLIENT UI (REALTIME)

### Test Case 9.1: Realtime Bid Update
```
Given: 2 browsers open same auction
When: Browser1 place bid
Then: Browser2 chart update in <1sec without refresh

Current: Need to test (WebSocket + Platform.runLater)
Expected: ✅ Update + no crash
```

### Test Case 9.2: Network Disconnect
```
Given: Client connected to realtime server
When: Network down (unplug cable or kill server)
Then: Client show error "Lost connection" + allow retry

Current: ❓ Need to test
Expected: ✅ Handle gracefully
```

### Test Case 9.3: Stale Data After Disconnect
```
Given: Auction at price 500
When: 
  - Client disconnect for 30s
  - Other bid to 800
  - Client reconnect
Then: Client show current price 800 (not stale 500)

Current: ❓ Need to refresh on reconnect
Expected: ✅ Refresh data
```

---

## X. TEST SUITE: REGRESSION TEST

### Checklist - Run Before Release
- [ ] Login/Register works
- [ ] Create auction works
- [ ] Place bid works
- [ ] Bid history shows correctly
- [ ] Chart update realtime
- [ ] Payment works
- [ ] Wallet balance correct
- [ ] Admin cancel auction works
- [ ] No console error
- [ ] No crash on network interrupt
- [ ] Database consistent (run SELECT queries)

---

## EXECUTION PLAN

### Phase 1: Unit Test (30 min)
- Run existing test: AuctionServiceTest, AuctionManagerTest, BiddingServiceTest
- Add missing test cases (auto-bid, anti-sniping, wallet)

### Phase 2: Integration Test (2h)
- Test API endpoints with Postman/curl
- Focus on critical 6 lỗi
- Test concurrency with JMeter

### Phase 3: UAT (1h)
- Manual test business flow
- Test UI responsiveness
- Network fault tolerance

### Phase 4: Performance Test (1h)
- 100 concurrent users
- Stress test database
- Check memory leak

### Total Effort: ~4-5 hours testing

---

**Last Updated**: May 21, 2026
**Status**: Ready for execution after 10 critical fixes

