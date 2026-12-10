package com.example.social_network_application.Server.Service;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.Properties;

/**
 * Dịch vụ gửi email OTP phía Server. Cho phép inject mock khi chạy test tích hợp.
 */
@FunctionalInterface
public interface MailService {

    void sendOtpEmail(String toEmail, String otp) throws Exception;

    static MailService defaultSmtp() {
        return new SmtpMailService();
    }

    final class SmtpMailService implements MailService {
        private static final String FROM_EMAIL = "Anh1416g@gmail.com";
        private static final String APP_PASSWORD = "qlmymdvgqufgzesw";

        private final Session session;

        private SmtpMailService() {
            Properties props = new Properties();
            props.put("mail.smtp.host", "smtp.gmail.com");
            props.put("mail.smtp.port", "587");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");

            this.session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(FROM_EMAIL, APP_PASSWORD);
                }
            });
        }

        @Override
        public void sendOtpEmail(String toEmail, String otp) throws MessagingException {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(FROM_EMAIL));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject("Mật khẩu mới của bạn");
            message.setText("Mật khẩu của bạn là: " + otp + "\nĐừng chia sẻ mã này với bất kỳ ai, nếu không pay acc!");
            Transport.send(message);
        }
    }
}
