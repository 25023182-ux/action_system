package factory;

import model.item.Art;
import model.item.Item;

import java.util.Map;

public class ArtItemCreator implements ItemCreator {

    @Override
    public Item createNew(String name,
                          String description,
                          double startingPrice,
                          String sellerId,
                          Map<String, String> extraProps) {

        return new Art(
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "artist", "Unknown"),
                parseInt(get(extraProps, "yearCreated", "2000")),
                get(extraProps, "medium", "Mixed media")
        );
    }

    @Override
    public Item createExisting(String id,
                               String name,
                               String description,
                               double startingPrice,
                               String sellerId,
                               Map<String, String> extraProps) {

        return new Art(
                id,
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "artist", "Unknown"),
                parseInt(get(extraProps, "yearCreated", "2000")),
                get(extraProps, "medium", "Mixed media")
        );
    }

    private String get(Map<String, String> map,
                       String key,
                       String defaultValue) {

        if (map == null) {
            return defaultValue;
        }

        return map.getOrDefault(key, defaultValue);
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}