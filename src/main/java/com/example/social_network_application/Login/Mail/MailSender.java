package com.example.social_network_application.Login.Mail;


import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.util.*;
import java.util.regex.*;
import java.security.SecureRandom;

public class MailSender {
    // Thông tin người gửi
    private final String fromEmail = "Anh1416g@gmail.com"; // Gmail người gửi
    private final String appPassword = "qlmymdvgqufgzesw";  // Mật khẩu ứng dụng

    // Cấu hình SMTP
    private final Properties props;
    private final Session session;

    public MailSender() {
        // Cấu hình SMTP
        props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        // Tạo phiên gửi
        session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(fromEmail, appPassword);
            }
        });
    }

    // Phương thức gửi email với email người nhận được truyền vào
    public String sendPasswordResetEmail(String toEmail) throws MessagingException {
        // Tạo mật khẩu ngẫu nhiên
        String randomPassword = generateRandomPassword(6, 8);

        // Tạo và gửi email
        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(fromEmail));   // Người gửi
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail)); // Người nhận
        message.setSubject("Mật khẩu mới của bạn");
        message.setText("Mật khẩu của bạn là: " + randomPassword + "\nĐừng chia sẻ mã này với bất kỳ ai, nếu không pay acc!");

        // Gửi email
        Transport.send(message);

        return randomPassword; // Trả về mật khẩu để sử dụng nếu cần
    }

    // Hàm tạo mật khẩu ngẫu nhiên
    public static String generateRandomPassword(int minLength, int maxLength) {
        String upperCaseLetters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        String lowerCaseLetters = "abcdefghijklmnopqrstuvwxyz";
        String digits = "0123456789";
        String specialCharacters = "!@#$%^&*()";

        // Kết hợp tất cả các loại ký tự vào một chuỗi
        String allCharacters = upperCaseLetters + lowerCaseLetters + digits + specialCharacters;

        // Tạo đối tượng Random
        SecureRandom random = new SecureRandom();

        // Chọn độ dài mật khẩu ngẫu nhiên trong phạm vi từ minLength đến maxLength
        int passwordLength = random.nextInt(maxLength - minLength + 1) + minLength;

        // Sử dụng StringBuilder để tạo mật khẩu
        StringBuilder password = new StringBuilder(passwordLength);

        // Đảm bảo mật khẩu có ít nhất 1 ký tự hoa, 1 ký tự thường, 1 chữ số và 1 ký tự đặc biệt
        password.append(upperCaseLetters.charAt(random.nextInt(upperCaseLetters.length())));
        password.append(lowerCaseLetters.charAt(random.nextInt(lowerCaseLetters.length())));
        password.append(digits.charAt(random.nextInt(digits.length())));
        password.append(specialCharacters.charAt(random.nextInt(specialCharacters.length())));

        // Tạo các ký tự còn lại ngẫu nhiên từ tất cả các loại ký tự
        for (int i = 4; i < passwordLength; i++) {
            password.append(allCharacters.charAt(random.nextInt(allCharacters.length())));
        }

        // Trộn các ký tự trong mật khẩu để đảm bảo tính ngẫu nhiên
        char[] passwordArray = password.toString().toCharArray();
        for (int i = 0; i < passwordLength; i++) {
            int j = random.nextInt(passwordLength);
            char temp = passwordArray[i];
            passwordArray[i] = passwordArray[j];
            passwordArray[j] = temp;
        }

        return new String(passwordArray);
    }
}