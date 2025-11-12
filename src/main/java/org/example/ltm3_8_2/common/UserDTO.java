package org.example.ltm3_8_2.common;

import java.io.Serializable;

public class UserDTO implements Serializable {
    private int id;
    private String email;
    private String sdt;
    private String password;
    private double balance;
    private boolean isLoggedIn;

    // Constructors
    public UserDTO() {}

    public UserDTO(String sdt, String email, String password, double balance) {
        this.sdt = sdt;
        this.email = email;
        this.password = password;
        this.balance = balance;
        this.isLoggedIn = false;
    }

    // Getters/Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getSdt() { return sdt; }
    public void setSdt(String sdt) { this.sdt = sdt; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public double getBalance() { return balance; }
    public void setBalance(double balance) { this.balance = balance; }

    public boolean isLoggedIn() { return isLoggedIn; }
    public void setLoggedIn(boolean loggedIn) { this.isLoggedIn = loggedIn; }
}