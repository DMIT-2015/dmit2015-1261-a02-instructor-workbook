# DMIT2015 — Lesson 33: Enterprise Beans, Jakarta Mail and Batch Job Completion Notifications

## README 3 — Sending Batch Job Completion Emails

## 1. Introduction

In this exercise, we will integrate our existing Jakarta Batch ETL process with the email functionality implemented in README 2.

After successful batch processing, the application will automatically send an HTML email containing actual records from the DWPubsSales data warehouse.

Continue using the existing project:

`dmit2015-etl-process-dwpubssales`

## 2. Introduction to Jakarta Batch JobListener

A `JobListener` allows us to execute additional logic before and after a batch job runs.

| Method | Purpose |
|---|---|
| `beforeJob()` | Executes before the batch job begins. |
| `afterJob()` | Executes when batch job processing ends. |

The `afterJob()` method may also execute when a job fails. We must check the batch status before sending a successful completion email.

### Application Workflow

```text
HTTP POST Request
        |
        v
BatchJobResource
        |
        v
JobListener.beforeJob()
        |
        v
Execute 11 ETL Steps
        |
        v
JobListener.afterJob()
        |
        v
Check Batch Status
        |
        v
WarehouseReportBean
        |
        v
Generate HTML Tables
        |
        v
EmailSessionBean
        |
        v
Recipient's Email Inbox
```

We will reuse the existing batchlet and email implementations.

## 3. Implement the Warehouse HTML Report

We will create a reusable Enterprise Bean that retrieves five sample records from each warehouse table and generates an HTML report.

### Step 3.1 — Create the WarehouseReportBean Class

In IntelliJ IDEA:

1. Right-click `src/main/java`.
2. Select **New → Package**.
3. Enter `dmit2015.ejb`.
4. Right-click the `dmit2015.ejb` package.
5. Select **New → Java Class**.
6. Enter `WarehouseReportBean`.

File location:

`src/main/java/dmit2015/ejb/WarehouseReportBean.java`

Replace the generated class with the following code:

```java
package dmit2015.ejb;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@Stateless
public class WarehouseReportBean {

    @PersistenceContext(unitName = "mssql-dwpubsales-jpa-pu")
    private EntityManager entityManager;

    public String generateHtmlReport(long executionId) {

        StringBuilder html = new StringBuilder();

        html.append("""
                <html>
                <body style="font-family:Arial,sans-serif;">
                <h1>DWPubsSales ETL Completion Report</h1>
                <p>The ETL batch job completed successfully.</p>
                """);

        html.append("<p>Job Execution ID: ")
                .append(executionId)
                .append("</p>");

        html.append("<p>Batch Status: COMPLETED</p>");
        html.append("<p>Sample records from the data warehouse:</p>");

        appendTable(html,
                "DimAuthors",
                "SELECT TOP 5 AuthorKey, AuthorId, AuthorName, AuthorState "
                        + "FROM dbo.DimAuthors ORDER BY AuthorKey",
                "Author Key", "Author ID", "Author Name", "State");

        appendTable(html,
                "DimStores",
                "SELECT TOP 5 StoreKey, StoreId, StoreName "
                        + "FROM dbo.DimStores ORDER BY StoreKey",
                "Store Key", "Store ID", "Store Name");

        appendTable(html,
                "DimPublishers",
                "SELECT TOP 5 PublisherKey, PublisherId, PublisherName "
                        + "FROM dbo.DimPublishers ORDER BY PublisherKey",
                "Publisher Key", "Publisher ID", "Publisher Name");

        appendTable(html,
                "DimDates",
                "SELECT TOP 5 DateKey, [Date], DateName, MonthName, [Year] "
                        + "FROM dbo.DimDates ORDER BY DateKey",
                "Date Key", "Date", "Day", "Month", "Year");

        appendTable(html,
                "DimTitles",
                "SELECT TOP 5 TitleKey, TitleName, TitleType, TitlePrice "
                        + "FROM dbo.DimTitles ORDER BY TitleKey",
                "Title Key", "Title Name", "Type", "Price");

        appendTable(html,
                "FactTitlesAuthors",
                "SELECT TOP 5 TitleKey, AuthorKey, AuthorOrder "
                        + "FROM dbo.FactTitlesAuthors "
                        + "ORDER BY TitleKey, AuthorKey",
                "Title Key", "Author Key", "Author Order");

        appendTable(html,
                "FactSales",
                "SELECT TOP 5 OrderNumber, OrderDateKey, TitleKey, "
                        + "StoreKey, SalesQuantity FROM dbo.FactSales "
                        + "ORDER BY OrderNumber, OrderDateKey, TitleKey, StoreKey",
                "Order Number", "Date Key", "Title Key",
                "Store Key", "Quantity");

        html.append("</body></html>");

        return html.toString();
    }

    private void appendTable(StringBuilder html,
                             String tableName,
                             String sql,
                             String... headers) {

        List<?> rows = entityManager
                .createNativeQuery(sql)
                .getResultList();

        html.append("<h2>")
                .append(tableName)
                .append("</h2>");

        html.append("""
                <table style="border-collapse:collapse;
                              margin-bottom:20px;"
                       border="1" cellpadding="8">
                <tr style="background-color:#e6e6e6;">
                """);

        for (String header : headers) {
            html.append("<th>")
                    .append(escapeHtml(header))
                    .append("</th>");
        }

        html.append("</tr>");

        for (Object result : rows) {

            Object[] row = (Object[]) result;

            html.append("<tr>");

            for (Object value : row) {
                html.append("<td>")
                        .append(escapeHtml(value))
                        .append("</td>");
            }

            html.append("</tr>");
        }

        html.append("</table>");

        if (rows.isEmpty()) {
            html.append("<p>No records found.</p>");
        }
    }

    private String escapeHtml(Object value) {

        if (value == null) {
            return "";
        }

        return value.toString()
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
```

