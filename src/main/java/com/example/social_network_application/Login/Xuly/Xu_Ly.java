package com.example.social_network_application.Login.Xuly;

import javax.swing.*;

public class Xu_Ly {
    public static void kiem_Tra(String userName,String email,String password,String confirmPassword){

        if (userName.isEmpty()||email.isEmpty()||password.isEmpty()||confirmPassword.isEmpty()){
            JOptionPane.showInputDialog(null,"Dữ liệu nhập vào không được để trống");
            return;
        }
        // Kiểm tra mật khẩu
        if (password.length() < 6) {
            JOptionPane.showMessageDialog(null, "Mật khẩu phải có ít nhất 6 ký tự.");
            return;
        }
        if (!password.matches(".*[A-Z].*")) {
            JOptionPane.showMessageDialog(null, "Mật khẩu phải có ít nhất 1 ký tự hoa.");
            return;
        }
        if (!password.matches(".*[!@#$%^&*()].*")) {
            JOptionPane.showMessageDialog(null, "Mật khẩu phải có ít nhất 1 ký tự đặc biệt.");
            return;
        }
        if (!password.matches(".*[0-9].*")) {
            JOptionPane.showMessageDialog(null, "Mật khẩu phải có ít nhất 1 chữ số.");
            return;
        }
    }
}
