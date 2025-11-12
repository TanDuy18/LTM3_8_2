package org.example.ltm3_8_2.server;

import org.example.ltm3_8_2.common.UserDTO;

import java.sql.*;
import java.util.Optional;

public class BDManager {
    private static final String DB_URL = "jdbc:mysql://localhost:3306/bank_lab?useSSL=false&allowPublicKeyRetrieval=true";
    private static final String DB_USER = "root";  // Thay bằng user của bạn
    private static final String DB_PASS = "TanDui18@IT.com";  // Thay bằng pass

    private Connection conn;

    public BDManager() {
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            System.out.println("DB connected successfully!");
        } catch (SQLException e) {
            System.err.println("DB connection failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Helper: Đảm bảo connection không null/closed
    private void ensureConnection() throws SQLException {
        if (conn == null || conn.isClosed()) {
            throw new SQLException("Database connection is closed or null!");
        }
    }

    // Register user: Insert email, sdt, password (balance default 0)
    public boolean registerUser(UserDTO user) {
        String sql = "INSERT INTO users (email, sdt, password, balance, is_logged_in) VALUES (?, ?, ?, 0, FALSE)";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setString(1, user.getEmail());
                pstmt.setString(2, user.getSdt());
                pstmt.setString(3, hashPassword(user.getPassword()));
                int rows = pstmt.executeUpdate();
                if (rows > 0) {
                    ResultSet rs = pstmt.getGeneratedKeys();
                    if (rs.next()) {
                        user.setId(rs.getInt(1));
                        return true;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Register error: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    // Register user với password đã hash (dùng cho sync từ server khác)
    public boolean registerUserWithHashedPassword(String email, String sdt, String hashedPassword) {
        String sql = "INSERT INTO users (email, sdt, password, balance, is_logged_in) VALUES (?, ?, ?, 0, FALSE)";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setString(1, email);
                pstmt.setString(2, sdt);
                pstmt.setString(3, hashedPassword);  // Password đã hash rồi
                int rows = pstmt.executeUpdate();
                return rows > 0;
            }
        } catch (SQLException e) {
            System.err.println("Register with hashed password error: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    // Login: Check bằng email HOẶC sdt, và set is_logged_in = TRUE
    public Optional<UserDTO> loginUser(String identifier, String password) {
        String sql = "SELECT * FROM users WHERE (sdt = ? OR email = ?) AND password = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, identifier);
                pstmt.setString(2, identifier);
                pstmt.setString(3, hashPassword(password));
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    UserDTO user = new UserDTO();
                    user.setId(rs.getInt("id"));
                    user.setEmail(rs.getString("email"));
                    user.setSdt(rs.getString("sdt"));
                    user.setPassword(rs.getString("password"));
                    user.setBalance(rs.getDouble("balance"));
                    user.setLoggedIn(true);
                    // Update DB: Set logged_in = TRUE
                    updateLoggedIn(user.getId(), true);
                    return Optional.of(user);
                }
            }
        } catch (SQLException e) {
            System.err.println("Login error: " + e.getMessage());
            e.printStackTrace();
        }
        return Optional.empty();
    }

    // Logout: Set is_logged_in = FALSE
    public boolean logoutUser(int userId) {
        return updateLoggedIn(userId, false);
    }

    // Deposit (dùng sdt để find và update)
    public boolean deposit(String sdt, double amount) {
        if (amount <= 0) return false;
        Optional<UserDTO> optUser = findUserBySdt(sdt);
        if (optUser.isPresent()) {
            int userId = optUser.get().getId();
            double current = optUser.get().getBalance();  // Lấy từ cache query
            return updateBalance(userId, current + amount);
        }
        return false;
    }

    // Withdraw (dùng sdt để find và update)
    public boolean withdraw(String sdt, double amount) {
        if (amount <= 0) return false;
        Optional<UserDTO> optUser = findUserBySdt(sdt);
        if (optUser.isPresent()) {
            int userId = optUser.get().getId();
            double current = optUser.get().getBalance();  // Lấy từ cache query
            if (amount > current) return false;
            return updateBalance(userId, current - amount);
        }
        return false;
    }

    // Transfer trong server (dùng sdt để find user)
    public boolean transfer(String fromSdt, String toSdt, double amount) {
        if (amount <= 0) return false;
        Optional<UserDTO> fromOpt = findUserBySdt(fromSdt);
        Optional<UserDTO> toOpt = findUserBySdt(toSdt);
        if (fromOpt.isPresent() && toOpt.isPresent()) {
            int fromId = fromOpt.get().getId();
            int toId = toOpt.get().getId();
            double fromCurrent = fromOpt.get().getBalance();  // Lấy từ cache
            if (amount > fromCurrent) return false;
            // Transaction: Withdraw then deposit (không rollback nếu fail, đơn giản)
            boolean withdrawOk = updateBalance(fromId, fromCurrent - amount);
            if (withdrawOk) {
                return deposit(toSdt, amount);  // Reuse deposit với sdt (không dùng toId)
            }
        }
        return false;
    }

    // Get balance by sdt (cho ServerImpl.getBalance(String sdt))
    public double getBalance(String sdt) {
        Optional<UserDTO> optUser = findUserBySdt(sdt);
        return optUser.map(UserDTO::getBalance).orElse(0.0);
    }

    // Get balance by userId (internal use)
    public double getBalance(int userId) {
        String sql = "SELECT balance FROM users WHERE id = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, userId);
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    return rs.getDouble("balance");
                }
            }
        } catch (SQLException e) {
            System.err.println("Get balance error: " + e.getMessage());
            e.printStackTrace();
        }
        return 0.0;
    }

