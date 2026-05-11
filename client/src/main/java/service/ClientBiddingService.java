package service;

import com.fasterxml.jackson.databind.ObjectMapper;
import model.BidModel;
import util.ClientJsonUtil;

import java.util.List;
import java.util.Map;

public class ClientBiddingService {

    private final ApiClient api = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    public void placeBid(String auctionId, String bidderId, double amount) throws Exception {
        String body = mapper.writeValueAsString(
                Map.of("auctionId", auctionId, "bidderId", bidderId, "amount", amount));
        api.post("/bids", body);
    }

    public List<BidModel> getBidHistory(String auctionId) throws Exception {
        String resp = api.get("/bids?auctionId=" + auctionId);
        return ClientJsonUtil.fromJsonList(resp, BidModel.class);
    }

    public void setAutoBid(String auctionId, String bidderId,
                           double maxBid, double increment) throws Exception {
        String body = mapper.writeValueAsString(Map.of(
                "auctionId", auctionId, "bidderId", bidderId,
                "maxBid", maxBid, "increment", increment));
        api.post("/auto-bids", body);
    }
}
