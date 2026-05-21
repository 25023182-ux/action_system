package concurrency;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Quản lý lock theo auctionId để tránh lỗi khi nhiều người bid cùng lúc.
 * Singleton.
 */
public class AuctionLockRegistry {

    private static AuctionLockRegistry instance;

    private final ConcurrentHashMap<String, ReentrantLock> lockMap = new ConcurrentHashMap<>();

    private AuctionLockRegistry() {}

    public static synchronized AuctionLockRegistry getInstance() {
        if (instance == null) {
            instance = new AuctionLockRegistry();
        }
        return instance;
    }

    /** Lấy lock theo auctionId, chưa có thì tạo mới. */
    public ReentrantLock getLock(String auctionId) {
        return lockMap.computeIfAbsent(auctionId, k -> new ReentrantLock(true));
    }

    /** Xóa lock khi phiên kết thúc để tránh tốn bộ nhớ. */
    public void removeLock(String auctionId) {
        lockMap.remove(auctionId);
    }
}