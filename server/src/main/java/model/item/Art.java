package model.item;

import enums.ItemType;

/**
 * Sáº£n pháº©m nghá»‡ thuáº­t.
 */
public class Art extends Item {

    private String artist;
    private int yearCreated;
    private String medium; // vÃ­ dá»¥: Oil on canvas

    public Art(String name, String description, double startingPrice,
               String sellerId, String artist, int yearCreated, String medium) {
        super(name, description, startingPrice, sellerId, ItemType.ART);
        this.artist      = artist;
        this.yearCreated = yearCreated;
        this.medium      = medium;
    }

    public Art(String id, String name, String description, double startingPrice,
               String sellerId, String artist, int yearCreated, String medium) {
        super(id, name, description, startingPrice, sellerId, ItemType.ART);
        this.artist      = artist;
        this.yearCreated = yearCreated;
        this.medium      = medium;
    }

    public String getArtist()       { return artist; }
    public int    getYearCreated()  { return yearCreated; }
    public String getMedium()       { return medium; }

    public void setArtist(String artist)           { this.artist = artist; touch(); }
    public void setYearCreated(int yearCreated)    { this.yearCreated = yearCreated; touch(); }
    public void setMedium(String medium)           { this.medium = medium; touch(); }

    @Override
    public String printInfo() {
        return super.printInfo() + String.format(" artist=%s year=%d medium=%s",
                artist, yearCreated, medium);
    }
}
