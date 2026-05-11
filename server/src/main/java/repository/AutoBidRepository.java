package repository;

import config.DatabaseConfig;
import model.bid.AutoBid;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * CRUD cáº¥u hÃ¬nh auto-bid.
 */
public class AutoBidRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    public void save(AutoBid autoBid) throws SQLException {
        String sql = "INSERT INTO auto_bids(id, auction_id, bidder_id, max_bid, increment) VALUES(?,?,?,?,?)";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, autoBid.getId());
            ps.setString(2, autoBid.getAuctionId());
            ps.setString(3, autoBid.getBidderId());
            ps.setDouble(4, autoBid.getMaxBid());
            ps.setDouble(5, autoBid.getIncrement());
            ps.executeUpdate();
        }
    }

    public List<AutoBid> findByAuctionId(String auctionId) throws SQLException {
        List<AutoBid> list = new ArrayList<>();
        String sql = "SELECT * FROM auto_bids WHERE auction_id = ? ORDER BY id ASC";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, auctionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AutoBid(
                            rs.getString("id"),
                            rs.getString("auction_id"),
                            rs.getString("bidder_id"),
                            rs.getDouble("max_bid"),
                            rs.getDouble("increment")
                    ));
                }
            }
        }
        return list;
    }

    public Optional<AutoBid> findByAuctionAndBidder(String auctionId, String bidderId) throws SQLException {
        String sql = "SELECT * FROM auto_bids WHERE auction_id = ? AND bidder_id = ?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, auctionId);
            ps.setString(2, bidderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new AutoBid(
                            rs.getString("id"),
                            rs.getString("auction_id"),
                            rs.getString("bidder_id"),
                            rs.getDouble("max_bid"),
                            rs.getDouble("increment")
                    ));
                }
            }
        }
        return Optional.empty();
    }

    public void delete(String id) throws SQLException {
        String sql = "DELETE FROM auto_bids WHERE id = ?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.executeUpdate();
        }
    }
}

