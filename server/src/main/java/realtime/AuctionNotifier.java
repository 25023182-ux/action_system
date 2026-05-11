package realtime;

import shared.dto.BidDTO;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subject / Event-publisher â€“ gá»­i sá»± kiá»‡n bid má»›i tá»›i cÃ¡c observer Ä‘Ã£ Ä‘Äƒng kÃ½.
 * Thread-safe nhá» CopyOnWriteArrayList.
 */
public class AuctionNotifier {

    private static AuctionNotifier instance;

    private final List<AuctionObserver> observers = new CopyOnWriteArrayList<>();

    private AuctionNotifier() {}

    public static synchronized AuctionNotifier getInstance() {
        if (instance == null) {
            instance = new AuctionNotifier();
        }
        return instance;
    }

    public void register(AuctionObserver observer) {
        observers.add(observer);
    }

    public void unregister(AuctionObserver observer) {
        observers.remove(observer);
    }

    /**
     * ThÃ´ng bÃ¡o tá»›i táº¥t cáº£ observer (thread-safe).
     */
    public void notifyObservers(String auctionId, BidDTO bidDTO) {
        for (AuctionObserver obs : observers) {
            obs.onBidUpdate(auctionId, bidDTO);
        }
    }
}