    // Helper: Update balance
    private boolean updateBalance(int userId, double newBalance) {
        String sql = "UPDATE users SET balance = ? WHERE id = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setDouble(1, newBalance);
                pstmt.setInt(2, userId);
                return pstmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("Update balance error: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    // Helper: Update logged_in
    private boolean updateLoggedIn(int userId, boolean loggedIn) {
        String sql = "UPDATE users SET is_logged_in = ? WHERE id = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setBoolean(1, loggedIn);
                pstmt.setInt(2, userId);
                return pstmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("Update logged_in error: " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }

    // Find user by SDT (dùng cho deposit/withdraw/transfer)
    public Optional<UserDTO> findUserBySdt(String sdt) {
        String sql = "SELECT * FROM users WHERE sdt = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, sdt);
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    UserDTO user = new UserDTO();
                    user.setId(rs.getInt("id"));
                    user.setEmail(rs.getString("email"));
                    user.setSdt(rs.getString("sdt"));
                    user.setBalance(rs.getDouble("balance"));
                    user.setLoggedIn(rs.getBoolean("is_logged_in"));
                    return Optional.of(user);
                }
            }
        } catch (SQLException e) {
            System.err.println("Find user by sdt error: " + e.getMessage());
            e.printStackTrace();
        }
        return Optional.empty();
    }

    // Find user by identifier (email hoặc sdt)
    public Optional<UserDTO> findUserByIdentifier(String identifier) {
        String sql = "SELECT * FROM users WHERE sdt = ? OR email = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, identifier);
                pstmt.setString(2, identifier);
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    UserDTO user = new UserDTO();
                    user.setId(rs.getInt("id"));
                    user.setEmail(rs.getString("email"));
                    user.setSdt(rs.getString("sdt"));
                    user.setBalance(rs.getDouble("balance"));
                    user.setLoggedIn(rs.getBoolean("is_logged_in"));
                    return Optional.of(user);
                }
            }
        } catch (SQLException e) {
            System.err.println("Find user by identifier error: " + e.getMessage());
            e.printStackTrace();
        }
        return Optional.empty();
    }

    // Hash password (TODO: Thay bằng BCrypt)
    private String hashPassword(String password) {
        return password;  // Plain text tạm thời
    }

    // Lấy password đã hash của user (dùng cho sync)
    public String getHashedPassword(String sdt) {
        String sql = "SELECT password FROM users WHERE sdt = ?";
        try {
            ensureConnection();
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, sdt);
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    return rs.getString("password");
                }
            }
        } catch (SQLException e) {
            System.err.println("Get hashed password error: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    public void close() {
        try {
            if (conn != null && !conn.isClosed()) {
                conn.close();
                System.out.println("DB closed.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}