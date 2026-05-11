package model;

import javafx.beans.property.*;

public class ItemModel {

    private final StringProperty id          = new SimpleStringProperty();
    private final StringProperty name        = new SimpleStringProperty();
    private final StringProperty description = new SimpleStringProperty();
    private final StringProperty type        = new SimpleStringProperty();
    private final DoubleProperty basePrice   = new SimpleDoubleProperty();

    public ItemModel() {}

    public ItemModel(String id, String name, String description, String type, double basePrice) {
        this.id.set(id);
        this.name.set(name);
        this.description.set(description);
        this.type.set(type);
        this.basePrice.set(basePrice);
    }

    public String getId()              { return id.get(); }
    public void   setId(String v)      { id.set(v); }

    public String getName()            { return name.get(); }
    public void   setName(String v)    { name.set(v); }
    public StringProperty nameProperty() { return name; }

    public String getDescription()        { return description.get(); }
    public void   setDescription(String v){ description.set(v); }

    public String getType()            { return type.get(); }
    public void   setType(String v)    { type.set(v); }
    public StringProperty typeProperty() { return type; }

    public double getBasePrice()         { return basePrice.get(); }
    public void   setBasePrice(double v) { basePrice.set(v); }
    public DoubleProperty basePriceProperty() { return basePrice; }
}
