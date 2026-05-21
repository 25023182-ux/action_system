package service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.BidModel;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ClientBiddingService {

    private final ApiClient api = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    public void placeBid(String auctionId, String bidderId, double amount) throws Exception {
        String body = mapper.writeValueAsString(
                Map.of("auctionId", auctionId, "bidderId", bidderId, "amount", amount)
        );

        api.post("/bids", body);
    }

    public List<BidModel> getBidHistory(String auctionId) throws Exception {
        String resp = api.get("/bids?auctionId=" + auctionId);
        JsonNode root = mapper.readTree(resp);

        List<BidModel> bids = new ArrayList<>();

        JsonNode rows = root;

        if (root.has("data") && root.get("data").isArray()) {
            rows = root.get("data");
        }

        if (!rows.isArray()) {
            return bids;
        }

        for (JsonNode node : rows) {
            String id = text(node, "id");
            String auction = text(node, "auctionId", "auction_id");
            String bidder = text(node,
                    "bidderUsername",
                    "bidderName",
                    "bidderId",
                    "bidder_id"
            );

            double amount = number(node, "amount", "bidAmount", "price");
            String timestamp = text(node,
                    "timestamp",
                    "bidTime",
                    "createdAt",
                    "created_at"
            );

            long epoch = parseEpoch(timestamp);

            bids.add(new BidModel(
                    id,
                    auction,
                    bidder,
                    amount,
                    timestamp,
                    epoch
            ));
        }

        return bids;
    }

    public void setAutoBid(String auctionId, String bidderId,
                           double maxBid, double increment) throws Exception {
        String body = mapper.writeValueAsString(Map.of(
                "auctionId", auctionId,
                "bidderId", bidderId,
                "maxBid", maxBid,
                "increment", increment
        ));

        api.post("/auto-bids", body);
    }

    private String text(JsonNode node, String... names) {
        for (String name : names) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asText();
            }
        }

        return "";
    }

    private double number(JsonNode node, String... names) {
        for (String name : names) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asDouble();
            }
        }

        return 0;
    }

    private long parseEpoch(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) {
            return 0;
        }

        try {
            return LocalDateTime.parse(timestamp)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();
        } catch (Exception e) {
            return 0;
        }
    }
}