package strategy;

import model.auction.Auction;
import model.bid.BidTransaction;

/**
 * Interface Strategy cho cÃ¡c kiá»ƒu Ä‘áº·t giÃ¡.
 */
public interface BidStrategy {
    /**
     * Thá»±c thi Ä‘áº·t giÃ¡.
     *
     * @param auction  phiÃªn Ä‘áº¥u giÃ¡ Ä‘ang diá»…n ra
     * @param bidderId id cá»§a ngÆ°á»i Ä‘áº¥u giÃ¡
     * @param amount   sá»‘ tiá»n muá»‘n Ä‘áº·t
     * @return BidTransaction náº¿u há»£p lá»‡
     * @throws exception.InvalidBidException      náº¿u giÃ¡ khÃ´ng há»£p lá»‡
     * @throws exception.AuctionClosedException   náº¿u phiÃªn Ä‘Ã£ Ä‘Ã³ng
     */
    BidTransaction execute(Auction auction, String bidderId, double amount);
}
