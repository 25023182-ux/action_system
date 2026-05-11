import manager.AuctionManager;
import model.auction.Auction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import enums.AuctionStatus;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test for Auction and AuctionManager logic, without external dependencies.
 */
class AuctionManagerTest {

    private Auction auction;

    @BeforeEach
    void setUp() {
        // A standard, valid auction for testing state changes
        auction = new Auction(
                "item-test", "seller-1", 100.0,
                LocalDateTime.now().plusHours(1), // Starts in the future, so it's OPEN
                LocalDateTime.now().plusHours(2)
        );
    }

    @Test
    void singletonInstance_shouldBeSame() {
        AuctionManager m1 = AuctionManager.getInstance();
        AuctionManager m2 = AuctionManager.getInstance();
        assertSame(m1, m2, "AuctionManager.getInstance() should always return the same instance.");
    }

    // â”€â”€â”€ Auction Lifecycle Tests (Constructor Logic) â”€â”€â”€

    @Test
    void newAuction_shouldBeOpen_whenStartTimeIsInFuture() {
        assertEquals(AuctionStatus.OPEN, auction.getStatus(), "Auction with a future start time should be OPEN.");
    }

    @Test
    void newAuction_shouldBeRunning_whenStartTimeHasPassed() {
        Auction runningAuction = new Auction(
                "item-running", "seller-2", 200.0,
                LocalDateTime.now().minusMinutes(1), // Started in the past
                LocalDateTime.now().plusHours(1)     // Ends in the future
        );
        assertEquals(AuctionStatus.RUNNING, runningAuction.getStatus(), "Auction created within its active window should be RUNNING.");
    }

    @Test
    void newAuction_shouldFail_whenEndTimeHasPassed() {
        assertThrows(IllegalArgumentException.class, () -> {
            new Auction(
                    "item-expired", "seller-3", 100.0,
                    LocalDateTime.now().minusHours(2),
                    LocalDateTime.now().minusHours(1) // Ended in the past
            );
        }, "Auction constructor should throw IllegalArgumentException for auctions that have already ended.");
    }

    // â”€â”€â”€ State Transition and Logic Tests â”€â”€â”€

    @Test
    void setStatus_shouldChangeAuctionState() {
        auction.setStatus(AuctionStatus.RUNNING);
        assertEquals(AuctionStatus.RUNNING, auction.getStatus());
        auction.setStatus(AuctionStatus.FINISHED);
        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
    }

    @Test
    void updateBid_shouldChangeWinnerAndPrice() {
        auction.setStatus(AuctionStatus.RUNNING); // Bids are only valid on running auctions
        auction.updateBid(150.0, "bidder-A");
        assertEquals(150.0, auction.getCurrentPrice());
        assertEquals("bidder-A", auction.getCurrentWinnerId());

        auction.updateBid(200.0, "bidder-B");
        assertEquals(200.0, auction.getCurrentPrice());
        assertEquals("bidder-B", auction.getCurrentWinnerId());
    }

    @Test
    void extendEndTime_shouldIncreaseTheEndTime() {
        LocalDateTime originalEnd = auction.getEndTime();
        long extensionSeconds = 60;
        auction.extendEndTime(extensionSeconds);
        LocalDateTime newEnd = auction.getEndTime();
        assertTrue(newEnd.isAfter(originalEnd), "New end time should be after the original.");
        assertEquals(originalEnd.plusSeconds(extensionSeconds), newEnd, "End time should be extended by the specified duration.");
    }
}
