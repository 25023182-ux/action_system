package model.bid;

import model.base.Entity;

import java.time.LocalDateTime;

/**
 * Ghi láº¡i má»—i láº§n Ä‘áº·t giÃ¡ há»£p lá»‡.
 */
public class BidTransaction extends Entity {

    private final String auctionId;
    private final String bidderId;
    private final double amount;
    private final LocalDateTime bidTime;

    public BidTransaction(String auctionId, String bidderId, double amount) {
        super();
        this.auctionId = auctionId;
        this.bidderId  = bidderId;
        this.amount    = amount;
        this.bidTime   = LocalDateTime.now();
    }

    public BidTransaction(String id, String auctionId, String bidderId,
                          double amount, LocalDateTime bidTime) {
        super(id);
        this.auctionId = auctionId;
        this.bidderId  = bidderId;
        this.amount    = amount;
        this.bidTime   = bidTime;
    }

    public String        getAuctionId() { return auctionId; }
    public String        getBidderId()  { return bidderId; }
    public double        getAmount()    { return amount; }
    public LocalDateTime getBidTime()   { return bidTime; }

    @Override
    public String printInfo() {
        return String.format("BidTransaction[%s] auction=%s bidder=%s amount=%.2f time=%s",
                getId(), auctionId, bidderId, amount, bidTime);
    }
}

