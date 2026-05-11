package shared.dto;

import enums.ItemType;

public class ItemDTO {

    private String id;
    private String name;
    private String description;
    private double startingPrice;
    private String sellerId;
    private ItemType itemType;
    private String imageUrl;

    public ItemDTO() {
    }

    public ItemDTO(String id,
                   String name,
                   String description,
                   double startingPrice,
                   String sellerId,
                   ItemType itemType) {
        this(id, name, description, startingPrice, sellerId, itemType, null);
    }

    public ItemDTO(String id,
                   String name,
                   String description,
                   double startingPrice,
                   String sellerId,
                   ItemType itemType,
                   String imageUrl) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.sellerId = sellerId;
        this.itemType = itemType;
        this.imageUrl = imageUrl;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getStartingPrice() {
        return startingPrice;
    }

    public String getSellerId() {
        return sellerId;
    }

    public ItemType getItemType() {
        return itemType;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setStartingPrice(double startingPrice) {
        this.startingPrice = startingPrice;
    }

    public void setSellerId(String sellerId) {
        this.sellerId = sellerId;
    }

    public void setItemType(ItemType itemType) {
        this.itemType = itemType;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}