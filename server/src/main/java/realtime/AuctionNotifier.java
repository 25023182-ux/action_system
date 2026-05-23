package realtime;

import shared.dto.BidDTO;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subject/Event-publisher của hệ thống realtime.
 *
 * Dùng CopyOnWriteArrayList để đảm bảo thread-safe khi nhiều request cùng notify.
 */
public class AuctionNotifier {

    private static AuctionNotifier instance;

    private final List<AuctionObserver> observers = new CopyOnWriteArrayList<>();

    private AuctionNotifier() {
    }

    public static synchronized AuctionNotifier getInstance() {
        if (instance == null) {
            instance = new AuctionNotifier();
        }
        return instance;
    }

    public void register(AuctionObserver observer) {
        if (observer == null || observers.contains(observer)) {
            return;
        }

        observers.add(observer);
    }

    public void unregister(AuctionObserver observer) {
        observers.remove(observer);
    }

    /**
     * Thông báo bid mới tới toàn bộ observer.
     */
    public void notifyObservers(String auctionId, BidDTO bidDTO) {
        for (AuctionObserver obs : observers) {
            obs.onBidUpdate(auctionId, bidDTO);
        }
    }

    /**
     * Thông báo danh sách phiên đấu giá đã thay đổi.
     *
     * Ví dụ:
     * - CREATED: seller tạo phiên mới
     * - UPDATED: seller sửa phiên
     * - CANCELED: admin hủy phiên
     * - DELETED: seller xóa phiên
     */
    public void notifyAuctionListChanged(String action, String auctionId) {
        for (AuctionObserver obs : observers) {
            obs.onAuctionListChanged(action, auctionId);
        }
    }
}