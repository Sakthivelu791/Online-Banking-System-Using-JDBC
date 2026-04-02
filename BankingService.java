package banking.service;

import banking.model.Account;
import banking.util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BankingService {



    public Account createAccount(String holderName, String accountType, double initialDeposit) {
        if (initialDeposit < 0)
            throw new IllegalArgumentException("Initial deposit cannot be negative.");

        String accountNumber = "ACC" + System.currentTimeMillis() % 9_999_999L;

        String sql = "INSERT INTO accounts (account_number, holder_name, account_type, balance) "
                   + "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, accountNumber);
            ps.setString(2, holderName);
            ps.setString(3, accountType);
            ps.setDouble(4, initialDeposit);
            ps.executeUpdate();

            Account account = new Account();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) account.setAccountId(keys.getInt(1));
            }
            account.setAccountNumber(accountNumber);
            account.setHolderName(holderName);
            account.setAccountType(accountType);
            account.setBalance(initialDeposit);


            if (initialDeposit > 0)
                recordTransaction(conn, account.getAccountId(),
                        "DEPOSIT", initialDeposit, 0, initialDeposit,
                        "Account opened – initial deposit");

            System.out.printf("✔ Account created: %s (ID %d)%n",
                    accountNumber, account.getAccountId());
            return account;

        } catch (SQLException e) {
            throw new RuntimeException("Error creating account: " + e.getMessage(), e);
        }
    }


    public double deposit(String accountNumber, double amount) {
        validateAmount(amount, "Deposit");

        String selectSql = "SELECT account_id, balance FROM accounts WHERE account_number = ?";
        String updateSql = "UPDATE accounts SET balance = ? WHERE account_id = ?";

        try (Connection conn = DBConnection.getConnection()) {


            int    accountId;
            double before;
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setString(1, accountNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        throw new RuntimeException("Account not found: " + accountNumber);
                    accountId = rs.getInt("account_id");
                    before    = rs.getDouble("balance");
                }
            }

            double after = before + amount;


            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setDouble(1, after);
                ps.setInt(2, accountId);
                ps.executeUpdate();
            }

            recordTransaction(conn, accountId, "DEPOSIT", amount, before, after, "Deposit");
            System.out.printf("✔ Deposited ₹%.2f → %s | New balance: ₹%.2f%n",
                    amount, accountNumber, after);
            return after;

        } catch (SQLException e) {
            throw new RuntimeException("Deposit failed: " + e.getMessage(), e);
        }
    }



    public double withdraw(String accountNumber, double amount) {
        validateAmount(amount, "Withdrawal");

        String selectSql = "SELECT account_id, balance FROM accounts WHERE account_number = ?";
        String updateSql = "UPDATE accounts SET balance = ? WHERE account_id = ?";

        try (Connection conn = DBConnection.getConnection()) {

            int    accountId;
            double before;
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setString(1, accountNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        throw new RuntimeException("Account not found: " + accountNumber);
                    accountId = rs.getInt("account_id");
                    before    = rs.getDouble("balance");
                }
            }

            if (amount > before)
                throw new RuntimeException(
                        "Insufficient funds. Balance: ₹" + before + ", Requested: ₹" + amount);

            double after = before - amount;

            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setDouble(1, after);
                ps.setInt(2, accountId);
                ps.executeUpdate();
            }

            recordTransaction(conn, accountId, "WITHDRAWAL", amount, before, after, "Withdrawal");
            System.out.printf("✔ Withdrawn ₹%.2f ← %s | New balance: ₹%.2f%n",
                    amount, accountNumber, after);
            return after;

        } catch (SQLException e) {
            throw new RuntimeException("Withdrawal failed: " + e.getMessage(), e);
        }
    }



    public void transfer(String fromNumber, String toNumber, double amount) {
        validateAmount(amount, "Transfer");
        if (fromNumber.equals(toNumber))
            throw new IllegalArgumentException("Source and destination cannot be the same.");

        String selectSql = "SELECT account_id, balance FROM accounts WHERE account_number = ?";
        String updateSql = "UPDATE accounts SET balance = ? WHERE account_id = ?";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);   // begin transaction

            try {
                int fromId; double fromBefore;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setString(1, fromNumber);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next())
                            throw new RuntimeException("Source account not found: " + fromNumber);
                        fromId     = rs.getInt("account_id");
                        fromBefore = rs.getDouble("balance");
                    }
                }
                if (amount > fromBefore)
                    throw new RuntimeException(
                            "Insufficient funds in " + fromNumber + ". Balance: ₹" + fromBefore);

                int toId; double toBefore;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setString(1, toNumber);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next())
                            throw new RuntimeException("Destination account not found: " + toNumber);
                        toId     = rs.getInt("account_id");
                        toBefore = rs.getDouble("balance");
                    }
                }

                double fromAfter = fromBefore - amount;
                double toAfter   = toBefore   + amount;

                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setDouble(1, fromAfter); ps.setInt(2, fromId); ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setDouble(1, toAfter); ps.setInt(2, toId); ps.executeUpdate();
                }

                recordTransaction(conn, fromId, "TRANSFER", amount,
                        fromBefore, fromAfter, "Transfer to " + toNumber);
                recordTransaction(conn, toId, "TRANSFER", amount,
                        toBefore, toAfter, "Transfer from " + fromNumber);

                conn.commit();
                System.out.printf("✔ Transferred ₹%.2f | %s → %s%n", amount, fromNumber, toNumber);

            } catch (Exception ex) {
                conn.rollback();
                throw new RuntimeException("Transfer rolled back: " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Transfer failed: " + e.getMessage(), e);
        }
    }


    public double checkBalance(String accountNumber) {
        String sql = "SELECT balance FROM accounts WHERE account_number = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next())
                    throw new RuntimeException("Account not found: " + accountNumber);
                double balance = rs.getDouble("balance");
                System.out.printf("Balance [%s]: ₹%.2f%n", accountNumber, balance);
                return balance;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Balance check failed: " + e.getMessage(), e);
        }
    }


    public void printTransactionHistory(String accountNumber) {
        String idSql = "SELECT account_id FROM accounts WHERE account_number = ?";
        String txSql = "SELECT transaction_type, amount, balance_before, balance_after, "
                     + "description, transaction_date "
                     + "FROM transactions WHERE account_id = ? ORDER BY transaction_date DESC";

        try (Connection conn = DBConnection.getConnection()) {

            int accountId;
            try (PreparedStatement ps = conn.prepareStatement(idSql)) {
                ps.setString(1, accountNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        throw new RuntimeException("Account not found: " + accountNumber);
                    accountId = rs.getInt("account_id");
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(txSql)) {
                ps.setInt(1, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    System.out.printf("%-12s %10s %12s %12s  %-25s  %s%n",
                            "Type", "Amount", "Before", "After", "Description", "Date");
                    System.out.println("-".repeat(90));
                    boolean any = false;
                    while (rs.next()) {
                        any = true;
                        System.out.printf("%-12s %10.2f %12.2f %12.2f  %-25s  %s%n",
                                rs.getString("transaction_type"),
                                rs.getDouble("amount"),
                                rs.getDouble("balance_before"),
                                rs.getDouble("balance_after"),
                                rs.getString("description"),
                                rs.getTimestamp("transaction_date"));
                    }
                    if (!any) System.out.println("  No transactions found.");
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("History failed: " + e.getMessage(), e);
        }
    }


    public List<Account> listAllAccounts() {
        String sql = "SELECT account_id, account_number, holder_name, account_type, balance "
                   + "FROM accounts ORDER BY created_at DESC";
        List<Account> list = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(new Account(
                        rs.getInt("account_id"),
                        rs.getString("account_number"),
                        rs.getString("holder_name"),
                        rs.getString("account_type"),
                        rs.getDouble("balance")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("List accounts failed: " + e.getMessage(), e);
        }
        return list;
    }


    public boolean deleteAccount(int accountId) {
        String sql = "DELETE FROM accounts WHERE account_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            boolean deleted = ps.executeUpdate() > 0;
            if (deleted) System.out.println("✔ Account " + accountId + " deleted.");
            else         System.out.println("✘ Account ID " + accountId + " not found.");
            return deleted;

        } catch (SQLException e) {
            throw new RuntimeException("Delete failed: " + e.getMessage(), e);
        }
    }


    private void validateAmount(double amount, String operation) {
        if (amount <= 0)
            throw new IllegalArgumentException(operation + " amount must be positive.");
    }

    private void recordTransaction(Connection conn, int accountId, String type,
                                   double amount, double before, double after,
                                   String description) throws SQLException {
        String sql = "INSERT INTO transactions "
                   + "(account_id, transaction_type, amount, balance_before, balance_after, description) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            ps.setString(2, type);
            ps.setDouble(3, amount);
            ps.setDouble(4, before);
            ps.setDouble(5, after);
            ps.setString(6, description);
            ps.executeUpdate();
        }
    }
}
