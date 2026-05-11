package model.item;

import enums.ItemType;

/**
 * PhÆ°Æ¡ng tiá»‡n giao thÃ´ng.
 */
public class Vehicle extends Item {

    private String make;
    private String model;
    private int year;
    private int mileage;

    public Vehicle(String name, String description, double startingPrice,
                   String sellerId, String make, String model, int year, int mileage) {
        super(name, description, startingPrice, sellerId, ItemType.VEHICLE);
        this.make    = make;
        this.model   = model;
        this.year    = year;
        this.mileage = mileage;
    }

    public Vehicle(String id, String name, String description, double startingPrice,
                   String sellerId, String make, String model, int year, int mileage) {
        super(id, name, description, startingPrice, sellerId, ItemType.VEHICLE);
        this.make    = make;
        this.model   = model;
        this.year    = year;
        this.mileage = mileage;
    }

    public String getMake()    { return make; }
    public String getModel()   { return model; }
    public int    getYear()    { return year; }
    public int    getMileage() { return mileage; }

    public void setMake(String make)       { this.make = make; touch(); }
    public void setModel(String model)     { this.model = model; touch(); }
    public void setYear(int year)          { this.year = year; touch(); }
    public void setMileage(int mileage)    { this.mileage = mileage; touch(); }

    @Override
    public String printInfo() {
        return super.printInfo() + String.format(" make=%s model=%s year=%d mileage=%dkm",
                make, model, year, mileage);
    }
}
