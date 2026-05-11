package concurrency;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Quáº£n lÃ½ lock theo auctionId â€“ trÃ¡nh race condition khi nhiá»u bid Ä‘áº¿n cÃ¹ng lÃºc.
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

    /** Tráº£ vá» lock tÆ°Æ¡ng á»©ng vá»›i auctionId (táº¡o má»›i náº¿u chÆ°a cÃ³). */
    public ReentrantLock getLock(String auctionId) {
        return lockMap.computeIfAbsent(auctionId, k -> new ReentrantLock(true));
    }

    /** Giáº£i phÃ³ng lock khi phiÃªn káº¿t thÃºc Ä‘á»ƒ trÃ¡nh memory leak. */
    public void removeLock(String auctionId) {
        lockMap.remove(auctionId);
    }
}
