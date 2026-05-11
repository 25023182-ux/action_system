package model.item;

import enums.ItemType;

/**
 * Sáº£n pháº©m Ä‘iá»‡n tá»­.
 */
public class Electronics extends Item {

    private String brand;
    private String modelNumber;
    private int warrantyMonths;

    public Electronics(String name, String description, double startingPrice,
                       String sellerId, String brand, String modelNumber, int warrantyMonths) {
        super(name, description, startingPrice, sellerId, ItemType.ELECTRONICS);
        this.brand          = brand;
        this.modelNumber    = modelNumber;
        this.warrantyMonths = warrantyMonths;
    }

    public Electronics(String id, String name, String description, double startingPrice,
                       String sellerId, String brand, String modelNumber, int warrantyMonths) {
        super(id, name, description, startingPrice, sellerId, ItemType.ELECTRONICS);
        this.brand          = brand;
        this.modelNumber    = modelNumber;
        this.warrantyMonths = warrantyMonths;
    }

    public String getBrand()           { return brand; }
    public String getModelNumber()     { return modelNumber; }
    public int    getWarrantyMonths()  { return warrantyMonths; }

    public void setBrand(String brand)               { this.brand = brand; touch(); }
    public void setModelNumber(String modelNumber)   { this.modelNumber = modelNumber; touch(); }
    public void setWarrantyMonths(int months)        { this.warrantyMonths = months; touch(); }

    @Override
    public String printInfo() {
        return super.printInfo() + String.format(" brand=%s model=%s warranty=%dm",
                brand, modelNumber, warrantyMonths);
    }
}

