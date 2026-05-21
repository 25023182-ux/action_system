package factory;

import enums.ItemType;
import model.item.Item;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ItemFactory {

    private static final Map<ItemType, ItemCreator> CREATORS = new ConcurrentHashMap<>();

    static {
        register(ItemType.ELECTRONICS, new ElectronicsItemCreator());
        register(ItemType.ART, new ArtItemCreator());
        register(ItemType.VEHICLE, new VehicleItemCreator());
    }

    private ItemFactory() {
    }

    public static void register(ItemType type, ItemCreator creator) {
        if (type == null) {
            throw new IllegalArgumentException("ItemType không được null.");
        }

        if (creator == null) {
            throw new IllegalArgumentException("ItemCreator không được null.");
        }

        CREATORS.put(type, creator);
    }

    public static Item create(String name,
                              String description,
                              double startingPrice,
                              String sellerId,
                              ItemType type,
                              Map<String, String> extraProps) {
        return getCreator(type).createNew(
                name,
                description,
                startingPrice,
                sellerId,
                extraProps
        );
    }

    public static Item create(String id,
                              String name,
                              String description,
                              double startingPrice,
                              String sellerId,
                              ItemType type,
                              Map<String, String> extraProps) {
        return getCreator(type).createExisting(
                id,
                name,
                description,
                startingPrice,
                sellerId,
                extraProps
        );
    }

    private static ItemCreator getCreator(ItemType type) {
        if (type == null) {
            type = ItemType.ELECTRONICS;
        }

        ItemCreator creator = CREATORS.get(type);

        if (creator == null) {
            throw new IllegalArgumentException("Unsupported item type: " + type);
        }

        return creator;
    }
}