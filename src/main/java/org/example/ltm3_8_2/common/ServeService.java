package org.example.ltm3_8_2.common;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface ServeService extends Remote {
    // Auth
    UserDTO registerUser(String sdt, String email, String password) throws RemoteException;
    UserDTO loginUser(String identifier, String password) throws RemoteException;  // identifier = email hoặc sdt
    boolean logoutUser(String identifier) throws RemoteException;  // identifier = email hoặc sdt

    // Transactions
    boolean deposit(String sdt, double amount) throws RemoteException;
    boolean withdraw(String sdt, double amount) throws RemoteException;
    boolean transfer(String fromSdt, String toSdt, double amount) throws RemoteException;  // Trong cùng server

    // Cross-server transfer (gọi từ server này sang server kia)
    boolean crossServerTransfer(String fromSdt, String toServerIP, String toSdt, double amount) throws RemoteException;

    // Get balance
    double getBalance(String sdt) throws RemoteException;
}