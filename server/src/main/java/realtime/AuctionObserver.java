package realtime;

import shared.dto.BidDTO;

/**
 * Observer nhận các sự kiện realtime của phiên đấu giá.
 *
 * Hiện tại có 2 nhóm sự kiện:
 * - Bid update: dùng cho màn chi tiết/biểu đồ giá.
 * - Auction list changed: dùng cho trang chủ/admin/seller reload danh sách khi có tạo/sửa/xóa/hủy phiên.
 */
public interface AuctionObserver {

    /**
     * Gửi khi có bid mới trong một phiên đấu giá.
     */
    void onBidUpdate(String auctionId, BidDTO bidDTO);

    /**
     * Gửi khi danh sách phiên đấu giá thay đổi.
     *
     * Dùng default method để không làm hỏng các class cũ đang implement AuctionObserver.
     */
    default void onAuctionListChanged(String action, String auctionId) {
        // Không làm gì mặc định.
    }
}