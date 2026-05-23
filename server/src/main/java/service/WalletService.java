package service;

import model.wallet.WalletSnapshot;
import model.wallet.WalletTransaction;
import model.wallet.WalletTransactionType;
import repository.WalletRepository;
import config.DatabaseConfig;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class WalletService {

    private final WalletRepository walletRepository =
            new WalletRepository();

    /**
     * Lấy thông tin ví hiện tại
     */
    public WalletSnapshot getWallet(String userId)
            throws SQLException {

        return walletRepository.getWalletSnapshot(userId);
    }

    /**
     * Lấy lịch sử giao dịch ví
     */
    public List<WalletTransaction> getHistory(String userId)
            throws SQLException {

        return walletRepository.findTransactionsByUser(userId);
    }

    /**
     * Nạp tiền demo
     */
    public void deposit(
            String userId,
            double amount,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Deposit amount must be greater than 0"
            );
        }

        try (Connection c =
                     DatabaseConfig.getInstance().getConnection()) {

            c.setAutoCommit(false);

            try {

                WalletSnapshot snapshot =
                        walletRepository.lockWalletForUpdate(
                                c,
                                userId
                        );

                double oldBalance = snapshot.getBalance();
                double oldLocked = snapshot.getLockedBalance();

                double newBalance = oldBalance + amount;

                walletRepository.updateBalance(
                        c,
                        userId,
                        newBalance
                );

                WalletTransaction tx =
                        buildTransaction(
                                userId,
                                WalletTransactionType.DEPOSIT,
                                amount,
                                oldBalance,
                                newBalance,
                                oldLocked,
                                oldLocked,
                                null,
                                description
                        );


                walletRepository.insertTransaction(c, tx);

                c.commit();

            } catch (Exception e) {

                c.rollback();
                throw e;
            }
        }
    }

    /**
     * Khóa tiền khi user đang dẫn đầu bid
     */
    public void lockAmount(
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Lock amount must be greater than 0"
            );
        }

        try (Connection c =
                     DatabaseConfig.getInstance().getConnection()) {

            c.setAutoCommit(false);

            try {

                WalletSnapshot snapshot =
                        walletRepository.lockWalletForUpdate(
                                c,
                                userId
                        );

                double balance = snapshot.getBalance();
                double locked = snapshot.getLockedBalance();

                double available = balance - locked;

                if (available < amount) {

                    throw new IllegalStateException(
                            "Insufficient available balance"
                    );
                }

                double newLocked = locked + amount;

                walletRepository.updateLockedBalance(
                        c,
                        userId,
                        newLocked
                );

                WalletTransaction tx =
                        buildTransaction(
                                userId,
                                WalletTransactionType.LOCK,
                                amount,
                                balance,
                                balance,
                                locked,
                                newLocked,
                                auctionId,
                                description
                        );

                walletRepository.insertTransaction(c, tx);

                c.commit();

            } catch (Exception e) {

                c.rollback();
                throw e;
            }
        }
    }

    /**
     * Mở khóa tiền khi bị outbid
     */
    public void unlockAmount(
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Unlock amount must be greater than 0"
            );
        }

        try (Connection c =
                     DatabaseConfig.getInstance().getConnection()) {

            c.setAutoCommit(false);

            try {

                WalletSnapshot snapshot =
                        walletRepository.lockWalletForUpdate(
                                c,
                                userId
                        );

                double balance = snapshot.getBalance();
                double locked = snapshot.getLockedBalance();

                if (locked < amount) {

                    throw new IllegalStateException(
                            "Locked balance is not enough"
                    );
                }

                double newLocked = locked - amount;

                walletRepository.updateLockedBalance(
                        c,
                        userId,
                        newLocked
                );

                WalletTransaction tx =
                        buildTransaction(
                                userId,
                                WalletTransactionType.UNLOCK,
                                amount,
                                balance,
                                balance,
                                locked,
                                newLocked,
                                auctionId,
                                description
                        );

                walletRepository.insertTransaction(c, tx);

                c.commit();

            } catch (Exception e) {

                c.rollback();
                throw e;
            }
        }
    }

    // Thanh toán khi thắng auction
    public void payFromLocked(
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        try (Connection c =
                     DatabaseConfig.getInstance().getConnection()) {

            c.setAutoCommit(false);

            try {
                payFromLockedInTransaction(
                        c,
                        userId,
                        amount,
                        auctionId,
                        description
                );

                c.commit();

            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        }
    }
    // Logic thanh toán dùng trong transaction có sẵn
    public void payFromLockedInTransaction(
            Connection c,
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than 0"
            );
        }

        WalletSnapshot snapshot =
                walletRepository.lockWalletForUpdate(
                        c,
                        userId
                );

        double balance = snapshot.getBalance();
        double locked = snapshot.getLockedBalance();

        if (balance < amount) {
            throw new IllegalStateException(
                    "Balance is not enough"
            );
        }

        if (locked < amount) {
            throw new IllegalStateException(
                    "Locked balance is not enough"
            );
        }

        double newBalance = balance - amount;
        double newLocked = locked - amount;

        walletRepository.updateBalance(
                c,
                userId,
                newBalance
        );

        walletRepository.updateLockedBalance(
                c,
                userId,
                newLocked
        );

        WalletTransaction tx =
                buildTransaction(
                        userId,
                        WalletTransactionType.PAYMENT,
                        amount,
                        balance,
                        newBalance,
                        locked,
                        newLocked,
                        auctionId,
                        description
                );

        walletRepository.insertTransaction(c, tx);
    }

    /**
     * Release tiền cho seller sau khi buyer xác nhận nhận hàng
     */
    public void releaseToSeller(
            String sellerId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Release amount must be greater than 0"
            );
        }

        try (Connection c =
                     DatabaseConfig.getInstance().getConnection()) {

            c.setAutoCommit(false);

            try {

                WalletSnapshot snapshot =
                        walletRepository.lockWalletForUpdate(
                                c,
                                sellerId
                        );

                double oldBalance = snapshot.getBalance();
                double oldLocked = snapshot.getLockedBalance();

                double newBalance = oldBalance + amount;

                walletRepository.updateBalance(
                        c,
                        sellerId,
                        newBalance
                );

                WalletTransaction tx =
                        buildTransaction(
                                sellerId,
                                WalletTransactionType.RELEASE,
                                amount,
                                oldBalance,
                                newBalance,
                                oldLocked,
                                oldLocked,
                                auctionId,
                                description
                        );

                walletRepository.insertTransaction(c, tx);

                c.commit();

            } catch (Exception e) {

                c.rollback();
                throw e;
            }
        }
    }
    /**
     * Tạo object transaction
     */
    private WalletTransaction buildTransaction(
            String userId,
            WalletTransactionType type,
            double amount,
            double balanceBefore,
            double balanceAfter,
            double lockedBefore,
            double lockedAfter,
            String auctionId,
            String description
    ) {

        WalletTransaction tx = new WalletTransaction();

        tx.setId(UUID.randomUUID().toString());

        tx.setUserId(userId);

        tx.setType(type);

        tx.setAmount(amount);

        tx.setBalanceBefore(balanceBefore);
        tx.setBalanceAfter(balanceAfter);

        tx.setLockedBefore(lockedBefore);
        tx.setLockedAfter(lockedAfter);

        tx.setAuctionId(auctionId);

        tx.setDescription(description);

        tx.setCreatedAt(LocalDateTime.now());

        return tx;
    }
    // Khóa tiền bằng connection đang có sẵn để dùng chung transaction
    public void lockAmount(
            Connection c,
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            return;
        }

        WalletSnapshot snapshot =
                walletRepository.lockWalletForUpdate(c, userId);

        double balance = snapshot.getBalance();
        double locked = snapshot.getLockedBalance();
        double available = balance - locked;

        if (available < amount) {
            throw new IllegalStateException(
                    "Số dư khả dụng không đủ."
            );
        }

        double newLocked = locked + amount;

        walletRepository.updateLockedBalance(
                c,
                userId,
                newLocked
        );

        WalletTransaction tx =
                buildTransaction(
                        userId,
                        WalletTransactionType.LOCK,
                        amount,
                        balance,
                        balance,
                        locked,
                        newLocked,
                        auctionId,
                        description
                );

        walletRepository.insertTransaction(c, tx);
    }

    // Mở khóa tiền bằng connection đang có sẵn để dùng chung transaction
    public void unlockAmount(
            Connection c,
            String userId,
            double amount,
            String auctionId,
            String description
    ) throws SQLException {

        if (amount <= 0) {
            return;
        }

        WalletSnapshot snapshot =
                walletRepository.lockWalletForUpdate(c, userId);

        double balance = snapshot.getBalance();
        double locked = snapshot.getLockedBalance();

        if (locked < amount) {
            throw new IllegalStateException(
                    "Số tiền đang bị giữ không đủ."
            );
        }

        double newLocked = locked - amount;

        walletRepository.updateLockedBalance(
                c,
                userId,
                newLocked
        );

        WalletTransaction tx =
                buildTransaction(
                        userId,
                        WalletTransactionType.UNLOCK,
                        amount,
                        balance,
                        balance,
                        locked,
                        newLocked,
                        auctionId,
                        description
                );

        walletRepository.insertTransaction(c, tx);
    }
}