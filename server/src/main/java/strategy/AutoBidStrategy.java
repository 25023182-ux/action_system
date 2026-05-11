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
 * Chiáº¿n lÆ°á»£c Ä‘áº·t giÃ¡ tá»± Ä‘á»™ng.
 */
public class AutoBidStrategy implements BidStrategy {

    private final List<AutoBid> autoBids;

    public AutoBidStrategy(List<AutoBid> autoBids) {
        this.autoBids = autoBids;
    }

    @Override
    public BidTransaction execute(Auction auction, String triggerBidderId, double triggerAmount) {
        if (auction.getStatus() != AuctionStatus.RUNNING) {
            throw new AuctionClosedException("PhiÃªn Ä‘áº¥u giÃ¡ khÃ´ng á»Ÿ tráº¡ng thÃ¡i RUNNING.");
        }

        if (LocalDateTime.now().isAfter(auction.getEndTime())) {
            throw new AuctionClosedException("PhiÃªn Ä‘áº¥u giÃ¡ Ä‘Ã£ háº¿t thá»i gian.");
        }

        if (autoBids == null || autoBids.isEmpty()) {
            throw new InvalidBidException("KhÃ´ng cÃ³ auto-bid nÃ o.");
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
            throw new InvalidBidException("KhÃ´ng cÃ³ auto-bid há»£p lá»‡.");
        }

        AutoBid selected = queue.poll();

        double nextBid = auction.getCurrentPrice() + selected.getIncrement();
        if (nextBid > selected.getMaxBid()) {
            nextBid = selected.getMaxBid();
        }

        if (nextBid <= auction.getCurrentPrice()) {
            throw new InvalidBidException("Auto-bid khÃ´ng cao hÆ¡n giÃ¡ hiá»‡n táº¡i.");
        }

        auction.updateBid(nextBid, selected.getBidderId());

        return new BidTransaction(
                auction.getId(),
                selected.getBidderId(),
                nextBid
        );
    }
}
