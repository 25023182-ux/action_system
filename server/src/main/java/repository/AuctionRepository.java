package repository;

import config.DatabaseConfig;
import enums.AuctionStatus;
import model.auction.Auction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Repository thao tác với bảng auctions.
 * File này chỉ xử lý đọc/ghi dữ liệu phiên đấu giá trong database.
 */
public class AuctionRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    public void save(Auction auction) throws SQLException {
        String sql = """
                INSERT INTO auctions(
                id, item_id, seller_id, current_price, current_winner_id,
                start_time, end_time, status, anti_sniping_extensions)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)  
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auction.getId());
            statement.setString(2, auction.getItemId());
            statement.setString(3, auction.getSellerId());
            statement.setDouble(4, auction.getCurrentPrice());
            statement.setString(5, auction.getCurrentWinnerId());
            statement.setTimestamp(6, Timestamp.valueOf(auction.getStartTime()));
            statement.setTimestamp(7, Timestamp.valueOf(auction.getEndTime()));
            statement.setString(8, auction.getStatus().name());
            statement.setInt(9, auction.getAntiSnipingExtensions());

            statement.executeUpdate();
        }
    }

    public Optional<Auction> findById(String id) throws SQLException {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }

        String sql = """
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                       start_time, end_time, status, anti_sniping_extensions
                FROM auctions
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

