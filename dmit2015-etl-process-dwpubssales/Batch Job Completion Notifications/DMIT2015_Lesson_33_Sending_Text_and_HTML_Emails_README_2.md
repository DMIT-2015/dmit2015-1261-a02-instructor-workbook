# DMIT2015 — Lesson 33: Enterprise Beans, Jakarta Mail and Batch Job Completion Notifications

## README 2 — Sending Text and HTML Emails

## 1. Introduction

In README 1, we configured the WildFly mail subsystem to connect to an SMTP server.

In this exercise, we will implement a reusable Enterprise Bean for sending plain text and HTML emails using Jakarta Mail.

Continue using the existing project:

`dmit2015-etl-process-dwpubssales`

We will test the email functionality independently before integrating it with our Jakarta Batch ETL process in README 3.

## 2. Introduction to Enterprise Beans

Jakarta Enterprise Beans provide server-side components for implementing business logic in Jakarta EE applications.

A stateless session bean does not maintain client-specific conversational state between method calls.

We will implement a stateless session bean that provides reusable email-sending functionality.

### Annotations Used in This Exercise

| Annotation | Purpose |
|---|---|
| `@Stateless` | Declares a stateless session bean. |
| `@Resource` | Injects the configured WildFly mail session. |
| `@Asynchronous` | Allows email-sending methods to execute asynchronously. |
| `@Inject` | Injects the email bean into another managed component. |

### Application Architecture

```text
HTTP Request
      |
      v
MailResource
      |
      v
EmailSessionBean
      |
      v
WildFly Mail Session
      |
      v
SMTP Server
      |
      v
Recipient's Email Inbox
```

The same `EmailSessionBean` will later be reused by our batch job listener.

## 3. Implement the Email Session Bean

### Step 3.1 — Create the EmailSessionBean Class

In IntelliJ IDEA:

1. Right-click `src/main/java`.
2. Select **New → Package**.
3. Enter `common.ejb`.
4. Right-click the `common.ejb` package.
5. Select **New → Java Class**.
6. Enter `EmailSessionBean`.

File location:

`src/main/java/common/ejb/EmailSessionBean.java`

Replace the generated class with the following code:

```java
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
```

### Step 3.2 — Understanding the EmailSessionBean

The bean provides two reusable methods:

| Method | Purpose |
|---|---|
| `sendTextEmail()` | Sends a plain text email. |
| `sendHtmlEmail()` | Sends an HTML-formatted email. |

Both methods accept three parameters:

- `mailToAddresses` — Recipient email address.
- `mailSubject` — Email subject.
- `mailBody` — Email content.

The following annotation injects the mail session configured in README 1:

```java
@Resource(lookup = "java:jboss/mail/Default")
private Session defaultSession;
```

Plain text emails use:

```java
mailMessage.setText(mailBody);
```

HTML emails use:

```java
htmlPart.setContent(mailBody, "text/html; charset=UTF-8");
```

Both methods submit the email to the configured mail server using:

```java
Transport.send(mailMessage);
```

The `@Asynchronous` annotation allows the caller to continue without waiting for the email-sending operation to finish.

Successful submissions and email-sending errors are recorded in the WildFly console.

## 4. Implement the Mail REST Resource

We will create a REST resource to test both email methods before integrating them with Jakarta Batch.

### Step 4.1 — Create the MailResource Class

In IntelliJ IDEA:

1. Right-click `src/main/java`.
2. Select **New → Package**.
3. Enter `common.resource`.
4. Right-click the `common.resource` package.
5. Select **New → Java Class**.
6. Enter `MailResource`.

File location:

`src/main/java/common/resource/MailResource.java`

Replace the generated class with the following code:

```java
package common.resource;

import common.ejb.EmailSessionBean;

import jakarta.inject.Inject;
import jakarta.json.JsonObject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;

@Path("mail")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class MailResource {

    @Inject
    private EmailSessionBean mailBean;

    @POST
    public Response sendMail(JsonObject mailJsonObject,
                             @Context UriInfo uriInfo) {
        try {
            mailBean.sendTextEmail(
                    mailJsonObject.getString("mailToAddresses"),
                    mailJsonObject.getString("mailSubject"),
                    mailJsonObject.getString("mailText")
            );

            URI location = uriInfo.getAbsolutePathBuilder()
                    .build();

            return Response.created(location).build();

        } catch (Exception ex) {
            return Response.serverError()
                    .entity(ex.getMessage())
                    .build();
        }
    }

    @POST
    @Path("html")
    public Response sendHtmlMail(JsonObject mailJsonObject,
                                 @Context UriInfo uriInfo) {
        try {
            mailBean.sendHtmlEmail(
                    mailJsonObject.getString("mailToAddresses"),
                    mailJsonObject.getString("mailSubject"),
                    mailJsonObject.getString("mailText")
            );

            URI location = uriInfo.getAbsolutePathBuilder()
                    .build();

            return Response.created(location).build();

        } catch (Exception ex) {
            return Response.serverError()
                    .entity(ex.getMessage())
                    .build();
        }
    }
}
```

