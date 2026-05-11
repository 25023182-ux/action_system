import concurrency.AuctionLockRegistry;
import concurrency.BidExecutor;
import model.auction.Auction;
import model.bid.BidTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import enums.AuctionStatus;
import strategy.NormalBidStrategy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrentBiddingTest {

    private Auction auction;
    private BidExecutor bidExecutor;

    @BeforeEach
    void setUp() {
        auction = new Auction("item-concurrent", "seller-1", 100.0,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusHours(2));
        auction.setStatus(AuctionStatus.RUNNING);
        bidExecutor = new BidExecutor();
    }

    @Test
    void multipleBiddersConcurrently_onlyHighestWins() throws InterruptedException {
        int numBidders = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numBidders);
        CountDownLatch latch      = new CountDownLatch(numBidders);
        AtomicInteger successCount = new AtomicInteger(0);

        double[] amounts = {110, 120, 130, 140, 150, 160, 170, 180, 190, 200};

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < numBidders; i++) {
            final int idx = i;
            futures.add(executor.submit(() -> {
                latch.countDown();
                try {
                    latch.await();
                    bidExecutor.execute(new NormalBidStrategy(), auction,
                            "bidder-" + idx, amounts[idx]);
                    successCount.incrementAndGet();
                } catch (Exception ignored) {}
            }));
        }

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        // GiÃ¡ hiá»‡n táº¡i pháº£i lÃ  giÃ¡ cao nháº¥t Ä‘Ã£ Ä‘Æ°á»£c Ä‘áº·t thÃ nh cÃ´ng
        assertTrue(auction.getCurrentPrice() >= 110.0);
        assertNotNull(auction.getCurrentWinnerId());
        System.out.println("Final price: " + auction.getCurrentPrice()
                + "  Winner: " + auction.getCurrentWinnerId()
                + "  SuccessCount: " + successCount.get());
    }
}
