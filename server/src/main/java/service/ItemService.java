package service;

import enums.ItemType;
import exception.UserNotFoundException;
import factory.ItemFactory;
import model.item.Item;
import repository.ItemRepository;
import shared.dto.ItemDTO;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service xử lý thêm, sửa, xóa sản phẩm của Seller.
 */
public class ItemService {

    private final ItemRepository itemRepo;

    public ItemService(ItemRepository itemRepo) {
        this.itemRepo = itemRepo;
    }

    public ItemDTO createItem(String name,
                              String description,
                              double startingPrice,
                              String sellerId,
                              ItemType type,
                              Map<String, String> extraProps) throws SQLException {
        Item item = ItemFactory.create(name, description, startingPrice, sellerId, type, extraProps);

        String imageUrl = readExtra(extraProps, "imageUrl", "image", "imagePath");
        item.setImageUrl(imageUrl);

        itemRepo.save(item);
        return toDTO(item);
    }

    public ItemDTO updateItem(String itemId,
                              String name,
                              String description,
                              double startingPrice,
                              String requestingSellerId) throws SQLException {
        Item item = itemRepo.findById(itemId)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy item: " + itemId));

        if (!item.getSellerId().equals(requestingSellerId)) {
            throw new SecurityException("Bạn không có quyền sửa item này.");
        }

        item.setName(name);
        item.setDescription(description);
        item.setStartingPrice(startingPrice);

        itemRepo.update(item);
        return toDTO(item);
    }

    public void deleteItem(String itemId, String requestingSellerId) throws SQLException {
        Item item = itemRepo.findById(itemId)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy item: " + itemId));

        if (!item.getSellerId().equals(requestingSellerId)) {
            throw new SecurityException("Bạn không có quyền xóa item này.");
        }

        itemRepo.delete(itemId);
    }

    public List<ItemDTO> getItemsBySeller(String sellerId) throws SQLException {
        return itemRepo.findBySellerId(sellerId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<ItemDTO> getAllItems() throws SQLException {
        return itemRepo.findAll()
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public ItemDTO getItem(String itemId) throws SQLException {
        Item item = itemRepo.findById(itemId)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy item: " + itemId));

        return toDTO(item);
    }

    private String readExtra(Map<String, String> extraProps, String... keys) {
        if (extraProps == null) {
            return null;
        }

        for (String key : keys) {
            String value = extraProps.get(key);

            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }

        return null;
    }

    private ItemDTO toDTO(Item item) {
        return new ItemDTO(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getStartingPrice(),
                item.getSellerId(),
                item.getItemType(),
                item.getImageUrl()
        );
    }
}