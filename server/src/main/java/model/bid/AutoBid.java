package model.bid;

import model.base.Entity;

public class AutoBid extends Entity {

    private final String auctionId;
    private final String bidderId;
    private final double maxBid;
    private final double increment;

    public AutoBid(String auctionId, String bidderId, double maxBid, double increment) {
        super();
        this.auctionId = auctionId;
        this.bidderId  = bidderId;
        this.maxBid    = maxBid;
        this.increment = increment;
    }

    public AutoBid(String id, String auctionId, String bidderId,
                   double maxBid, double increment) {
        super(id);
        this.auctionId = auctionId;
        this.bidderId  = bidderId;
        this.maxBid    = maxBid;
        this.increment = increment;
    }

    public String getAuctionId() { return auctionId; }
    public String getBidderId()  { return bidderId; }
    public double getMaxBid()    { return maxBid; }
    public double getIncrement() { return increment; }

    @Override
    public String printInfo() {
        return String.format("AutoBid[%s] auction=%s bidder=%s maxBid=%.2f increment=%.2f",
                getId(), auctionId, bidderId, maxBid, increment);
    }
}
