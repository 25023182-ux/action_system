package strategy;

import model.auction.Auction;
import model.bid.BidTransaction;

/**
 * Interface strategy cho các kiểu đặt giá.
 */
public interface BidStrategy {

    /**
     * Thực hiện đặt giá.
     *
     * @param auction phiên đấu giá đang diễn ra
     * @param bidderId id của người đấu giá
     * @param amount số tiền muốn đặt
     * @return BidTransaction nếu hợp lệ
     * @throws exception.InvalidBidException nếu giá không hợp lệ
     * @throws exception.AuctionClosedException nếu phiên đã đóng
     */
    BidTransaction execute(Auction auction, String bidderId, double amount);
}