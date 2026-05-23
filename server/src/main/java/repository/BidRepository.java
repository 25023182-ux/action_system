package repository;

import config.DatabaseConfig;
import model.bid.BidTransaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository lưu và truy vấn lịch sử đặt giá.
 */
public class BidRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    public void save(BidTransaction bid) throws SQLException {
        if (bid == null) {
            throw new IllegalArgumentException("BidTransaction không được null.");
        }

        String sql = """
                INSERT INTO bids(id, auction_id, bidder_id, amount, bid_time)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bid.getId());
            statement.setString(2, bid.getAuctionId());
            statement.setString(3, bid.getBidderId());
            statement.setDouble(4, bid.getAmount());
            statement.setTimestamp(5, Timestamp.valueOf(bid.getBidTime()));

            statement.executeUpdate();
        }
    }

    // Lưu bid bằng connection đang có sẵn để dùng chung transaction
    public void save(Connection connection, BidTransaction bid)
            throws SQLException {

        if (bid == null) {
            throw new IllegalArgumentException("BidTransaction không được null.");
        }

        String sql = """
            INSERT INTO bids(id, auction_id, bidder_id, amount, bid_time)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bid.getId());
            statement.setString(2, bid.getAuctionId());
            statement.setString(3, bid.getBidderId());
            statement.setDouble(4, bid.getAmount());
            statement.setTimestamp(5, Timestamp.valueOf(bid.getBidTime()));

            statement.executeUpdate();
        }
    }

    public List<BidTransaction> findByAuctionId(String auctionId) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("auctionId không được để trống.");
        }

        List<BidTransaction> bids = new ArrayList<>();

        /*
         * Nếu nhiều bid có cùng bid_time, sắp xếp thêm theo amount ASC để biểu đồ giá
         * không bị vẽ tụt xuống do database trả thứ tự không ổn định.
         */
        String sql = """
                SELECT id, auction_id, bidder_id, amount, bid_time
                FROM bids
                WHERE auction_id = ?
                ORDER BY bid_time ASC, amount ASC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    bids.add(mapRow(resultSet));
                }
            }
        }

        return bids;
    }

    public List<BidTransaction> findByBidderId(String bidderId) throws SQLException {
        if (bidderId == null || bidderId.isBlank()) {
            throw new IllegalArgumentException("bidderId không được để trống.");
        }

        List<BidTransaction> bids = new ArrayList<>();

        String sql = """
                SELECT id, auction_id, bidder_id, amount, bid_time
                FROM bids
                WHERE bidder_id = ?
                ORDER BY bid_time DESC, amount DESC
                """;

        try (Connection connection = conn();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bidderId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    bids.add(mapRow(resultSet));
                }
            }
        }

        return bids;
    }

    private BidTransaction mapRow(ResultSet resultSet) throws SQLException {
        return new BidTransaction(
                resultSet.getString("id"),
                resultSet.getString("auction_id"),
                resultSet.getString("bidder_id"),
                resultSet.getDouble("amount"),
                resultSet.getTimestamp("bid_time").toLocalDateTime()
        );
    }
}