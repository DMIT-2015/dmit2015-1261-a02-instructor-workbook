# DMIT2015 — Lesson 32: Jakarta Batch — Batchlet-Based ETL Processing

## README 3 — Executing, Monitoring and Verifying the Batch Job

## 1. Introduction

In README 1 and README 2, we configured our databases and implemented a Jakarta Batch job containing 11 ordered ETL steps.

We will now execute the batch job, monitor its execution status and verify that data has been successfully transferred from Pubs to DWPubsSales.

## 2. Run the Application

### Step 2.1 — Start SQL Server

Ensure that the SQL Server container is running:
```bash
podman ps
```

If the container is not running, start it:
```bash
podman start dmit2015-sqlserver
```

### Step 2.2 — Start WildFly

Open the Terminal in IntelliJ IDEA and execute the following command from the project root directory:
```bash
mvn wildfly:dev
```

Wait until WildFly has started and the application has been successfully deployed.

The first startup may take longer because Maven and WildFly may need to download additional dependencies.

Keep WildFly running while completing the following steps.

## 3. Execute the Batch Job

### Step 3.1 — Create an HTTP Request File

In IntelliJ IDEA, right-click the project root directory and select **New → HTTP Request**.

Create the following file:

`batch-jobs.http`

Add the following HTTP requests:
```http
### Start the DWPubsSales ETL batch job
POST http://localhost:8080/restapi/batch-jobs/batchletETLProcessForDWPubsSales
Accept: application/json

### Retrieve batch job execution status
GET http://localhost:8080/restapi/batch-jobs/1
Accept: application/json

### Retrieve known batch job names (Optional)
GET http://localhost:8080/restapi/batch-jobs/jobnames
Accept: application/json
```

### Step 3.2 — Start the ETL Batch Job

Click the green Run icon beside the POST request.
```http
POST http://localhost:8080/restapi/batch-jobs/batchletETLProcessForDWPubsSales
```

A successful request returns:
```text
201 Created
```

Example response:
```json
{
  "jobId": 1,
  "jobName": "batchletETLProcessForDWPubsSales",
  "status": "STARTED",
  "location": "http://localhost:8080/restapi/batch-jobs/1"
}
```

Record the `jobId` returned in your response. Your execution ID may be different from the example.

**Important:** Jakarta Batch executes jobs asynchronously. A successful POST response indicates that the job has been submitted, not that the ETL process has completed.

## 4. Monitor the Batch Job

### Step 4.1 — Retrieve the Execution Status

In `batch-jobs.http`, update the execution ID in the GET request to match the ID returned by your POST request.

For example, if the execution ID is `1`:
```http
GET http://localhost:8080/restapi/batch-jobs/1
Accept: application/json
```

Click the green Run icon beside the GET request.

### Step 4.2 — Verify Successful Completion

If the batch status is `STARTING` or `STARTED`, execute the GET request again after a short interval.

A successful ETL execution should contain:
```json
"batchStatus": "COMPLETED"
```

If the batch status is `FAILED`, examine the WildFly console for error messages before continuing.

## 5. Verify the ETL Results

A completed batch job should have populated the DWPubsSales warehouse.

### Step 5.1 — Verify Warehouse Table Row Counts

In IntelliJ IDEA, open the Database tool window and open a query console connected to the `DWPubsSales` data source.

Execute the following SQL query:
```sql
SELECT 'DimAuthors' AS TableName, COUNT(*) AS [RowCount]
FROM DWPubsSales.dbo.DimAuthors

UNION ALL

SELECT 'DimStores', COUNT(*)
FROM DWPubsSales.dbo.DimStores

UNION ALL

SELECT 'DimPublishers', COUNT(*)
FROM DWPubsSales.dbo.DimPublishers

UNION ALL

SELECT 'DimDates', COUNT(*)
FROM DWPubsSales.dbo.DimDates

UNION ALL

SELECT 'DimTitles', COUNT(*)
FROM DWPubsSales.dbo.DimTitles

UNION ALL

SELECT 'FactTitlesAuthors', COUNT(*)
FROM DWPubsSales.dbo.FactTitlesAuthors

UNION ALL

SELECT 'FactSales', COUNT(*)
FROM DWPubsSales.dbo.FactSales;
```

Compare these results with the initial warehouse row counts obtained in README 1.

All seven warehouse tables should now contain records.

### Step 5.2 — Examine Warehouse Records

Execute the following SQL statements to examine sample records from the dimension and fact tables.

**Dimension Tables**
```sql
SELECT TOP 5 * FROM DWPubsSales.dbo.DimAuthors;

SELECT TOP 5 * FROM DWPubsSales.dbo.DimStores;

SELECT TOP 5 * FROM DWPubsSales.dbo.DimPublishers;

SELECT TOP 5 * FROM DWPubsSales.dbo.DimDates;

SELECT TOP 5 * FROM DWPubsSales.dbo.DimTitles;
```

**Fact Tables**
```sql
SELECT TOP 5 * FROM DWPubsSales.dbo.FactTitlesAuthors;

SELECT TOP 5 * FROM DWPubsSales.dbo.FactSales;
```

Verify that each table contains records.

The ETL process has successfully transferred and transformed data from the Pubs transactional database into the DWPubsSales reporting database.



## 6. Connection to Assignment 8

Assignment 8 follows the same batchlet-based ETL architecture using Northwind and DWNorthwindOrders.

You will apply the same approach to configuring a database connection, executing SQL scripts through a reusable batchlet, defining the job XML, starting and monitoring the batch job through REST endpoints, and verifying warehouse data.

Assignment 8 also requires sending an HTML email containing warehouse data after batch processing completes.

We will introduce this functionality in Lesson 33.

## Next Steps

Continue to **Lesson 33 — Enterprise Beans, Jakarta Mail and Batch Job Completion Notifications**.

We will configure the WildFly mail subsystem, implement email functionality and use a Jakarta Batch JobListener to send an email after successful ETL processing.

---

**End of Lesson 32 — README 3**
