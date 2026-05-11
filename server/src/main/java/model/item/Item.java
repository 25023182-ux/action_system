package model.item;

import enums.ItemType;
import model.base.Entity;

/**
 * Class cha của các loại sản phẩm đấu giá.
 * Lưu thông tin chung của sản phẩm, gồm tên, mô tả, giá khởi điểm và ảnh.
 */
public abstract class Item extends Entity {

    private String name;
    private String description;
    private double startingPrice;
    private String sellerId;
    private String imageUrl;
    private final ItemType itemType;

    protected Item(String name, String description, double startingPrice,
                   String sellerId, ItemType itemType) {
        super();
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.sellerId = sellerId;
        this.itemType = itemType;
    }

    protected Item(String id, String name, String description, double startingPrice,
                   String sellerId, ItemType itemType) {
        super(id);
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.sellerId = sellerId;
        this.itemType = itemType;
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

    public void setName(String name) {
        this.name = name;
        touch();
    }

    public void setDescription(String description) {
        this.description = description;
        touch();
    }

    public void setStartingPrice(double startingPrice) {
        this.startingPrice = startingPrice;
        touch();
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
        touch();
    }

    @Override
    public String printInfo() {
        return String.format(
                "[%s] id=%s name=%s startingPrice=%.2f sellerId=%s imageUrl=%s",
                itemType,
                getId(),
                name,
                startingPrice,
                sellerId,
                imageUrl
        );
    }
}