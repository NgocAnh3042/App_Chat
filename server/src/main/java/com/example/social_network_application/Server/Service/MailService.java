package com.example.social_network_application.Server.Service;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Dịch vụ gửi email OTP phía Server. Cho phép inject mock khi chạy test tích hợp.
 * Không ghi log thông tin tài khoản SMTP, mật khẩu hay mã OTP.
 */
@FunctionalInterface
public interface MailService {

    void sendOtpEmail(String toEmail, String otp) throws Exception;

    static MailService defaultSmtp() {
        return new SmtpMailService();
    }

    final class SmtpMailService implements MailService {
        private static final String SERVER_CONFIG_FILE = "server.properties";
        private static final String DEFAULT_SMTP_HOST = "smtp.gmail.com";
        private static final String DEFAULT_SMTP_PORT = "587";
        private static final String DEFAULT_FROM_EMAIL = "Anh1416g@gmail.com";
        private static final String DEFAULT_APP_PASSWORD = "qlmymdvgqufgzesw";

        private final String fromEmail;
        private final Session session;

        private SmtpMailService() {
            Properties fileProps = loadServerProperties();
            String host = resolve("wavetalk.mail.smtp.host", "WAVETALK_MAIL_SMTP_HOST", fileProps, "mail.smtp.host", DEFAULT_SMTP_HOST);
            String port = resolve("wavetalk.mail.smtp.port", "WAVETALK_MAIL_SMTP_PORT", fileProps, "mail.smtp.port", DEFAULT_SMTP_PORT);
            String auth = resolve("wavetalk.mail.smtp.auth", "WAVETALK_MAIL_SMTP_AUTH", fileProps, "mail.smtp.auth", "true");
            String startTls = resolve("wavetalk.mail.smtp.starttls.enable", "WAVETALK_MAIL_SMTP_STARTTLS", fileProps, "mail.smtp.starttls.enable", "true");
            String user = resolve("wavetalk.mail.smtp.username", "WAVETALK_MAIL_SMTP_USERNAME", fileProps, "mail.smtp.username", DEFAULT_FROM_EMAIL);
            String pass = resolve("wavetalk.mail.smtp.password", "WAVETALK_MAIL_SMTP_PASSWORD", fileProps, "mail.smtp.password", DEFAULT_APP_PASSWORD);

            this.fromEmail = user;
            Properties props = new Properties();
            props.put("mail.smtp.host", host);
            props.put("mail.smtp.port", port);
            props.put("mail.smtp.auth", auth);
            props.put("mail.smtp.starttls.enable", startTls);
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "15000");
            props.put("mail.smtp.writetimeout", "15000");

            this.session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(user, pass);
                }
            });
        }

        @Override
        public void sendOtpEmail(String toEmail, String otp) throws MessagingException {
            if (fromEmail == null || fromEmail.trim().isEmpty()) {
                throw new MessagingException("Chưa cấu hình email gửi OTP trên máy chủ.");
            }
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject("[WaveTalk] Mã xác nhận đặt lại mật khẩu", StandardCharsets.UTF_8.name());
            message.setText(
                    "Xin chào,\n\n"
                            + "Mã OTP xác nhận đặt lại mật khẩu tài khoản WaveTalk của bạn là: " + otp + "\n"
                            + "Mã có hiệu lực trong 5 phút. Tuyệt đối không chia sẻ mã này cho bất kỳ ai.\n\n"
                            + "Trân trọng,\nWaveTalk",
                    StandardCharsets.UTF_8.name()
            );
            Transport.send(message);
        }

        private static Properties loadServerProperties() {
            Properties props = new Properties();
            Path cfg = Path.of(SERVER_CONFIG_FILE);
            if (Files.isRegularFile(cfg)) {
                try (InputStream in = new FileInputStream(cfg.toFile())) {
                    props.load(in);
                } catch (IOException ignored) {
                }
            }
            return props;
        }

        private static String resolve(String sysKey, String envKey, Properties props, String propKey, String fallback) {
            String sys = System.getProperty(sysKey);
            if (sys != null && !sys.trim().isEmpty()) {
                return sys.trim();
            }
            String env = System.getenv(envKey);
            if (env != null && !env.trim().isEmpty()) {
                return env.trim();
            }
            String prop = props.getProperty(propKey);
            if (prop != null && !prop.trim().isEmpty()) {
                return prop.trim();
            }
            return fallback;
        }
    }
}
