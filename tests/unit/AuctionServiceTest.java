import model.auction.Auction;
import org.junit.jupiter.api.Test;
import enums.AuctionStatus;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AuctionServiceTest {

    @Test
    void auctionDefaultStatus_shouldBeOpen_whenStartTimeIsInFuture() {
        Auction auction = new Auction("item-1", "seller-1", 500.0,
                LocalDateTime.now().plusHours(1),
                LocalDateTime.now().plusHours(3));
        assertEquals(AuctionStatus.OPEN, auction.getStatus(), "Auction with future start time should be OPEN.");
    }

    @Test
    void auctionDefaultStatus_shouldBeRunning_whenStartTimeIsNowOrInPast() {
        Auction auction = new Auction("item-1", "seller-1", 500.0,
                LocalDateTime.now().minusMinutes(1), // Start time is in the past
                LocalDateTime.now().plusHours(2));   // End time is in the future
        assertEquals(AuctionStatus.RUNNING, auction.getStatus(), "Auction created within its time window should be RUNNING.");
    }

    @Test
    void auctionCreation_shouldBeRejected_whenEndTimeIsInPast() {
        LocalDateTime pastEndTime = LocalDateTime.now().minusMinutes(1);
        LocalDateTime evenEarlierStartTime = pastEndTime.minusHours(1);

        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            new Auction("item-1", "seller-1", 500.0,
                    evenEarlierStartTime,
                    pastEndTime);
        });

        assertTrue(exception.getMessage().contains("KhÃ´ng thá»ƒ táº¡o phiÃªn Ä‘áº¥u giÃ¡ Ä‘Ã£ káº¿t thÃºc"),
                "Expected exception for creating an auction that has already ended.");
    }


    @Test
    void auctionTransition_openToRunning() {
        Auction auction = new Auction("item-1", "seller-1", 500.0,
                LocalDateTime.now(),
                LocalDateTime.now().plusHours(2));
        auction.setStatus(AuctionStatus.RUNNING);
        assertEquals(AuctionStatus.RUNNING, auction.getStatus());
    }

    @Test
    void auctionTransition_runningToFinished() {
        Auction auction = new Auction("item-1", "seller-1", 500.0,
                LocalDateTime.now().minusHours(1),
                LocalDateTime.now().plusMinutes(1));
        auction.setStatus(AuctionStatus.RUNNING);
        auction.updateBid(750.0, "bidder-1");
        auction.setStatus(AuctionStatus.FINISHED);
        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
        assertEquals("bidder-1", auction.getCurrentWinnerId());
        assertEquals(750.0, auction.getCurrentPrice());
    }
}