### Step 3.2 — Understanding the WarehouseReportBean

The bean uses our existing persistence unit:

```java
@PersistenceContext(unitName = "mssql-dwpubsales-jpa-pu")
private EntityManager entityManager;
```

No changes are required to `persistence.xml` or `ApplicationConfig.java`.

| Method | Purpose |
|---|---|
| `generateHtmlReport()` | Generates the complete HTML report. |
| `appendTable()` | Retrieves records and generates an HTML table. |
| `escapeHtml()` | Prevents database values from being interpreted as HTML markup. |

The following statement retrieves actual database records:

```java
List<?> rows = entityManager
        .createNativeQuery(sql)
        .getResultList();
```

Each query selects multiple columns, so each result row is represented by an `Object[]`.

We reuse `appendTable()` for all seven warehouse tables. Using `SELECT TOP 5` keeps the report readable.

## 4. Implement the Batch Job Listener

### Step 4.1 — Create the JobListener Class

In IntelliJ IDEA:

1. Right-click `src/main/java`.
2. Select **New → Package**.
3. Enter `dmit2015.batch.listener`.
4. Right-click the new package.
5. Select **New → Java Class**.
6. Enter `EtlProcessForDwPubsSalesJobListener`.

File location:

`src/main/java/dmit2015/batch/listener/EtlProcessForDwPubsSalesJobListener.java`

Replace the generated class with the following code:

```java
package dmit2015.batch.listener;

import common.ejb.EmailSessionBean;
import dmit2015.ejb.WarehouseReportBean;

import jakarta.batch.api.listener.JobListener;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.util.logging.Level;
import java.util.logging.Logger;

@Named
@Dependent
public class EtlProcessForDwPubsSalesJobListener
        implements JobListener {

    @Inject
    private JobContext jobContext;

    @Inject
    private Logger logger;

    @Inject
    private EmailSessionBean emailSessionBean;

    @Inject
    private WarehouseReportBean warehouseReportBean;

    private long startTime;

    private static final String RECIPIENT_EMAIL =
            "yourEmailAddress@gmail.com";

    @Override
    public void beforeJob() throws Exception {

        startTime = System.currentTimeMillis();

        logger.info(String.format(
                "Starting batch job: %s",
                jobContext.getJobName()
        ));
    }

    @Override
    public void afterJob() throws Exception {

        long duration = System.currentTimeMillis() - startTime;

        BatchStatus status = jobContext.getBatchStatus();

        logger.info(String.format(
                "Batch job %s ended with status %s in %d milliseconds.",
                jobContext.getJobName(),
                status,
                duration
        ));

        if (status != BatchStatus.COMPLETED) {

            logger.warning(
                    "Batch job did not complete successfully. "
                            + "Completion email will not be sent."
            );

            return;
        }

        try {

            String htmlReport = warehouseReportBean
                    .generateHtmlReport(
                            jobContext.getExecutionId()
                    );

            emailSessionBean.sendHtmlEmail(
                    RECIPIENT_EMAIL,
                    "DWPubsSales ETL Process Completed",
                    htmlReport
            );

            logger.info("Completion email submitted for sending.");

        } catch (Exception ex) {

            logger.log(
                    Level.SEVERE,
                    "Failed to generate or submit completion email.",
                    ex
            );
        }
    }
}
```

Replace:

```java
"yourEmailAddress@gmail.com"
```

with the email address where you want to receive the completion report.

### Step 4.2 — Understanding the JobListener

The listener uses the following injected components:

| Component | Purpose |
|---|---|
| `JobContext` | Provides information about the current batch job. |
| `Logger` | Records execution information. |
| `WarehouseReportBean` | Retrieves records and generates the HTML report. |
| `EmailSessionBean` | Sends the HTML email. |

The `beforeJob()` method records the starting time.

The `afterJob()` method calculates the execution duration, checks the batch status, generates the report and submits the email for asynchronous sending.

The status check is intended to prevent a successful completion email from being sent when batch processing fails.

Email notification errors are logged separately from ETL processing errors.

## 5. Register the JobListener

