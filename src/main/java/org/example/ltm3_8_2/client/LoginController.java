package org.example.ltm3_8_2.client;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.AnchorPane;
import org.example.ltm3_8_2.common.ServeService;
import org.example.ltm3_8_2.common.UserDTO;

import java.net.URL;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.ResourceBundle;

public class LoginController implements Initializable {

    @FXML private AnchorPane DK_Pane;
    @FXML private AnchorPane DN_Pane;
    @FXML private Button LoginBtn;
    @FXML private Button dkBtn0;
    @FXML private Button dkBtn1;
    @FXML private Button dnBtn0;
    @FXML private TextField emailField0;
    @FXML private TextField inforField1;
    @FXML private PasswordField passField0;
    @FXML private PasswordField passField1;
    @FXML private TextField sdtField0;

    // Các elements mới cho giao dịch
    @FXML private ComboBox<String> serverSelector;
    @FXML private Button depositBtn;
    @FXML private Button withdrawBtn;
    @FXML private Button transferBtn;
    @FXML private Button logoutBtn;
    @FXML private TextField amountField;
    @FXML private TextField toSdtField;
    @FXML private Label balanceLabel;
    @FXML private javafx.scene.layout.VBox transactionVBox;
    @FXML private javafx.scene.layout.VBox loginFormVBox;

    private ServeService serveService;
    private UserDTO currentUser;
    private String selectedServerIP = "localhost";
    private String selectedServerName = "BankServerA";

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        DK_Pane.setVisible(true);
        DN_Pane.setVisible(true);  // DN_Pane luôn visible, chỉ ẩn/hiện loginFormVBox và transactionVBox

