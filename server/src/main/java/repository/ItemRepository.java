package repository;

import config.DatabaseConfig;
import enums.ItemType;
import factory.ItemFactory;
import model.item.Item;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Repository thao tác với bảng items.
 */
public class ItemRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    public void save(Item item) throws SQLException {
        String sql = """
                INSERT INTO items(id, name, description, starting_price, seller_id, item_type, image_url)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, item.getId());
            statement.setString(2, item.getName());
            statement.setString(3, item.getDescription());
            statement.setDouble(4, item.getStartingPrice());
            statement.setString(5, item.getSellerId());
            statement.setString(6, item.getItemType().name());
            statement.setString(7, item.getImageUrl());

            statement.executeUpdate();
        }
    }

    public Optional<Item> findById(String id) throws SQLException {
        String sql = """
                SELECT id, name, description, starting_price, seller_id, item_type, image_url
                FROM items
                WHERE id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapRow(resultSet));
                }
            }
        }

        return Optional.empty();
    }

    public List<Item> findBySellerId(String sellerId) throws SQLException {
        List<Item> items = new ArrayList<>();

        String sql = """
                SELECT id, name, description, starting_price, seller_id, item_type, image_url
                FROM items
                WHERE seller_id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, sellerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    items.add(mapRow(resultSet));
                }
            }
        }

        return items;
    }

    public List<Item> findAll() throws SQLException {
        List<Item> items = new ArrayList<>();

        String sql = """
                SELECT id, name, description, starting_price, seller_id, item_type, image_url
                FROM items
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                items.add(mapRow(resultSet));
            }
        }

        return items;
    }

    public void update(Item item) throws SQLException {
        String sql = """
                UPDATE items
                SET name = ?, description = ?, starting_price = ?, image_url = ?
                WHERE id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, item.getName());
            statement.setString(2, item.getDescription());
            statement.setDouble(3, item.getStartingPrice());
            statement.setString(4, item.getImageUrl());
            statement.setString(5, item.getId());

            statement.executeUpdate();
        }
    }
    public void updateItemType(String itemId, ItemType itemType) throws SQLException {
        String sql = """
            UPDATE items
            SET item_type = ?
            WHERE id = ?
            """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, itemType.name());
            statement.setString(2, itemId);

            statement.executeUpdate();
        }
    }

    public void delete(String id) throws SQLException {
        String sql = "DELETE FROM items WHERE id = ?";

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();
        }
    }

    private Item mapRow(ResultSet resultSet) throws SQLException {
        String id = resultSet.getString("id");
        String name = resultSet.getString("name");
        String description = resultSet.getString("description");
        double startPrice = resultSet.getDouble("starting_price");
        String sellerId = resultSet.getString("seller_id");
        ItemType itemType = ItemType.valueOf(resultSet.getString("item_type"));
        String imageUrl = resultSet.getString("image_url");

        Item item = ItemFactory.create(id, name, description, startPrice, sellerId, itemType, null);
        item.setImageUrl(imageUrl);

        return item;
    }
}