    // Lock auction row để xử lý bid trong cùng transaction
    public Optional<Auction> lockByIdForUpdate(Connection connection, String id)
            throws SQLException {

        if (id == null || id.isBlank()) {
            return Optional.empty();
        }

        String sql = """
            
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                   start_time, end_time, status, anti_sniping_extensions
            FROM auctions
            WHERE id = ?
            FOR UPDATE
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapRow(resultSet));
                }
            }
        }

        return Optional.empty();
    }

    public List<Auction> findByStatus(AuctionStatus status) throws SQLException {
        List<Auction> auctions = new ArrayList<>();

        String sql = """
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                       start_time, end_time, status, anti_sniping_extensions
                FROM auctions
                WHERE status = ?
                ORDER BY start_time DESC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.name());

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    auctions.add(mapRow(resultSet));
                }
            }
        }

        return auctions;
    }

    public List<Auction> findExpiredOpenOrRunningAuctions(LocalDateTime now) throws SQLException {
        List<Auction> auctions = new ArrayList<>();

        String sql = """
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                       start_time, end_time, status, anti_sniping_extensions
                FROM auctions
                WHERE status IN (?, ?)
                  AND end_time <= ?
                ORDER BY start_time DESC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, AuctionStatus.OPEN.name());
            statement.setString(2, AuctionStatus.RUNNING.name());
            statement.setTimestamp(3, Timestamp.valueOf(now));

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    auctions.add(mapRow(resultSet));
                }
            }
        }

        return auctions;
    }

    public List<Auction> findBySellerId(String sellerId) throws SQLException {
        List<Auction> auctions = new ArrayList<>();

        String sql = """
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                       start_time, end_time, status, anti_sniping_extensions
                FROM auctions
                WHERE seller_id = ?
                ORDER BY start_time DESC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, sellerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    auctions.add(mapRow(resultSet));
                }
            }
        }

        return auctions;
    }

    public List<Auction> findAll() throws SQLException {
        List<Auction> auctions = new ArrayList<>();

        String sql = """
                SELECT id, item_id, seller_id, current_price, current_winner_id,
                       start_time, end_time, status, anti_sniping_extensions
                FROM auctions
                ORDER BY start_time DESC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                auctions.add(mapRow(resultSet));
            }
        }

        return auctions;
    }

    /**
     * Cập nhật giá hiện tại và người đang giữ giá.
     * Hàm này giữ lại để các phần code cũ còn dùng không bị lỗi compile.
     */
    public void updateBidState(String auctionId, double newPrice, String winnerId) throws SQLException {
        String sql = """
                UPDATE auctions
                SET current_price = ?, current_winner_id = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDouble(1, newPrice);
            statement.setString(2, winnerId);
            statement.setString(3, auctionId);

            statement.executeUpdate();
        }
    }

    /**
     * Cập nhật giá theo kiểu an toàn cho concurrent bidding.
     *
     * Chỉ update nếu:
     * - Phiên vẫn đang RUNNING.
     * - Phiên chưa hết giờ.
     * - Giá mới cao hơn current_price hiện tại trong DB.
     *
     * Nếu có request khác update trước, điều kiện current_price < newPrice sẽ fail,
     * từ đó tránh việc bid thấp hơn hoặc bid bằng nhau vẫn được ghi đè.
     */
    public boolean updateBidStateIfHigher(String auctionId,
                                          double newPrice,
                                          String winnerId) throws SQLException {
        String sql = """
                UPDATE auctions
                SET current_price = ?, current_winner_id = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                  AND status = ?
                  AND end_time > CURRENT_TIMESTAMP
                  AND current_price < ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDouble(1, newPrice);
            statement.setString(2, winnerId);
            statement.setString(3, auctionId);
            statement.setString(4, AuctionStatus.RUNNING.name());
            statement.setDouble(5, newPrice);

            return statement.executeUpdate() == 1;
        }
    }

    // Cập nhật giá và winner trong transaction đang mở
    public boolean updateBidStateIfHigher(Connection connection,
                                          String auctionId,
                                          double newPrice,
                                          String winnerId)
            throws SQLException {

        String sql = """
            UPDATE auctions
            SET current_price = ?, current_winner_id = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
              AND status = ?
              AND end_time > CURRENT_TIMESTAMP
              AND current_price < ?
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDouble(1, newPrice);
            statement.setString(2, winnerId);
            statement.setString(3, auctionId);
            statement.setString(4, AuctionStatus.RUNNING.name());
            statement.setDouble(5, newPrice);

            return statement.executeUpdate() == 1;
        }
    }

    public void updateStatus(String auctionId, AuctionStatus status) throws SQLException {
        String sql = """
                UPDATE auctions
                SET status = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.name());
            statement.setString(2, auctionId);

            statement.executeUpdate();
        }
    }

    // Cập nhật trạng thái auction bằng connection đang có sẵn để dùng chung transaction
    public void updateStatus(Connection connection,
                             String auctionId,
                             AuctionStatus status)
            throws SQLException {

        String sql = """
            UPDATE auctions
            SET status = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.name());
            statement.setString(2, auctionId);

            statement.executeUpdate();
        }
    }

    public void updateEndTime(String auctionId, LocalDateTime newEndTime) throws SQLException {
        String sql = """
                UPDATE auctions
                SET end_time = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setTimestamp(1, Timestamp.valueOf(newEndTime));
            statement.setString(2, auctionId);

            statement.executeUpdate();
        }
    }

    // Cập nhật thời gian kết thúc và số lần anti-sniping đã gia hạn
    public void updateEndTimeAndExtensionCount(
            String auctionId,
            LocalDateTime newEndTime,
            int extensionCount
    ) throws SQLException {

        String sql = """
            UPDATE auctions
            SET end_time = ?,
                anti_sniping_extensions = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setTimestamp(1, Timestamp.valueOf(newEndTime));
            statement.setInt(2, extensionCount);
            statement.setString(3, auctionId);

            statement.executeUpdate();
        }
    }

    // Cập nhật giá hiện tại của auction
    public void updateCurrentPrice(String auctionId, double currentPrice)
            throws SQLException {

        String sql = """
            UPDATE auctions
            SET current_price = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDouble(1, currentPrice);
            statement.setString(2, auctionId);

            statement.executeUpdate();
        }
    }

    public void updateAuctionTimes(String auctionId,
                                   LocalDateTime newStartTime,
                                   LocalDateTime newEndTime) throws SQLException {
        String sql = """
            UPDATE auctions
            SET start_time = ?, end_time = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setTimestamp(1, Timestamp.valueOf(newStartTime));
            statement.setTimestamp(2, Timestamp.valueOf(newEndTime));
            statement.setString(3, auctionId);

            statement.executeUpdate();
        }
    }

    public void delete(String id) throws SQLException {
        String sql = "DELETE FROM auctions WHERE id = ?";

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();
        }
    }

    private Auction mapRow(ResultSet resultSet) throws SQLException {
        return new Auction(
                resultSet.getString("id"),
                resultSet.getString("item_id"),
                resultSet.getString("seller_id"),
                resultSet.getDouble("current_price"),
                resultSet.getString("current_winner_id"),
                resultSet.getTimestamp("start_time").toLocalDateTime(),
                resultSet.getTimestamp("end_time").toLocalDateTime(),
                AuctionStatus.valueOf(resultSet.getString("status")),
                resultSet.getInt("anti_sniping_extensions")
        );
    }
}