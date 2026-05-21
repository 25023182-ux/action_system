package factory;

import model.item.Item;

import java.util.Map;

public interface ItemCreator {

    Item createNew(
            String name,
            String description,
            double startingPrice,
            String sellerId,
            Map<String, String> extraProps
    );

    Item createExisting(
            String id,
            String name,
            String description,
            double startingPrice,
            String sellerId,
            Map<String, String> extraProps
    );
}