package strategy;

import exception.AuctionClosedException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.AutoBid;
import model.bid.BidTransaction;
import enums.AuctionStatus;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Chiến lược đặt giá tự động.
 */
public class AutoBidStrategy implements BidStrategy {

    private final List<AutoBid> autoBids;

    public AutoBidStrategy(List<AutoBid> autoBids) {
        this.autoBids = autoBids;
    }

    @Override
    public BidTransaction execute(Auction auction, String triggerBidderId, double triggerAmount) {
        if (auction.getStatus() != AuctionStatus.RUNNING) {
            throw new AuctionClosedException("Phiên đấu giá không ở trạng thái RUNNING.");
        }

        if (LocalDateTime.now().isAfter(auction.getEndTime())) {
            throw new AuctionClosedException("Phiên đấu giá đã hết thời gian.");
        }

        if (autoBids == null || autoBids.isEmpty()) {
            throw new InvalidBidException("Không có auto-bid nào.");
        }

        PriorityQueue<AutoBid> queue = new PriorityQueue<>(
                Comparator.comparingDouble(AutoBid::getMaxBid).reversed()
                        .thenComparing(AutoBid::getId)
        );

        for (AutoBid autoBid : autoBids) {
            if (autoBid == null) {
                continue;
            }

            if (autoBid.getBidderId().equals(auction.getCurrentWinnerId())) {
                continue;
            }

            if (autoBid.getMaxBid() <= auction.getCurrentPrice()) {
                continue;
            }

            queue.offer(autoBid);
        }

        if (queue.isEmpty()) {
            throw new InvalidBidException("Không có auto-bid hợp lệ.");
        }

        AutoBid selected = queue.poll();

        double nextBid = auction.getCurrentPrice() + selected.getIncrement();
        if (nextBid > selected.getMaxBid()) {
            nextBid = selected.getMaxBid();
        }

        if (nextBid <= auction.getCurrentPrice()) {
            throw new InvalidBidException("Auto-bid không cao hơn giá hiện tại.");
        }

        auction.updateBid(nextBid, selected.getBidderId());

        return new BidTransaction(
                auction.getId(),
                selected.getBidderId(),
                nextBid
        );
    }
}