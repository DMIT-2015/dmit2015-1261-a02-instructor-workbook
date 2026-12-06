# DMIT2015 — Lesson 33: Enterprise Beans, Jakarta Mail and Batch Job Completion Notifications

## README 1 — Configuring the WildFly Mail Subsystem

## 1. Introduction

In Lesson 32, we implemented and successfully executed a Jakarta Batch ETL process that transfers data from Pubs to DWPubsSales.

In this lesson, we will extend our application to automatically send an HTML email containing warehouse data after successful batch processing.

Continue using the existing project:

`dmit2015-etl-process-dwpubssales`

There is no need to create a new project or recreate the databases.

## 2. Introduction to Jakarta Mail and SMTP

Jakarta Mail provides a Java API for creating and sending email messages, including plain text and HTML emails.

Simple Mail Transfer Protocol (SMTP) is a protocol used for sending email messages.

Our application will use the WildFly mail subsystem to connect to an SMTP server.

```text
Jakarta EE Application
        |
        v
Jakarta Mail API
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

By configuring the mail session in WildFly, we can keep SMTP settings and email credentials separate from our Java source code.

## 3. Configure Gmail for Sending Email

For this classroom demonstration, we will use Gmail as our SMTP provider.

Gmail is not mandatory for Assignment 8. You may use another approved email provider by following the our mail configuration instructions available in Brightspace.

### Step 3.1 — Enable 2-Step Verification

1. Sign in to your Google account.
2. Navigate to:

   [https://myaccount.google.com/security](https://myaccount.google.com/security)
3. Locate **2-Step Verification**.
4. Enable 2-Step Verification if it is not already enabled.

### Step 3.2 — Generate an App Password

Navigate to:

[https://myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords)

1. Sign in again if prompted.
2. Enter an application name such as `DMIT2015 WildFly`.
3. Create the app password.
4. Save the generated password securely for the next step.

An app password allows WildFly to authenticate with Gmail without using your regular Google account password.

If the app password option is unavailable, your Google account may have restrictions that prevent its use. Use an other email account or SMTP provider instead.

### Step 3.3 — Gmail SMTP Settings

We will use the following configuration:

| Setting | Value |
|---|---|
| SMTP Host | smtp.gmail.com |
| SMTP Port | 587 |
| TLS | true |
| Username | Your Gmail email address |
| Password | Your generated app password |
| From Address | Your Gmail email address |



## 4. Configure the WildFly Mail Subsystem

### Step 4.1 — Create the WildFly Scripts Directory

If WildFly is running, stop it by pressing `Ctrl + C` in the Terminal.

Open the Ubuntu Terminal and execute the following command:

```bash
mkdir -p /home/user2015/jdk/server/wildfly-scripts
```

This directory is outside our project and Git repository because the mail configuration script will contain email credentials.

### Step 4.2 — Create the Mail Configuration CLI Script

Execute:

```bash
nano /home/user2015/jdk/server/wildfly-scripts/configure-mail.cli
```

Add the following configuration:

```text
/subsystem=mail/mail-session=default/server=smtp/:write-attribute(name=username,value=yourGmailUsername@gmail.com)

/subsystem=mail/mail-session=default/server=smtp/:write-attribute(name=password,value=yourGmailAppPassword)

/subsystem=mail/mail-session=default/server=smtp/:write-attribute(name=tls,value=true)

/subsystem=mail/mail-session=default/:write-attribute(name=from,value=yourGmailUsername@gmail.com)

/socket-binding-group=standard-sockets/remote-destination-outbound-socket-binding=mail-smtp/:write-attribute(name=host,value=smtp.gmail.com)

/socket-binding-group=standard-sockets/remote-destination-outbound-socket-binding=mail-smtp/:write-attribute(name=port,value=587)
```

Replace the following placeholders:

| Placeholder | Replace With |
|---|---|
| [yourGmailUsername@gmail.com](mailto:yourGmailUsername@gmail.com) | Your Gmail email address in both locations |
| yourGmailAppPassword | Your generated Gmail app password without spaces |

Save and close the file:

1. Press `Ctrl + O`.
2. Press `Enter`.
3. Press `Ctrl + X`.

Restrict access to the configuration file:

```bash
chmod 600 /home/user2015/jdk/server/wildfly-scripts/configure-mail.cli
```

The completed file should be located at:

`/home/user2015/jdk/server/wildfly-scripts/configure-mail.cli`

### Step 4.3 — Understanding the Mail Session

The CLI script configures the default WildFly mail session with our Gmail SMTP settings.

The default mail session is available through the following JNDI name:

```text
java:jboss/mail/Default
```

We will use this JNDI name to access the configured mail session from our Java application in README 2.

## 5. Update the Maven Configuration

### Step 5.1 — Verify the Jakarta Mail Dependency

Open the existing `pom.xml` file.

Recall that we already included the following dependency in Lesson 32:

```xml
<dependency>
    <groupId>jakarta.mail</groupId>
    <artifactId>jakarta.mail-api</artifactId>
    <version>2.1.5</version>
</dependency>
```


### Step 5.2 — Configure the WildFly Maven Plugin

Locate the existing `wildfly-maven-plugin` in `pom.xml`.

Inside its existing `<configuration>` element, add:

```xml
<scripts>
    <script>/home/user2015/jdk/server/wildfly-scripts/configure-mail.cli</script>
</scripts>
```

The plugin configuration should now include:

```xml
<configuration>
    <bootableJar>true</bootableJar>
    <name>ROOT.war</name>
    <debug>true</debug>
    <debugPort>8787</debugPort>
    <debugSuspend>false</debugSuspend>

    <scripts>
        <script>/home/user2015/jdk/server/wildfly-scripts/configure-mail.cli</script>
    </scripts>
</configuration>
```

Retain all other existing plugin settings and executions from Lesson 32.

The WildFly Maven plugin will use the CLI script to configure the mail subsystem.

## 6. Run the Application

### Step 6.1 — Ensure SQL Server Is Running

Execute:

```bash
podman ps
```

If the SQL Server container is not running, start it:

```bash
podman start dmit2015-sqlserver
```

### Step 6.2 — Start WildFly

From the project root directory, execute:

```bash
mvn clean wildfly:dev
```

Wait until WildFly has started and the application has been successfully deployed.

If a mail configuration error occurs, verify:

- The CLI script exists at the configured location.
- The WildFly Maven plugin configuration is correct.
- The CLI commands are correctly formatted.

A successful deployment confirms that the application can start with the mail configuration.

Actual SMTP authentication and email delivery will be tested in README 2.

## 7. Connection to Assignment 8

Assignment 8 requires sending an HTML email containing warehouse data after batch processing completes.

The same WildFly mail configuration can be used in the Northwind ETL application, allowing us to reuse the email functionality without embedding SMTP credentials in Java classes.

## Next Steps

Continue to **Lesson 33 — README 2: Sending Text and HTML Emails**.

We will implement a stateless Enterprise Bean that uses the configured WildFly mail session and create REST endpoints to test plain text and HTML email delivery.

---

**End of Lesson 33 — README 1**
