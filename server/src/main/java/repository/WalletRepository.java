package repository;

import config.DatabaseConfig;
import model.wallet.WalletSnapshot;
import model.wallet.WalletTransaction;
import model.wallet.WalletTransactionType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class WalletRepository {

    private Connection conn() throws SQLException {
        return DatabaseConfig.getInstance().getConnection();
    }

    /**
     * Lấy thông tin ví hiện tại của user
     */
    public WalletSnapshot getWalletSnapshot(String userId) throws SQLException {

        String sql = """
                SELECT balance, locked_balance
                FROM users
                WHERE id = ?
                """;

        try (Connection c = conn();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return new WalletSnapshot(
                            rs.getDouble("balance"),
                            rs.getDouble("locked_balance")
                    );
                }
            }
        }

        return new WalletSnapshot(0, 0);
    }

    /**
     * Cập nhật balance
     */
    public void updateBalance(
            Connection c,
            String userId,
            double newBalance
    ) throws SQLException {

        String sql = """
                UPDATE users
                SET balance = ?
                WHERE id = ?
                """;

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setDouble(1, newBalance);
            ps.setString(2, userId);

            ps.executeUpdate();
        }
    }

    /**
     * Cập nhật locked balance
     */
    public void updateLockedBalance(
            Connection c,
            String userId,
            double newLockedBalance
    ) throws SQLException {

        String sql = """
                UPDATE users
                SET locked_balance = ?
                WHERE id = ?
                """;

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setDouble(1, newLockedBalance);
            ps.setString(2, userId);

            ps.executeUpdate();
        }
    }

    /**
     * Lock row user để tránh race condition
     */
    public WalletSnapshot lockWalletForUpdate(
            Connection c,
            String userId
    ) throws SQLException {

        String sql = """
                SELECT balance, locked_balance
                FROM users
                WHERE id = ?
                FOR UPDATE
                """;

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return new WalletSnapshot(
                            rs.getDouble("balance"),
                            rs.getDouble("locked_balance")
                    );
                }
            }
        }

        return new WalletSnapshot(0, 0);
    }

    /**
     * Lưu lịch sử giao dịch ví
     */
    public void insertTransaction(
            Connection c,
            WalletTransaction tx
    ) throws SQLException {

        String sql = """
                INSERT INTO wallet_transactions(
                    id,
                    user_id,
                    type,
                    amount,
                    balance_before,
                    balance_after,
                    locked_before,
                    locked_after,
                    auction_id,
                    description,
                    created_at
                )
                VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, tx.getId());
            ps.setString(2, tx.getUserId());
            ps.setString(3, tx.getType().name());

            ps.setDouble(4, tx.getAmount());

            ps.setDouble(5, tx.getBalanceBefore());
            ps.setDouble(6, tx.getBalanceAfter());

            ps.setDouble(7, tx.getLockedBefore());
            ps.setDouble(8, tx.getLockedAfter());

            ps.setString(9, tx.getAuctionId());

            ps.setString(10, tx.getDescription());

            ps.setObject(11, tx.getCreatedAt());

            ps.executeUpdate();
        }
    }

    /**
     * Lấy lịch sử ví của user
     */
    public List<WalletTransaction> findTransactionsByUser(
            String userId
    ) throws SQLException {

        List<WalletTransaction> list = new ArrayList<>();

        String sql = """
                SELECT *
                FROM wallet_transactions
                WHERE user_id = ?
                ORDER BY created_at DESC
                """;

        try (Connection c = conn();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    WalletTransaction tx = new WalletTransaction();

                    tx.setId(rs.getString("id"));
                    tx.setUserId(rs.getString("user_id"));

                    tx.setType(
                            WalletTransactionType.valueOf(
                                    rs.getString("type")
                            )
                    );

                    tx.setAmount(rs.getDouble("amount"));

                    tx.setBalanceBefore(
                            rs.getDouble("balance_before")
                    );

                    tx.setBalanceAfter(
                            rs.getDouble("balance_after")
                    );

                    tx.setLockedBefore(
                            rs.getDouble("locked_before")
                    );

                    tx.setLockedAfter(
                            rs.getDouble("locked_after")
                    );

                    tx.setAuctionId(
                            rs.getString("auction_id")
                    );

                    tx.setDescription(
                            rs.getString("description")
                    );

                    tx.setCreatedAt(
                            rs.getTimestamp("created_at")
                                    .toLocalDateTime()
                    );

                    list.add(tx);
                }
            }
        }

        return list;
    }
}