### Step 5.1 — Update the Batch Job XML File

Open the existing file:

`src/main/resources/META-INF/batch-jobs/batchletETLProcessForDWPubsSales.xml`

Immediately after the opening `<job>` element and before the first `<step>` element, add:

```xml
<listeners>
    <listener ref="etlProcessForDwPubsSalesJobListener"/>
</listeners>
```

The beginning of the XML file should now look like this:

```xml
<?xml version="1.0" encoding="UTF-8"?>

<job id="batchletPubsETLTask"
     xmlns="https://jakarta.ee/xml/ns/jakartaee"
     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
     xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee
     https://jakarta.ee/xml/ns/jakartaee/jobXML_2_0.xsd"
     version="2.0">

    <listeners>
        <listener ref="etlProcessForDwPubsSalesJobListener"/>
    </listeners>

    <step id="dropFKs" next="truncateTables">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-drop-foreign-keys.sql"/>
            </properties>
        </batchlet>
    </step>
```

**Important:** This is a partial XML example. Retain all the remaining ETL steps and the closing `</job>` element from Lesson 32.

The listener reference corresponds to the default CDI bean name generated by the `@Named` annotation.

Jakarta Batch automatically invokes the listener methods. We do not need to call them manually.

## 6. Execute and Verify the Complete Workflow

### Step 6.1 — Run the Application

Ensure that SQL Server is running.

If WildFly is already running, stop it using `Ctrl + C` in the IntelliJ Terminal.

From the project root directory, execute:

```bash
mvn clean wildfly:dev
```

Wait until the application has been successfully deployed.

### Step 6.2 — Start the ETL Batch Job

Open the existing `batch-jobs.http` file created in Lesson 32.

Execute the existing POST request:

```http
### Start the DWPubsSales ETL batch job
POST http://localhost:8080/restapi/batch-jobs/batchletETLProcessForDWPubsSales
Accept: application/json
```

Expected HTTP response:

```http
HTTP/1.1 201 Created
```

Record the returned job execution ID.

There is no need to execute a separate mail HTTP request. The job listener will automatically submit the completion email.

### Step 6.3 — Verify Batch Job Completion

Update the existing GET request with the actual execution ID returned by the POST request.

For example:

```http
### Retrieve batch job execution status
GET http://localhost:8080/restapi/batch-jobs/1
Accept: application/json
```

Execute the GET request.

Expected response fields:

```json
{
  "jobId": 1,
  "jobName": "batchletPubsETLTask",
  "batchStatus": "COMPLETED",
  "exitStatus": "COMPLETED"
}
```

The actual response also contains execution timestamps.

If the batch status is `STARTING` or `STARTED`, execute the GET request again.

Check the WildFly console for messages similar to:

```text
Starting batch job: batchletPubsETLTask

Batch job batchletPubsETLTask ended with status COMPLETED in 1200 milliseconds.

Completion email submitted for sending.

HTML email sent successfully to yourEmailAddress@gmail.com
```

The actual execution duration will vary.

If the batch job fails or the email is not submitted, examine the WildFly console before retrying.

### Step 6.4 — Verify the Completion Email

Open your email inbox.

You should receive an email with the following subject:

**DWPubsSales ETL Process Completed**

The email should contain:

- A report heading.
- The batch execution ID.
- The completed batch status.
- Seven separate HTML tables containing actual warehouse records.

| Table | Expected Sample Records |
|---|---:|
| DimAuthors | 5 |
| DimStores | 5 |
| DimPublishers | 5 |
| DimDates | 5 |
| DimTitles | 5 |
| FactTitlesAuthors | 5 |
| FactSales | 5 |

Each table should display readable column headings, borders and actual database values rather than raw HTML tags.

The batch status confirms successful ETL processing. Receiving the email confirms successful notification delivery.


## 7. Connection to Assignment 8

The techniques demonstrated in Lessons 32 and 33 can be adapted to the Northwind ETL application.

| Lesson 32 and 33 Practice Exercise | Assignment 8 |
|---|---|
| Pubs | Northwind |
| DWPubsSales | DWNorthwindOrders |
| Pubs ETL SQL scripts | Northwind ETL SQL scripts |
| SQL Batchlet | Reuse the same approach |
| Batch Job XML | Configure the Northwind ETL workflow |
| BatchJobResource | Reuse execution and monitoring functionality |
| EmailSessionBean | Reuse email-sending functionality |
| WarehouseReportBean | Adapt queries to Northwind warehouse tables |
| JobListener | Generate and send the Northwind completion report |

Assignment 8 requires HTML tables containing actual records from the following five warehouse tables:

- DimCustomers
- DimEmployees
- DimProducts
- DimDates
- FactOrders

Follow the official Assignment 8 instructions available in Brightspace.

## Next Steps

Continue to **Lesson 34 — Assignment 8 Preparation and Review**.

We will review the complete workflow, discuss how to adapt the practice exercise to Assignment 8 and address common implementation and submission issues.

---

**End of Lesson 33 — README 3**