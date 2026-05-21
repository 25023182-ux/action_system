package factory;

import model.item.Electronics;
import model.item.Item;

import java.util.Map;

public class ElectronicsItemCreator implements ItemCreator {

    @Override
    public Item createNew(String name,
                          String description,
                          double startingPrice,
                          String sellerId,
                          Map<String, String> extraProps) {
        return new Electronics(
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "brand", "Unknown"),
                get(extraProps, "modelNumber", "N/A"),
                parseInt(get(extraProps, "warrantyMonths", "12"))
        );
    }

    @Override
    public Item createExisting(String id,
                               String name,
                               String description,
                               double startingPrice,
                               String sellerId,
                               Map<String, String> extraProps) {
        return new Electronics(
                id,
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "brand", "Unknown"),
                get(extraProps, "modelNumber", "N/A"),
                parseInt(get(extraProps, "warrantyMonths", "12"))
        );
    }

    private String get(Map<String, String> map, String key, String defaultValue) {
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