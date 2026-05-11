import exception.AuctionClosedException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.BidTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import strategy.NormalBidStrategy;
import enums.AuctionStatus;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BiddingServiceTest {

    private Auction auction;
    private NormalBidStrategy strategy;

    @BeforeEach
    void setUp() {
        // Use the all-args constructor for test setup clarity
        auction = new Auction("auction-1", "item-1", "seller-1", 100.0, null,
                LocalDateTime.now().minusMinutes(5),
                LocalDateTime.now().plusHours(1),
                AuctionStatus.RUNNING);
        strategy = new NormalBidStrategy();
    }

    @Test
    void bidHigherThanCurrent_shouldSucceed() {
        BidTransaction tx = strategy.execute(auction, "bidder-1", 150.0);
        assertEquals(150.0, tx.getAmount());
        assertEquals("bidder-1", auction.getCurrentWinnerId());
    }

    @Test
    void bidEqualToCurrent_shouldThrowInvalidBid() {
        assertThrows(InvalidBidException.class,
                () -> strategy.execute(auction, "bidder-1", 100.0));
    }

    @Test
    void bidLowerThanCurrent_shouldThrowInvalidBid() {
        assertThrows(InvalidBidException.class,
                () -> strategy.execute(auction, "bidder-1", 50.0));
    }

    @Test
    void bidOnFinishedAuction_shouldThrowAuctionClosed() {
        auction.setStatus(AuctionStatus.FINISHED);
        assertThrows(AuctionClosedException.class,
                () -> strategy.execute(auction, "bidder-1", 200.0));
    }

    @Test
    void bidOnExpiredAuction_shouldThrowAuctionClosed() {
        // FIX: Use the all-args constructor to simulate loading an expired auction from the DB.
        // The normal constructor would throw IllegalArgumentException, which is correct but not what this test targets.
        Auction expired = new Auction(
                "auction-expired",
                "item-2",
                "seller-1",
                100.0,
                null,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusHours(1),
                AuctionStatus.RUNNING
        ); // Status is stale 'RUNNING'

        // The strategy's internal time check should reject the bid.
        assertThrows(AuctionClosedException.class,
                () -> strategy.execute(expired, "bidder-1", 200.0));
    }

    @Test
    void creatingExpiredAuction_shouldThrowException() {
        // This test validates the new lifecycle rule on the Auction constructor itself.
        assertThrows(IllegalArgumentException.class, () -> {
            new Auction("item-3", "seller-3", 100.0,
                    LocalDateTime.now().minusHours(2),
                    LocalDateTime.now().minusHours(1));
        });
    }
}

