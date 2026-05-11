package realtime;

import shared.dto.BidDTO;

/**
 * Interface observer để nhận thông báo khi có lượt bid mới.
 * RealtimeServer sẽ dùng interface này để đẩy cập nhật sang client.
 */
public interface AuctionObserver {
    void onBidUpdate(String auctionId, BidDTO bidDTO);
}