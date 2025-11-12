package org.example.ltm3_8_2.server;

import org.example.ltm3_8_2.common.ServeService;
import org.example.ltm3_8_2.common.SyncService;
import org.example.ltm3_8_2.common.UserDTO;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ServerImpl extends UnicastRemoteObject implements ServeService {
    private BDManager dbManager;
    private String serverName;  // "BankServerA" hoặc "BankServerB"
    private List<ServerInfo> otherServers;  // Danh sách server khác để sync

    // Class để lưu thông tin server khác
    private static class ServerInfo {
        String ip;
        int port;
        String name;

        ServerInfo(String ip, int port, String name) {
            this.ip = ip;
            this.port = port;
            this.name = name;
        }
    }

    public ServerImpl(String serverName) throws RemoteException {
        super();
        this.serverName = serverName;
        this.dbManager = new BDManager();
        this.otherServers = new ArrayList<>();
        initializeOtherServers();
    }

    /**
     * Khởi tạo danh sách server khác
     * Có thể đọc từ config file hoặc hardcode
     */
    private void initializeOtherServers() {
        if ("BankServerA".equals(serverName)) {
            otherServers.add(new ServerInfo("172.20.10.3", 1099, "BankServerB"));

        } else if ("BankServerB".equals(serverName)) {
            otherServers.add(new ServerInfo("172.20.10.2", 1099, "BankServerA"));
            // Thêm server khác nếu có
        }
    }

    /**
     * Thêm server khác vào danh sách (có thể gọi từ bên ngoài)
     */
    public void addOtherServer(String ip, int port, String name) {
        otherServers.add(new ServerInfo(ip, port, name));
    }

    /**
     * Kiểm tra xem user có đang đăng nhập ở server khác không
     */
    private boolean isUserLoggedInOtherServers(String identifier) {
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null && syncService.isUserLoggedIn(identifier)) {
                    return true;
                }
            } catch (Exception e) {
                // Server khác không available, bỏ qua
                System.out.println("[SYNC] Không thể kết nối tới " + serverInfo.name + " tại " + serverInfo.ip + ":" + serverInfo.port);
            }
        }
        return false;
    }

    /**
     * Thông báo cho các server khác biết user đã đăng nhập
     */
    private void notifyOtherServersLogin(String identifier) {
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null) {
                    syncService.notifyUserLogin(identifier);
                }
            } catch (Exception e) {
                // Server khác không available, bỏ qua
                System.out.println("[SYNC] Không thể thông báo login tới " + serverInfo.name);
            }
        }
    }

    /**
     * Thông báo cho các server khác biết user đã đăng xuất
     */
    private void notifyOtherServersLogout(String identifier) {
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null) {
                    syncService.notifyUserLogout(identifier);
                }
            } catch (Exception e) {
                // Server khác không available, bỏ qua
                System.out.println("[SYNC] Không thể thông báo logout tới " + serverInfo.name);
            }
        }
    }

    /**
     * Tìm server chứa user với SDT cho trước
     * @param sdt SDT cần tìm
     * @return ServerInfo của server chứa user, hoặc null nếu không tìm thấy
     */
    private ServerInfo findServerWithUser(String sdt) {
        // Kiểm tra ở server này trước
        if (dbManager.findUserBySdt(sdt).isPresent()) {
            return null;  // User ở server này
        }

        // Tìm ở các server khác
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null && syncService.userExists(sdt)) {
                    return serverInfo;  // Tìm thấy ở server này
                }
            } catch (Exception e) {
                // Server không available, tiếp tục tìm server khác
                System.out.println("[SYNC] Không thể kết nối tới " + serverInfo.name + " để tìm user");
            }
        }
        return null;  // Không tìm thấy ở đâu cả
    }

    // ... (giữ nguyên phần đầu)

    @Override
    public UserDTO registerUser(String sdt, String email, String password) throws RemoteException {
        // Kiểm tra xem user đã tồn tại ở server này chưa
        if (dbManager.findUserBySdt(sdt).isPresent()) {
            System.out.println("[REGISTER] User với SDT " + sdt + " đã tồn tại ở server này");
            return null;
        }

        // Kiểm tra xem user đã tồn tại ở server khác chưa
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null && syncService.userExists(sdt)) {
                    System.out.println("[REGISTER] User với SDT " + sdt + " đã tồn tại ở server " + serverInfo.name);
                    return null;  // User đã tồn tại ở server khác
                }
            } catch (Exception e) {
                // Server khác không available, tiếp tục
                System.out.println("[REGISTER] Không thể kiểm tra user ở server " + serverInfo.name);
            }
        }

        // Tạo user ở server này
        UserDTO user = new UserDTO(sdt, email, password, 0.0);
        if (!dbManager.registerUser(user)) {
            return null;
        }

        // Lấy password đã hash để gửi đến server khác
        String hashedPassword = dbManager.getHashedPassword(sdt);
        if (hashedPassword == null) {
            hashedPassword = password;  // Fallback nếu không lấy được
        }

        // Gửi thông tin đến tất cả server khác để đồng bộ
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null) {
                    syncService.registerUserFromOtherServer(sdt, email, hashedPassword);
                    System.out.println("[REGISTER] Đã đồng bộ user " + sdt + " tới server " + serverInfo.name);
                }
            } catch (Exception e) {
                System.out.println("[REGISTER] Không thể đồng bộ user tới server " + serverInfo.name + ": " + e.getMessage());
                // Tiếp tục với các server khác, không fail register
            }
        }

        return user;
    }


    @Override
    public UserDTO loginUser(String identifier, String password) throws RemoteException {
        // Kiểm tra xem user có đang đăng nhập ở server khác không
        if (isUserLoggedInOtherServers(identifier)) {
            System.out.println("[LOGIN] User " + identifier + " đang đăng nhập ở server khác!");
            throw new RemoteException("User đang đăng nhập ở server khác. Vui lòng đăng xuất trước!");
        }

        // Kiểm tra login ở server này
        Optional<UserDTO> optUser = dbManager.loginUser(identifier, password);
        if (optUser.isPresent()) {
            // Thông báo cho các server khác biết user đã đăng nhập
            notifyOtherServersLogin(identifier);
            return optUser.get();
        }
        return null;
    }

    @Override
    public boolean logoutUser(String identifier) throws RemoteException {
        Optional<UserDTO> optUser = dbManager.findUserByIdentifier(identifier);
        if (optUser.isPresent()) {
            boolean result = dbManager.logoutUser(optUser.get().getId());
            if (result) {
                // Thông báo cho các server khác biết user đã đăng xuất
                notifyOtherServersLogout(identifier);
            }
            return result;
        }
        return false;
    }

    @Override
    public boolean deposit(String sdt, double amount) throws RemoteException {
        // BDManager.deposit đã nhận sdt, không cần tìm user trước
        return dbManager.deposit(sdt, amount);
    }

    @Override
    public boolean withdraw(String sdt, double amount) throws RemoteException {
        // Kiểm tra user có ở server này không
        Optional<UserDTO> user = dbManager.findUserBySdt(sdt);
        if (!user.isPresent()) {
            return false;
        }

        // Rút tiền ở server này
        if (!dbManager.withdraw(sdt, amount)) {
            return false;
        }

        // Đồng bộ với server khác nếu user có tài khoản ở đó
        for (ServerInfo serverInfo : otherServers) {
            try {
                Registry registry = LocateRegistry.getRegistry(serverInfo.ip, serverInfo.port);
                SyncService syncService = (SyncService) registry.lookup(serverInfo.name + "Sync");
                if (syncService != null && syncService.userExists(sdt)) {
                    // User có tài khoản ở server khác, đồng bộ balance
                    syncService.syncWithdraw(sdt, amount);
                    System.out.println("[WITHDRAW] Đã đồng bộ withdraw của " + sdt + " tới server " + serverInfo.name);
                }
            } catch (Exception e) {
                System.out.println("[WITHDRAW] Không thể đồng bộ withdraw tới server " + serverInfo.name + ": " + e.getMessage());
                // Tiếp tục, không fail withdraw
            }
        }

        return true;
    }

    @Override
    public boolean transfer(String fromSdt, String toSdt, double amount) throws RemoteException {
        if (amount <= 0) {
            return false;
        }

        // Kiểm tra người gửi có tồn tại và có đủ tiền không
        Optional<UserDTO> fromUser = dbManager.findUserBySdt(fromSdt);
        if (!fromUser.isPresent()) {
            return false;
        }
        if (fromUser.get().getBalance() < amount) {
            return false;
        }

        // Kiểm tra người nhận có ở server này không
        Optional<UserDTO> toUser = dbManager.findUserBySdt(toSdt);
        if (toUser.isPresent()) {
            // Người nhận ở server này, chuyển tiền bình thường
            return dbManager.transfer(fromSdt, toSdt, amount);
        }

        // Người nhận không ở server này, tìm ở server khác
        ServerInfo targetServer = findServerWithUser(toSdt);
        if (targetServer == null) {
            // Không tìm thấy người nhận ở đâu cả
            System.out.println("[TRANSFER] Không tìm thấy người nhận với SDT: " + toSdt);
            return false;
        }

        // Tìm thấy người nhận ở server khác
        // Trừ tiền từ người gửi trước
        if (!dbManager.withdraw(fromSdt, amount)) {
            return false;
        }

        try {
            // Gửi thông báo cho server đích để cập nhật balance
            Registry registry = LocateRegistry.getRegistry(targetServer.ip, targetServer.port);
            SyncService syncService = (SyncService) registry.lookup(targetServer.name + "Sync");
            if (syncService != null) {
                boolean success = syncService.receiveTransfer(toSdt, amount);
                if (!success) {
                    // Rollback nếu fail
                    dbManager.deposit(fromSdt, amount);
                    System.out.println("[TRANSFER] Không thể cập nhật balance ở server đích, đã rollback");
                    return false;
                }
                System.out.println("[TRANSFER] Đã chuyển " + amount + " VND từ " + fromSdt + " (server " + serverName + ") sang " + toSdt + " (server " + targetServer.name + ")");
                return true;
            } else {
                // Rollback
                dbManager.deposit(fromSdt, amount);
                return false;
            }
        } catch (Exception e) {
            e.printStackTrace();
            // Rollback
            dbManager.deposit(fromSdt, amount);
            System.out.println("[TRANSFER] Lỗi khi gửi transfer tới server khác: " + e.getMessage());
            return false;
        }
    }

    @Override
    public boolean crossServerTransfer(String fromSdt, String toServerIP, String toSdt, double amount) throws RemoteException {
        // Trừ tiền từ user local trước
        if (!withdraw(fromSdt, amount)) {
            return false;
        }

        try {
            // Lookup server đích qua IP
            Registry remoteRegistry = LocateRegistry.getRegistry(toServerIP, 1099);
            
            // Tự động detect server name bằng cách thử cả hai
            ServeService remoteService = null;
            String[] serverNames = {"BankServerA", "BankServerB"};
            for (String name : serverNames) {
                try {
                    remoteService = (ServeService) remoteRegistry.lookup(name);
                    // Kiểm tra xem có phải server khác không (không phải server hiện tại)
                    if (remoteService != null && !name.equals(serverName)) {
                        break;
                    }
                } catch (Exception e) {
                    // Thử server name tiếp theo
                }
            }
            
            if (remoteService == null) {
                throw new RemoteException("Không tìm thấy server đích tại " + toServerIP);
            }
            
            // Gọi deposit trên server đích
            boolean success = remoteService.deposit(toSdt, amount);
            if (!success) {
                // Rollback nếu fail
                deposit(fromSdt, amount);
            }
            return success;
        } catch (Exception e) {
            e.printStackTrace();
            // Rollback
            deposit(fromSdt, amount);
            return false;
        }
    }

    @Override
    public double getBalance(String sdt) throws RemoteException {
        Optional<UserDTO> optUser = dbManager.findUserBySdt(sdt);
        return optUser.map(UserDTO::getBalance).orElse(0.0);
    }
}