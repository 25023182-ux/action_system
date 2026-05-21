package factory;

import model.item.Item;
import model.item.Vehicle;

import java.util.Map;

public class VehicleItemCreator implements ItemCreator {

    @Override
    public Item createNew(String name,
                          String description,
                          double startingPrice,
                          String sellerId,
                          Map<String, String> extraProps) {
        return new Vehicle(
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "make", "Unknown"),
                get(extraProps, "model", "Unknown"),
                parseInt(get(extraProps, "year", "2000")),
                parseInt(get(extraProps, "mileage", "0"))
        );
    }

    @Override
    public Item createExisting(String id,
                               String name,
                               String description,
                               double startingPrice,
                               String sellerId,
                               Map<String, String> extraProps) {
        return new Vehicle(
                id,
                name,
                description,
                startingPrice,
                sellerId,
                get(extraProps, "make", "Unknown"),
                get(extraProps, "model", "Unknown"),
                parseInt(get(extraProps, "year", "2000")),
                parseInt(get(extraProps, "mileage", "0"))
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