package service;

import com.fasterxml.jackson.databind.ObjectMapper;
import model.AuctionModel;
import util.ClientJsonUtil;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ClientAuctionService {

    private final ApiClient api = ApiClient.getInstance();
    private final ObjectMapper mapper = new ObjectMapper();

    public List<AuctionModel> getAllAuctions() throws Exception {
        String resp = api.get("/auctions");
        return ClientJsonUtil.fromJsonList(resp, AuctionModel.class);
    }

    public List<AuctionModel> getAuctionsBySeller(String sellerId) throws Exception {
        String resp = api.get("/auctions?sellerId=" + sellerId);
        return ClientJsonUtil.fromJsonList(resp, AuctionModel.class);
    }

    public AuctionModel getAuctionById(String id) throws Exception {
        String resp = api.get("/auctions/" + id);
        return ClientJsonUtil.fromJson(resp, AuctionModel.class);
    }

    public void createAuction(String itemName,
                              String description,
                              double startPrice,
                              String itemType,
                              LocalDateTime start,
                              LocalDateTime end,
                              String sellerId) throws Exception {
        createAuction(
                itemName,
                description,
                startPrice,
                itemType,
                start,
                end,
                sellerId,
                ""
        );
    }

    public void createAuction(String itemName,
                              String description,
                              double startPrice,
                              String itemType,
                              LocalDateTime start,
                              LocalDateTime end,
                              String sellerId,
                              String imageUrl) throws Exception {
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("itemName", itemName);
        bodyMap.put("description", description);
        bodyMap.put("startPrice", startPrice);
        bodyMap.put("startingPrice", startPrice);
        bodyMap.put("itemType", itemType);
        bodyMap.put("startTime", start.toString());
        bodyMap.put("endTime", end.toString());
        bodyMap.put("sellerId", sellerId);

        if (imageUrl != null && !imageUrl.isBlank()) {
            bodyMap.put("imageUrl", imageUrl);
            bodyMap.put("image_url", imageUrl);
        }

        String body = mapper.writeValueAsString(bodyMap);
        api.post("/auctions", body);
    }

    public void updateAuction(String id,
                              String sellerId,
                              String itemName,
                              String description,
                              double startPrice,
                              LocalDateTime start,
                              LocalDateTime end,
                              String imageUrl,
                              String itemType) throws Exception {
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("itemName", itemName);
        bodyMap.put("description", description);
        bodyMap.put("sellerId", sellerId);
        bodyMap.put("startPrice", startPrice);
        bodyMap.put("itemType", itemType);
        bodyMap.put("startingPrice", startPrice);
        bodyMap.put("startTime", start.toString());
        bodyMap.put("endTime", end.toString());

        if (imageUrl != null && !imageUrl.isBlank()) {
            bodyMap.put("imageUrl", imageUrl);
            bodyMap.put("image_url", imageUrl);
        }

        api.put("/auctions/" + id, mapper.writeValueAsString(bodyMap));
    }

    public void deleteAuction(String id, String sellerId) throws Exception {
        api.delete("/auctions/" + id + "?sellerId=" + sellerId);
    }
    public void cancelAuction(String id, String adminId) throws Exception {
        api.post("/auctions/" + id + "/cancel?adminId=" + adminId, "{}");
    }
    public AuctionModel payAuction(String auctionId, String payerId) throws Exception {
        String response = api.payAuction(auctionId, payerId);

        var root = mapper.readTree(response);
        if (root.has("auction")) {
            return ClientJsonUtil.fromJson(root.get("auction").toString(), AuctionModel.class);
        }

        return ClientJsonUtil.fromJson(response, AuctionModel.class);
    }
    public AuctionModel confirmReceived(
            String auctionId,
            String buyerId
    ) throws Exception {

        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("buyerId", buyerId);

        String response = api.post(
                "/auctions/" + auctionId + "/confirm-received",
                mapper.writeValueAsString(bodyMap)
        );

        var root = mapper.readTree(response);

        if (root.has("auction")) {
            return ClientJsonUtil.fromJson(
                    root.get("auction").toString(),
                    AuctionModel.class
            );
        }

        return ClientJsonUtil.fromJson(
                response,
                AuctionModel.class
        );
    }
}