        // Setup server selector
        serverSelector.setItems(FXCollections.observableArrayList(
                "localhost (Server A)", "192.168.1.100 (Server B)" // Thay IP thực tế
        ));
        serverSelector.setValue("localhost (Server A)");
        serverSelector.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(oldVal)) {  // Chỉ trigger nếu thay đổi thực
                if (newVal.contains("localhost")) {
                    selectedServerIP = "localhost";
                    selectedServerName = "BankServerA";
                } else {
                    selectedServerIP = "192.168.1.100"; // Thay IP
                    selectedServerName = "BankServerB";
                }
                // Không connect ngay, chỉ update config. Connect khi cần (trước login/register)
            }
        });

        // Switch panes
        dkBtn1.setOnAction(event -> switchToRegister());
        dnBtn0.setOnAction(event -> switchToLogin());

        // Clear fields
        switchToRegister(); // Default to register? Or login. Adjust as needed

        // Ẩn giao dịch ban đầu
        showBankFeatures(false);
    }

    // Method connect được gọi thủ công trước khi thực hiện hành động (login/register/deposit/etc.)
    private boolean connectIfNeeded() {
        if (serveService != null) {
            return true;  // Đã connect rồi
        }
        
        try {
            Registry registry = LocateRegistry.getRegistry(selectedServerIP, 1099);
            serveService = (ServeService) registry.lookup(selectedServerName);
            System.out.println("Kết nối thành công tới " + selectedServerName + " tại " + selectedServerIP);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi kết nối server: " + e.getMessage() + ". Kiểm tra server có chạy không!");
            serveService = null;  // Reset nếu fail
            return false;
        }
    }

    @FXML
    private void switchToRegister() {
        DN_Pane.setVisible(false);
        DK_Pane.setVisible(true);
        inforField1.clear();
        passField1.clear();
    }

    @FXML
    private void switchToLogin() {
        DN_Pane.setVisible(true);
        DK_Pane.setVisible(false);
        // Đảm bảo form đăng nhập hiển thị và transaction ẩn
        if (loginFormVBox != null) {
            loginFormVBox.setVisible(true);
        }
        if (transactionVBox != null) {
            transactionVBox.setVisible(false);
        }
        balanceLabel.setVisible(false);
        sdtField0.clear();
        passField0.clear();
        emailField0.clear();
    }

    // ... (giữ nguyên phần đầu, chỉ sửa handleLogin và handleRegister)

    @FXML
    private void handleLogin() {
        if (!connectIfNeeded()) {
            return;  // Đã hiển thị lỗi trong connectIfNeeded
        }

        String identifier = inforField1.getText().trim(); // Email hoặc SDT
        String password = passField1.getText().trim();
        if (identifier.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Vui lòng nhập đầy đủ thông tin!");
            return;
        }
        try {
            currentUser = serveService.loginUser(identifier, password);  // Đã hỗ trợ email/sdt
            if (currentUser != null) {
                showAlert(Alert.AlertType.INFORMATION, "Đăng nhập thành công! Balance: " + currentUser.getBalance() + " VND");
                // Ẩn form đăng nhập và hiện trang thao tác
                if (loginFormVBox != null) {
                    loginFormVBox.setVisible(false);
                }
                showBankFeatures(true);
                updateBalanceLabel();
                inforField1.clear();  // Clear sau success
                passField1.clear();
            } else {
                showAlert(Alert.AlertType.ERROR, "Sai thông tin đăng nhập!");
                passField1.clear();  // Clear pass nếu fail
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi: " + e.getMessage());
            passField1.clear();
        }
    }

    @FXML
    private void handleRegister() {
        if (!connectIfNeeded()) {
            return;  // Đã hiển thị lỗi trong connectIfNeeded
        }

        String email = emailField0.getText().trim();
        String sdt = sdtField0.getText().trim();
        String password = passField0.getText().trim();
        if (sdt.isEmpty() || password.isEmpty() || email.isEmpty()) {  // Bắt buộc email
            showAlert(Alert.AlertType.WARNING, "Vui lòng nhập đầy đủ Email, SDT và mật khẩu!");
            return;
        }
        try {
            UserDTO newUser = serveService.registerUser(sdt, email, password);
            if (newUser != null) {
                showAlert(Alert.AlertType.INFORMATION, "Đăng ký thành công! Vui lòng đăng nhập.");
                switchToLogin();
                emailField0.clear();
                sdtField0.clear();
                passField0.clear();
            } else {
                showAlert(Alert.AlertType.ERROR, "SDT đã tồn tại hoặc lỗi đăng ký!");
                passField0.clear();
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi: " + e.getMessage());
            passField0.clear();
        }
    }




    @FXML
    private void handleDeposit() {
        if (!connectIfNeeded() || currentUser == null) {
            if (currentUser == null) {
                showAlert(Alert.AlertType.ERROR, "Chưa đăng nhập!");
            }
            return;
        }
        handleTransaction("deposit");
    }

    @FXML
    private void handleWithdraw() {
        if (!connectIfNeeded() || currentUser == null) {
            if (currentUser == null) {
                showAlert(Alert.AlertType.ERROR, "Chưa đăng nhập!");
            }
            return;
        }
        handleTransaction("withdraw");
    }

    @FXML
    private void handleTransfer() {
        if (!connectIfNeeded() || currentUser == null) {
            if (currentUser == null) {
                showAlert(Alert.AlertType.ERROR, "Chưa đăng nhập!");
            }
            return;
        }

        // Chỉ cần nhập SDT, server sẽ tự động tìm người nhận ở server nào
        handleTransaction("transfer");
    }

    private void handleTransaction(String type) {
        String amountStr = amountField.getText().trim();
        if (amountStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Nhập số tiền!");
            return;
        }
        try {
            double amount = Double.parseDouble(amountStr);
            boolean success = false;
            String toSdt = (type.equals("transfer")) ? toSdtField.getText().trim() : null;
            switch (type) {
                case "deposit":
                    success = serveService.deposit(currentUser.getSdt(), amount);
                    break;
                case "withdraw":
                    success = serveService.withdraw(currentUser.getSdt(), amount);
                    break;
                case "transfer":
                    if (toSdt == null || toSdt.isEmpty()) {
                        showAlert(Alert.AlertType.WARNING, "Nhập SDT người nhận!");
                        return;
                    }
                    success = serveService.transfer(currentUser.getSdt(), toSdt, amount);
                    break;
            }
            if (success) {
                showAlert(Alert.AlertType.INFORMATION, type + " thành công!");
                updateBalanceLabel();
                amountField.clear();
                if (type.equals("transfer")) toSdtField.clear();
            } else {
                showAlert(Alert.AlertType.ERROR, type + " thất bại! (Số dư không đủ?)");
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Số tiền không hợp lệ!");
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi: " + e.getMessage());
        }
    }

    private void handleCrossTransfer(String toIP, String toSdt) {
        String amountStr = amountField.getText().trim();
        if (amountStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Nhập số tiền!");
            return;
        }
        try {
            double amount = Double.parseDouble(amountStr);
            boolean success = serveService.crossServerTransfer(currentUser.getSdt(), toIP, toSdt, amount);
            if (success) {
                showAlert(Alert.AlertType.INFORMATION, "Chuyển cross-server thành công!");
                updateBalanceLabel();
            } else {
                showAlert(Alert.AlertType.ERROR, "Chuyển cross-server thất bại!");
            }
            amountField.clear();
            toSdtField.clear();
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Số tiền không hợp lệ!");
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi: " + e.getMessage());
        }
    }

    @FXML
    private void handleLogout() {
        try {
            if (currentUser != null && serveService != null) {
                serveService.logoutUser(currentUser.getSdt());
            }
            showAlert(Alert.AlertType.INFORMATION, "Đăng xuất thành công!");
            // Ẩn trang thao tác và hiện lại form đăng nhập
            showBankFeatures(false);
            if (loginFormVBox != null) {
                loginFormVBox.setVisible(true);
            }
            currentUser = null;
            inforField1.clear();
            passField1.clear();
            switchToLogin();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi đăng xuất: " + e.getMessage());
        }
    }

    private void showBankFeatures(boolean visible) {
        if (transactionVBox != null) {
            transactionVBox.setVisible(visible);
        }
        balanceLabel.setVisible(visible);
    }

    private void updateBalanceLabel() {
        if (currentUser != null && serveService != null) {
            // Cập nhật balance async để tránh block
            Task<Double> balanceTask = new Task<>() {
                @Override
                protected Double call() throws Exception {
                    return serveService.getBalance(currentUser.getSdt());
                }
            };
            balanceTask.setOnSucceeded(event -> {
                double balance = balanceTask.getValue();
                balanceLabel.setText("Balance: " + balance + " VND");
            });
            balanceTask.setOnFailed(event -> {
                balanceLabel.setText("Balance: Lỗi tải");
            });
            new Thread(balanceTask).start();
        }
    }

    private void showAlert(Alert.AlertType type, String message) {
        // Chạy alert trên UI thread nếu cần, nhưng đã là UI rồi
        Alert alert = new Alert(type);
        alert.setTitle("Thông báo");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}