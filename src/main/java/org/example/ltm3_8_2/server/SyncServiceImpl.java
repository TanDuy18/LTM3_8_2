package org.example.ltm3_8_2.server;

import org.example.ltm3_8_2.common.SyncService;
import org.example.ltm3_8_2.common.UserDTO;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Optional;

/**
 * Implementation của SyncService để đồng bộ giữa các server
 */
public class SyncServiceImpl extends UnicastRemoteObject implements SyncService {
    private BDManager dbManager;
    private String serverName;

    public SyncServiceImpl(String serverName) throws RemoteException {
        super();
        this.serverName = serverName;
        this.dbManager = new BDManager();
    }

    @Override
    public boolean isUserLoggedIn(String identifier) throws RemoteException {
        // Kiểm tra xem user có đang đăng nhập ở server này không
        return dbManager.findUserByIdentifier(identifier)
                .map(UserDTO::isLoggedIn)
                .orElse(false);
    }

    @Override
    public void notifyUserLogin(String identifier) throws RemoteException {
        // Server khác thông báo user đã login
        // Có thể log hoặc xử lý thêm nếu cần
        System.out.println("[SYNC] User " + identifier + " đã đăng nhập ở server khác");
    }

    @Override
    public void notifyUserLogout(String identifier) throws RemoteException {
        // Server khác thông báo user đã logout
        System.out.println("[SYNC] User " + identifier + " đã đăng xuất ở server khác");
    }

    @Override
    public String getServerName() throws RemoteException {
        return serverName;
    }

    @Override
    public boolean userExists(String sdt) throws RemoteException {
        return dbManager.findUserBySdt(sdt).isPresent();
    }

    @Override
    public boolean receiveTransfer(String toSdt, double amount) throws RemoteException {
        // Cập nhật balance cho người nhận
        return dbManager.deposit(toSdt, amount);
    }

    @Override
    public boolean registerUserFromOtherServer(String sdt, String email, String password) throws RemoteException {
        // Đăng ký user từ server khác (password đã được hash ở server gửi)
        // Kiểm tra xem user đã tồn tại chưa
        if (dbManager.findUserBySdt(sdt).isPresent()) {
            System.out.println("[SYNC] User " + sdt + " đã tồn tại, bỏ qua đăng ký");
            return true;  // Đã tồn tại, coi như thành công
        }
        boolean success = dbManager.registerUserWithHashedPassword(email, sdt, password);
        if (success) {
            System.out.println("[SYNC] Đã đăng ký user " + sdt + " từ server khác");
        }
        return success;
    }

    @Override
    public boolean syncWithdraw(String sdt, double amount) throws RemoteException {
        // Đồng bộ balance khi withdraw từ server khác
        Optional<UserDTO> optUser = dbManager.findUserBySdt(sdt);
        if (optUser.isPresent()) {
            // Kiểm tra balance hiện tại
            double currentBalance = optUser.get().getBalance();
            if (currentBalance >= amount) {
                return dbManager.withdraw(sdt, amount);
            }
        }
        return false;
    }
}

