package common.ejb;

import jakarta.annotation.Resource;
import jakarta.ejb.Asynchronous;
import jakarta.ejb.Stateless;
import jakarta.mail.*;
import jakarta.mail.internet.*;

import java.util.logging.Logger;

@Stateless
public class EmailSessionBean {

    private static final Logger LOGGER =
            Logger.getLogger(EmailSessionBean.class.getName());

    @Resource(lookup = "java:jboss/mail/Default")
    private Session defaultSession;

    @Asynchronous
    public void sendTextEmail(String mailToAddresses,
                              String mailSubject,
                              String mailBody) {
        try {
            Message mailMessage = new MimeMessage(defaultSession);

            mailMessage.setRecipients(
                    Message.RecipientType.TO,
                    InternetAddress.parse(mailToAddresses)
            );

            mailMessage.setSubject(mailSubject);
            mailMessage.setText(mailBody);

            Transport.send(mailMessage);

            LOGGER.info(String.format(
                    "Text email sent successfully to %s",
                    mailToAddresses
            ));

        } catch (MessagingException e) {
            LOGGER.severe(String.format(
                    "Failed to send text mail to %s: %s",
                    mailToAddresses,
                    e.getMessage()
            ));
        }
    }

    @Asynchronous
    public void sendHtmlEmail(String mailToAddresses,
                              String mailSubject,
                              String mailBody) {
        try {
            Message mailMessage = new MimeMessage(defaultSession);

            mailMessage.setRecipients(
                    Message.RecipientType.TO,
                    InternetAddress.parse(mailToAddresses)
            );

            mailMessage.setSubject(mailSubject);

            Multipart multipart = new MimeMultipart();

            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(mailBody, "text/html; charset=UTF-8");

            multipart.addBodyPart(htmlPart);
            mailMessage.setContent(multipart);

            Transport.send(mailMessage);

            LOGGER.info(String.format(
                    "HTML email sent successfully to %s",
                    mailToAddresses
            ));

        } catch (MessagingException e) {
            LOGGER.severe(String.format(
                    "Failed to send HTML mail to %s: %s",
                    mailToAddresses,
                    e.getMessage()
            ));
        }
    }
}