package ai.jabrig.core.connector;

import jakarta.mail.Authenticator;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.List;
import java.util.Properties;

public final class EmailConnector implements Connector {

    private final String smtpHost;
    private final int smtpPort;
    private final String imapHost;
    private final int imapPort;
    private final String user;
    private final String password;

    public EmailConnector(String smtpHost, int smtpPort, String imapHost, int imapPort,
                          String user, String password) {
        this.smtpHost = smtpHost == null ? "" : smtpHost.trim();
        this.smtpPort = smtpPort;
        this.imapHost = imapHost == null ? "" : imapHost.trim();
        this.imapPort = imapPort;
        this.user = user == null ? "" : user.trim();
        this.password = password == null ? "" : password;
    }

    public static EmailConnector fromEnvironment() {
        return new EmailConnector(
                System.getenv("JABRIG_SMTP_HOST"), port("JABRIG_SMTP_PORT", 587),
                System.getenv("JABRIG_IMAP_HOST"), port("JABRIG_IMAP_PORT", 993),
                System.getenv("JABRIG_MAIL_USER"), System.getenv("JABRIG_MAIL_PASSWORD"));
    }

    private static int port(String name, int fallback) {
        String raw = System.getenv(name);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public String id() {
        return "email";
    }

    @Override
    public boolean isConfigured() {
        return !smtpHost.isEmpty() && !imapHost.isEmpty() && !user.isEmpty()
                && !password.isEmpty() && smtpPort > 0 && imapPort > 0;
    }

    @Override
    public ConnectorResult send(String target, String text, List<String> photoPaths) {
        if (!isConfigured()) {
            return new ConnectorResult(false, "Email belum dikonfigurasi. Set JABRIG_SMTP_* dan JABRIG_MAIL_*.");
        }
        try {
            Properties props = smtpProperties();
            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(user, password);
                }
            });
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(user));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(target));
            message.setSubject("Jabrig AI");
            message.setText(text == null ? "" : text);
            Transport.send(message);
            return new ConnectorResult(true, "Email: pesan terkirim ke " + target);
        } catch (Exception e) {
            return new ConnectorResult(false, "Email gagal mengirim: " + e.getMessage());
        }
    }

    @Override
    public ConnectorResult receive() {
        if (!isConfigured()) {
            return new ConnectorResult(false, "Email belum dikonfigurasi. Set JABRIG_IMAP_* dan JABRIG_MAIL_*.");
        }
        try {
            Properties props = new Properties();
            props.put("mail.store.protocol", "imaps");
            props.put("mail.imap.host", imapHost);
            props.put("mail.imap.port", String.valueOf(imapPort));
            props.put("mail.imap.ssl.enable", "true");
            Session session = Session.getInstance(props);
            try (Store store = session.getStore("imaps")) {
                store.connect(imapHost, imapPort, user, password);
                try (Folder inbox = store.getFolder("INBOX")) {
                    inbox.open(Folder.READ_ONLY);
                    int count = inbox.getMessageCount();
                    String subject = count > 0 ? inbox.getMessage(count).getSubject() : "(kosong)";
                    return new ConnectorResult(true, "Email: " + count + " pesan, terbaru: " + subject);
                }
            }
        } catch (Exception e) {
            return new ConnectorResult(false, "Email gagal membaca: " + e.getMessage());
        }
    }

    private Properties smtpProperties() {
        Properties props = new Properties();
        props.put("mail.smtp.host", smtpHost);
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        return props;
    }
}
