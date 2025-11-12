package org.example.ltm3_8_2.server;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class BankServer {
    public static void main(String[] args) {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 1099;
        String serverName = args.length > 1 ? args[1] : "BankServerA";  // Arg thứ 2: A hoặc B

        try {
            // Tạo và đăng ký ServeService
            ServerImpl serveService = new ServerImpl(serverName);
            Registry registry = LocateRegistry.createRegistry(port);
            registry.rebind(serverName, serveService);
            System.out.println(serverName + " (ServeService) chạy trên port " + port + "!");

            // Tạo và đăng ký SyncService
            SyncServiceImpl syncService = new SyncServiceImpl(serverName);
            registry.rebind(serverName + "Sync", syncService);
            System.out.println(serverName + " (SyncService) chạy trên port " + port + "!");

            // Nếu có tham số IP của server khác, thêm vào
            if (args.length > 2) {
                String otherServerIP = args[2];
                int otherServerPort = args.length > 3 ? Integer.parseInt(args[3]) : 1099;
                String otherServerName = args.length > 4 ? args[4] : 
                    ("BankServerA".equals(serverName) ? "BankServerB" : "BankServerA");
                serveService.addOtherServer(otherServerIP, otherServerPort, otherServerName);
                System.out.println("Đã thêm server khác: " + otherServerName + " tại " + otherServerIP + ":" + otherServerPort);
            }

            keepAlive();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    public static void keepAlive(){
        Thread keepAliveThread = new Thread(() -> {
            try {
                while (true) {
                    Thread.sleep(1000);
                }
            } catch (InterruptedException e) {
                System.out.println("Server đang tắt...");
                Thread.currentThread().interrupt();
            }
        }, "Server-Keep-Alive");
        keepAliveThread.setDaemon(false);
        keepAliveThread.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nĐang tắt BankServer...");
            // Dọn dẹp tài nguyên nếu cần
            System.out.println("Server đã dừng an toàn.");
        }));
    }
}