### Step 4.2 — Understanding the REST Endpoints

Our existing `HelloApplication.java` already configures the REST application path:

```java
@ApplicationPath("/restapi")
```

No changes are required.

The new REST resource provides two endpoints:

| HTTP Method | Endpoint | Purpose |
|---|---|---|
| POST | `/restapi/mail` | Send a plain text email. |
| POST | `/restapi/mail/html` | Send an HTML email. |

Both endpoints accept a JSON request containing the recipient address, subject and email content.

These endpoints are intended for local classroom testing only. Production email endpoints require authentication, authorization and input validation.

## 5. Test Text and HTML Emails

### Step 5.1 — Run the Application

Ensure that the WildFly mail configuration from README 1 has been completed successfully.

If WildFly is already running in development mode, allow it to redeploy the application after adding the new classes.

Otherwise, open the IntelliJ Terminal and execute:

```bash
mvn wildfly:dev
```

Wait until the application has been successfully deployed.

### Step 5.2 — Create an HTTP Request File

In IntelliJ IDEA:

1. Right-click the project root directory.
2. Select **New → HTTP Request**.
3. Enter `mail.http`.

Add the following HTTP requests:

```http
### Send a plain text email
POST http://localhost:8080/restapi/mail
Content-Type: application/json

{
  "mailToAddresses": "yourEmailAddress@gmail.com",
  "mailSubject": "DMIT2015 Jakarta Mail Test",
  "mailText": "Jakarta Mail is working!"
}

### Send an HTML email
POST http://localhost:8080/restapi/mail/html
Content-Type: application/json

{
  "mailToAddresses": "yourEmailAddress@gmail.com",
  "mailSubject": "DMIT2015 HTML Email Test",
  "mailText": "<html><body><h2>Jakarta Mail HTML Test</h2><p>HTML email is working!</p><table style='border-collapse:collapse;' border='1' cellpadding='8'><tr><th>Component</th><th>Status</th></tr><tr><td>WildFly Mail</td><td>Working</td></tr><tr><td>Jakarta Mail</td><td>Working</td></tr></table></body></html>"
}
```

Replace `yourEmailAddress@gmail.com` in both requests with your actual recipient email address.

You may send the test emails to the same email account used to configure the WildFly mail subsystem.

### Step 5.3 — Send a Plain Text Email

Click the green Run icon beside the first POST request.

Expected HTTP response:

```http
HTTP/1.1 201 Created
```

Check the WildFly console for a message similar to:

```text
Text email sent successfully to yourEmailAddress@gmail.com
```

Open your email inbox and verify that you received the following email:

**Subject:** DMIT2015 Jakarta Mail Test

**Body:** Jakarta Mail is working!

### Step 5.4 — Send an HTML Email

Click the green Run icon beside the second POST request.

Expected HTTP response:

```http
HTTP/1.1 201 Created
```

Check the WildFly console for a message similar to:

```text
HTML email sent successfully to yourEmailAddress@gmail.com
```

Open your email inbox and verify that you received an email similar to the following:

---

**Subject: DMIT2015 HTML Email Test**

### Jakarta Mail HTML Test

HTML email is working!

| Component | Status |
|---|---|
| WildFly Mail | Working |
| Jakarta Mail | Working |

---

The email should display a formatted heading, paragraph and table rather than raw HTML tags.

The table contains sample values for testing HTML formatting. In README 3, we will generate tables containing actual warehouse records.

**Important:** The `201 Created` response indicates that the REST resource accepted the request and submitted the asynchronous email-sending operation. It does not guarantee successful email delivery.

Always check the WildFly console and confirm that the email was received in your inbox.



## 7. Connection to Assignment 8

Assignment 8 requires sending an HTML email containing actual warehouse records after the ETL batch job completes.

The `EmailSessionBean` implemented in this exercise provides reusable email-sending functionality that can also be used in the Northwind ETL application.

## Next Steps

Continue to **Lesson 33 — README 3: Sending Batch Job Completion Emails**.

We will implement a Jakarta Batch JobListener, retrieve actual warehouse records, generate HTML tables and automatically send an email after successful batch processing.

---

**End of Lesson 33 — README 2**
