package concurrency;

import model.auction.Auction;
import model.bid.BidTransaction;
import strategy.BidStrategy;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Điều phối request đặt giá đồng thời.
 * Mỗi phiên đấu giá sẽ có một lock riêng theo auctionId để tránh nhiều request
 * cùng sửa cùng một phiên trong cùng thời điểm.
 */
public class BidExecutor {

    private final AuctionLockRegistry lockRegistry;

    public BidExecutor() {
        this.lockRegistry = AuctionLockRegistry.getInstance();
    }

    /**
     * Thực thi một lượt bid trong vùng lock của phiên đấu giá.
     *
     * Lưu ý: hàm này chỉ khóa phần strategy đang chạy trên object Auction được truyền vào.
     * Để chống race condition tuyệt đối, service gọi hàm này cần đảm bảo Auction truyền vào
     * là dữ liệu mới nhất trong DB tại thời điểm đã giữ lock.
     */
    public BidTransaction execute(BidStrategy strategy,
                                  Auction auction,
                                  String bidderId,
                                  double amount) {
        validateInput(strategy, auction);

        ReentrantLock lock = lockRegistry.getLock(auction.getId());
        lock.lock();

        try {
            return strategy.execute(auction, bidderId, amount);
        } finally {
            lock.unlock();
        }
    }

    private void validateInput(BidStrategy strategy, Auction auction) {
        if (strategy == null) {
            throw new IllegalArgumentException("BidStrategy không được null.");
        }

        if (auction == null || auction.getId() == null || auction.getId().isBlank()) {
            throw new IllegalArgumentException("Auction hoặc auctionId không hợp lệ.");
        }
    }
}