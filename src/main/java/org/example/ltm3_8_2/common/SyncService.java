package org.example.ltm3_8_2.common;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Service để đồng bộ giữa các server
 * Kiểm tra và thông báo trạng thái login của user
 */
public interface SyncService extends Remote {
    /**
     * Kiểm tra xem user có đang đăng nhập ở server khác không
     * @param identifier Email hoặc SDT
     * @return true nếu user đang đăng nhập ở server này
     * @throws RemoteException
     */
    boolean isUserLoggedIn(String identifier) throws RemoteException;

    /**
     * Thông báo cho server khác biết user đã đăng nhập
     * @param identifier Email hoặc SDT
     * @throws RemoteException
     */
    void notifyUserLogin(String identifier) throws RemoteException;

    /**
     * Thông báo cho server khác biết user đã đăng xuất
     * @param identifier Email hoặc SDT
     * @throws RemoteException
     */
    void notifyUserLogout(String identifier) throws RemoteException;

    /**
     * Lấy tên server này
     * @return Tên server (BankServerA hoặc BankServerB)
     * @throws RemoteException
     */
    String getServerName() throws RemoteException;

    /**
     * Kiểm tra xem user có tồn tại ở server này không
     * @param sdt Số điện thoại của user
     * @return true nếu user tồn tại
     * @throws RemoteException
     */
    boolean userExists(String sdt) throws RemoteException;

    /**
     * Nhận thông báo chuyển tiền từ server khác và cập nhật balance
     * @param toSdt SDT người nhận
     * @param amount Số tiền
     * @return true nếu thành công
     * @throws RemoteException
     */
    boolean receiveTransfer(String toSdt, double amount) throws RemoteException;

    /**
     * Đăng ký user từ server khác (đồng bộ database)
     * @param sdt Số điện thoại
     * @param email Email
     * @param password Mật khẩu (đã hash)
     * @return true nếu thành công
     * @throws RemoteException
     */
    boolean registerUserFromOtherServer(String sdt, String email, String password) throws RemoteException;

    /**
     * Đồng bộ balance khi withdraw từ server khác
     * @param sdt SDT của user
     * @param amount Số tiền đã rút
     * @return true nếu thành công
     * @throws RemoteException
     */
    boolean syncWithdraw(String sdt, double amount) throws RemoteException;
}
