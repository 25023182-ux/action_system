package strategy;

import enums.AuctionStatus;
import exception.AuctionClosedException;
import exception.InvalidBidException;
import model.auction.Auction;
import model.bid.BidTransaction;

import java.time.LocalDateTime;

/**
 * Chiến lược đặt giá thông thường.
 * Class này chỉ kiểm tra trạng thái phiên, thời gian và số tiền đặt giá
 * trên đối tượng Auction hiện tại.
 */
public class NormalBidStrategy implements BidStrategy {

    @Override
    public BidTransaction execute(Auction auction, String bidderId, double amount) {
        validateAuction(auction);
        validateBidder(bidderId);
        validateAuctionTime(auction);
        validateBidAmount(auction, amount);

        auction.updateBid(amount, bidderId);
        return new BidTransaction(auction.getId(), bidderId, amount);
    }

    private void validateAuction(Auction auction) {
        if (auction == null) {
            throw new AuctionClosedException("Không tìm thấy phiên đấu giá.");
        }

        if (auction.getStatus() != AuctionStatus.RUNNING) {
            throw new AuctionClosedException(
                    "Phiên đấu giá không ở trạng thái RUNNING: " + auction.getId()
            );
        }
    }

    private void validateBidder(String bidderId) {
        if (bidderId == null || bidderId.isBlank()) {
            throw new InvalidBidException("Không xác định được người đặt giá.");
        }
    }

    private void validateAuctionTime(Auction auction) {
        if (auction.getEndTime() == null) {
            throw new AuctionClosedException("Phiên đấu giá chưa có thời gian kết thúc.");
        }

        if (LocalDateTime.now().isAfter(auction.getEndTime())) {
            throw new AuctionClosedException(
                    "Phiên đấu giá đã hết thời gian: " + auction.getId()
            );
        }
    }

    private void validateBidAmount(Auction auction, double amount) {
        if (amount <= 0) {
            throw new InvalidBidException("Số tiền đặt giá phải lớn hơn 0.");
        }

        if (amount <= auction.getCurrentPrice()) {
            throw new InvalidBidException(
                    String.format(
                            "Giá đặt %.2f phải cao hơn giá hiện tại %.2f.",
                            amount,
                            auction.getCurrentPrice()
                    )
            );
        }
    }
}