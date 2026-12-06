# DMIT2015 — Lesson 32: Jakarta Batch — Batchlet-Based ETL Processing

## README 2 — Implementing the Jakarta Batch ETL Process

## 1. Introduction to Batchlet Processing

In README 1, we prepared the Pubs and DWPubsSales databases and configured our Jakarta EE application.

We will now implement a Jakarta Batch job that automatically executes the 11 ETL SQL scripts.

A **batchlet** is a task-oriented Jakarta Batch component that performs a specific task through its `process()` method.

Examples include executing SQL scripts, importing files and generating reports.

### Why Use a Reusable Batchlet?

Instead of creating 11 separate Java classes to execute our SQL scripts, we will create one reusable batchlet that receives a SQL filename as a batch property.

```text
Batch Job
    |
    +-- Step 1 → Reusable Batchlet → Drop foreign keys
    |
    +-- Step 2 → Reusable Batchlet → Truncate tables
    |
    +-- Step 3 → Reusable Batchlet → Populate DimAuthors
    |
    +-- Remaining Steps...
```

Each step uses the same batchlet class but supplies a different SQL script.

This separates the processing logic from the workflow configuration.

## 2. Create LoggerProducer

In the `common.producer` package, use the following IntelliJ file template:

**DMIT2015 CDI LoggerProducer**

File:

`src/main/java/common/producer/LoggerProducer.java`

If the template is unavailable, use the following code:

```java
package common.producer;

import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Produces;
import jakarta.enterprise.inject.spi.InjectionPoint;

import java.util.logging.Logger;

@Dependent
public class LoggerProducer {

    @Produces
    public Logger produceLogger(InjectionPoint injectionPoint) {
        return Logger.getLogger(
                injectionPoint.getMember()
                        .getDeclaringClass()
                        .getName()
        );
    }
}
```

This allows our batchlet to inject a logger for reporting processing errors.

## 3. Implement the Reusable SQL Batchlet

### Step 3.1 — Create ExecuteMultiLineSQLStatementBatchlet

In the `common.batch` package, use the following IntelliJ file template:

**DMIT2015 Batch Processing Execute MultiLine SQL Statement Batchlet**

File:

`src/main/java/common/batch/ExecuteMultiLineSQLStatementBatchlet.java`

Update the generated class to match the following implementation:

```java
package common.batch;

import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.api.BatchProperty;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named
@Dependent
public class ExecuteMultiLineSQLStatementBatchlet
        extends AbstractBatchlet {

    @Inject
    private JobContext jobContext;

    @Inject
    private Logger logger;

    @PersistenceContext(unitName = "mssql-dwpubsales-jpa-pu")
    private EntityManager entityManager;

    @Inject
    @BatchProperty(name = "sql_script_file")
    private String sqlScriptFile;

    @Transactional(rollbackOn = Exception.class)
    @Override
    public String process() throws Exception {

        try {

            if (sqlScriptFile == null ||
                    sqlScriptFile.trim().isEmpty()) {

                throw new IllegalArgumentException(
                        "The 'sql_script_file' batch property is not set."
                );
            }

            InputStream scriptStream =
                    getClass().getResourceAsStream(sqlScriptFile);

            if (scriptStream == null) {

                throw new FileNotFoundException(
                        "SQL script file not found in classpath: "
                                + sqlScriptFile
                );
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(scriptStream))) {

                StringBuilder sqlStatementBuilder =
                        new StringBuilder();

                String line;

                while ((line = reader.readLine()) != null) {
                    sqlStatementBuilder.append(line).append("\n");
                }

                entityManager.createNativeQuery(
                        sqlStatementBuilder.toString()
                ).executeUpdate();
            }

            return BatchStatus.COMPLETED.toString();

        } catch (Exception ex) {

            logger.log(
                    Level.SEVERE,
                    String.format(
                            "Batch job %s failed to complete.",
                            jobContext.getJobName()
                    ),
                    ex
            );

            throw ex;
        }
    }
}
```

### Step 3.2 — Understanding the Batchlet

#### AbstractBatchlet

```java
public class ExecuteMultiLineSQLStatementBatchlet
        extends AbstractBatchlet
```

The Batchlet interface defines two methods:

| Method | Purpose |
|---|---|
| `process()` | Performs the batchlet task |
| `stop()` | Receives a request to stop processing |

By extending `AbstractBatchlet`, we inherit a default `stop()` implementation and only need to implement `process()` for this exercise.

#### @Named

```java
@Named
@Dependent
```

The `@Named` annotation allows the batch runtime to locate the batchlet using its default CDI bean name:

`executeMultiLineSQLStatementBatchlet`

We will reference this name in the job XML.

#### @BatchProperty

```java
@Inject
@BatchProperty(name = "sql_script_file")
private String sqlScriptFile;
```

The `@BatchProperty` annotation allows the batch runtime to inject a property value defined in the job XML.

For example:

```xml
<property name="sql_script_file"
          value="/data/sql/pubs-etl-fill-DimAuthors.sql"/>
```

When this step executes, the SQL resource path is injected into `sqlScriptFile`.

This allows the same batchlet to execute different SQL scripts without changing its Java implementation.

#### Database Access and Transactions

```java
@PersistenceContext(unitName = "mssql-dwpubsales-jpa-pu")
private EntityManager entityManager;
```

The EntityManager uses the persistence unit configured in README 1 to execute SQL statements against DWPubsSales.

```java
@Transactional(rollbackOn = Exception.class)
```

Database operations execute within a transaction. Exceptions trigger rollback of the current transaction.

A failure in one step does not automatically undo previously committed steps.

### Step 3.3 — Understanding process()

The `process()` method performs the following operations:

**1. Validate the SQL filename.**

Ensure that the `sql_script_file` batch property has been provided.

**2. Read the SQL script from the classpath.**

```java
InputStream scriptStream =
        getClass().getResourceAsStream(sqlScriptFile);
```

The SQL scripts are located under:

`src/main/resources/data/sql`

**3. Build the SQL statement.**

```java
while ((line = reader.readLine()) != null) {
    sqlStatementBuilder.append(line).append("\n");
}
```

The complete SQL script is read into a single string. Newline characters preserve the original line structure, including SQL comments.

**4. Execute the SQL script.**

```java
entityManager.createNativeQuery(
        sqlStatementBuilder.toString()
).executeUpdate();
```

The SQL scripts contain the ETL logic. The batchlet is responsible for executing them.

This implementation is designed for the supplied ETL scripts. It does not process SQL client-specific commands such as `GO`.

**5. Return an exit status.**

```java
return BatchStatus.COMPLETED.toString();
```

The batchlet returns an exit status string after successful processing.

### Exit Status vs. Batch Status

| Status | Purpose |
|---|---|
| Exit Status | A string returned or assigned by application code |
| Batch Status | The execution state managed by Jakarta Batch |

Returning `"FAILED"` from `process()` does not automatically mark a step as failed.

When processing fails, throw an exception:

```java
throw ex;
```

The batch runtime detects the exception and marks the execution as failed.

## 4. Define the Batch Job Using XML

The batchlet defines **how** to execute a SQL script.

The job XML defines **which** scripts to execute and **in what order**.

### Step 4.1 — Create the Batch Job XML

Under `src/main/resources/META-INF`, create a directory named `batch-jobs`.

Create the following XML file:

`src/main/resources/META-INF/batch-jobs/batchletETLProcessForDWPubsSales.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<job id="batchletPubsETLTask"
     xmlns="https://jakarta.ee/xml/ns/jakartaee"
     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
     xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/jobXML_2_0.xsd"
     version="2.0">

    <step id="dropFKs" next="truncateTables">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-drop-foreign-keys.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="truncateTables" next="fillDimAuthors">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-truncate-tables.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillDimAuthors" next="fillDimStores">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-DimAuthors.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillDimStores" next="fillDimPublishers">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-DimStores.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillDimPublishers" next="fillDimDates">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-DimPublishers.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillDimDates" next="addNullDateLookupValues">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-DimDates.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="addNullDateLookupValues" next="fillDimTitles">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-add-null-date-lookup-values.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillDimTitles" next="fillFactTitleAuthors">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-DimTitles.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillFactTitleAuthors" next="fillFactSales">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-FactTitleAuthors.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="fillFactSales" next="addFKs">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-fill-FactSales.sql"/>
            </properties>
        </batchlet>
    </step>

    <step id="addFKs">
        <batchlet ref="executeMultiLineSQLStatementBatchlet">
            <properties>
                <property name="sql_script_file"
                          value="/data/sql/pubs-etl-add-foreign-keys.sql"/>
            </properties>
        </batchlet>
    </step>

</job>
```

### Step 4.2 — Understanding the Job XML

Consider the following step:

```xml
<step id="fillDimAuthors" next="fillDimStores">
    <batchlet ref="executeMultiLineSQLStatementBatchlet">
        <properties>
            <property name="sql_script_file"
                      value="/data/sql/pubs-etl-fill-DimAuthors.sql"/>
        </properties>
    </batchlet>
</step>
```

| Element or Attribute | Purpose |
|---|---|
| `job id` | Identifies the batch job definition |
| `step id` | Uniquely identifies a step within the job |
| `next` | Identifies the next step to execute after successful processing |
| `batchlet ref` | References the named CDI batchlet |
| `property name` | Matches the Java `@BatchProperty` name |
| `property value` | Supplies the SQL resource path |

The relationship between the job XML and the Java batchlet is:

```text
Job XML
    |
    | ref="executeMultiLineSQLStatementBatchlet"
    v
@Named
ExecuteMultiLineSQLStatementBatchlet
    |
    | property name="sql_script_file"
    v
@BatchProperty(name = "sql_script_file")
private String sqlScriptFile;
    |
    v
process()
```

All 11 steps reference the same batchlet. Only the SQL resource path changes.

The `next` attribute controls the execution order. The final step does not have a `next` attribute.

If a step fails, the remaining steps in this sequence will not execute normally.

We do not need to write a Java loop to execute the 11 SQL scripts. Jakarta Batch manages the workflow.

## 5. Implement the Batch Job REST API

### Step 5.1 — Create BatchJobResource

In the `common.batch` package, use the DMIT2015 BatchJobResource IntelliJ file template.

File:

`src/main/java/common/batch/BatchJobResource.java`

```java
package common.batch;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.operations.JobStartException;
import jakarta.batch.operations.NoSuchJobException;
import jakarta.batch.operations.NoSuchJobExecutionException;
import jakarta.batch.runtime.BatchRuntime;
import jakarta.batch.runtime.JobExecution;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;

import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.logging.Logger;

@Path("batch-jobs")
@Produces(MediaType.APPLICATION_JSON)
public class BatchJobResource {

    private static final Logger LOG =
            Logger.getLogger(BatchJobResource.class.getName());

    private final JobOperator jobOperator =
            BatchRuntime.getJobOperator();

    @POST
    @Path("{filename}")
    public Response startBatchJob(
            @PathParam("filename") String jobXMLName,
            @Context UriInfo uriInfo) {

        // Basic validation
        if (jobXMLName == null || jobXMLName.trim().isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of(
                            "error", "Missing job name or filename in path."
                    ))
                    .build();
        }

        // Normalize: strip ".xml" if caller passed a filename
        String normalizedJobName = normalizeJobName(jobXMLName);

        // Check that the JSL actually exists on the classpath
        if (!jobXmlExists(normalizedJobName)) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of(
                            "error", "Job XML not found",
                            "details", "/META-INF/batch-jobs/"
                                    + normalizedJobName + ".xml",
                            "hint", "Ensure the JSL file is packaged and the <job id> matches the name you are starting."
                    )).build();
        }

        // Start the job
        try {
            long jobId = jobOperator.start(normalizedJobName, null);

            URI location = uriInfo.getBaseUriBuilder()
                    .path(BatchJobResource.class)
                    .path(BatchJobResource.class, "getBatchStatus")
                    .build(jobId);

            return Response.created(location)
                    .entity(Map.of(
                            "jobId", jobId,
                            "jobName", normalizedJobName,
                            "status", "STARTED",
                            "location", location.toString()
                    ))
                    .build();

        } catch (NoSuchJobException e) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of(
                            "error", "No such job",
                            "jobName", normalizedJobName
                    ))
                    .build();

        } catch (JobStartException e) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(Map.of(
                            "error", "Unable to start job",
                            "message", e.getMessage()
                    ))
                    .build();

        } catch (Exception e) {
            LOG.severe("Unexpected error starting job: "
                    + e.getMessage());

            return Response.serverError()
                    .entity(Map.of(
                            "error", "Unexpected error",
                            "message", e.getMessage()
                    ))
                    .build();
        }
    }

    @GET
    @Path("{id}")
    public Response getBatchStatus(@PathParam("id") Long jobId) {
        try {
            JobExecution exec =
                    jobOperator.getJobExecution(jobId);

            Map<String, Object> payload = new LinkedHashMap<>();

            payload.put("jobId", exec.getExecutionId());
            payload.put("jobName", exec.getJobName());
            payload.put("batchStatus",
                    exec.getBatchStatus().toString());
            payload.put("exitStatus", exec.getExitStatus());
            payload.put("startTime", toInstant(exec.getStartTime()));
            payload.put("endTime", toInstant(exec.getEndTime()));
            payload.put("createTime", toInstant(exec.getCreateTime()));
            payload.put("lastUpdateTime",
                    toInstant(exec.getLastUpdatedTime()));

            return Response.ok(payload).build();

        } catch (NoSuchJobExecutionException e) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of(
                            "error", "No such job execution",
                            "jobId", jobId
                    ))
                    .build();

        } catch (Exception e) {
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    @GET
    @Path("jobnames")
    public Response getJobNames() {
        try {
            Set<String> jobNames = jobOperator.getJobNames();

            return Response.ok(jobNames).build();

        } catch (Exception e) {
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    private static String normalizeJobName(String input) {
        String trimmed = input.trim();

        if (trimmed.endsWith(".xml")) {
            trimmed = trimmed.substring(0, trimmed.length() - 4);
        }

        return trimmed;
    }

    /** Check if the job XML exists on the classpath. */
    private static boolean jobXmlExists(String jobName) {
        String path = "/META-INF/batch-jobs/" + jobName + ".xml";

        return BatchJobResource.class.getResource(path) != null;
    }

    private static Instant toInstant(Date date) {
        return date == null ? null : date.toInstant();
    }
}
```

Retain the generated implementation.

The resource provides REST endpoints for starting and monitoring batch jobs.

If the template is unavailable, use the BatchJobResource class from the instructor's practice project.

### Step 5.2 — Understanding JobOperator

Jakarta Batch provides the `JobOperator` interface for managing batch jobs.

```java
JobOperator jobOperator = BatchRuntime.getJobOperator();
```

For this exercise, we will focus on two operations:

| Method | Purpose |
|---|---|
| `start()` | Starts a new batch job execution |
| `getJobExecution()` | Retrieves execution information |

#### Starting a Batch Job

```java
long jobId = jobOperator.start(normalizedJobName, null);
```

The first argument identifies the job XML filename without the `.xml` extension.

The second argument supplies optional job parameters. We use `null` because our job does not require external parameters.

For our ETL job, the equivalent operation is:

```java
long jobId = jobOperator.start(
        "batchletETLProcessForDWPubsSales",
        null
);
```

The method returns a job execution ID.

**Batch execution is asynchronous.** The method returns without waiting for all 11 ETL steps to finish.

A successful HTTP POST response does not mean that the batch job has completed.

#### Monitoring a Batch Job

```java
JobExecution execution =
        jobOperator.getJobExecution(jobId);
```

Retrieve the current batch status:

```java
execution.getBatchStatus();
```

The main statuses we will observe are:

| Batch Status | Meaning |
|---|---|
| STARTING | Execution is being initialized |
| STARTED | Execution has started |
| COMPLETED | Execution finished successfully |
| FAILED | Execution failed |

We will use the execution ID to monitor the job until it reaches `COMPLETED` or `FAILED`.

### Step 5.3 — REST Endpoints

| HTTP Method | Endpoint | Purpose |
|---|---|---|
| POST | `/restapi/batch-jobs/{filename}` | Start a batch job |
| GET | `/restapi/batch-jobs/{id}` | Retrieve execution status |
| GET | `/restapi/batch-jobs/jobnames` | Retrieve known job names |

To start our ETL process:

```http
POST http://localhost:8080/restapi/batch-jobs/batchletETLProcessForDWPubsSales
```

To monitor the execution, use the execution ID returned by the POST request.

For example, if the execution ID is `1`:

```http
GET http://localhost:8080/restapi/batch-jobs/1
```

We will execute these requests in README 3.

**Important:** Do not start multiple ETL executions concurrently because they modify the same warehouse tables.

## 6. Review the Batch Architecture

```text
HTTP POST Request
        |
        v
BatchJobResource
        |
        v
JobOperator.start()
        |
        v
Job XML
        |
        v
11 Ordered Steps
        |
        v
Reusable SQL Batchlet
        |
        v
EntityManager
        |
        v
SQL Server
        |
        v
DWPubsSales
```

The job XML controls the workflow, the batchlet executes the SQL scripts, and JobOperator manages the batch execution.

### Connection to Assignment 8

Assignment 8 follows the same architecture using Northwind and DWNorthwindOrders. You will apply the same batchlet-based processing approach using the appropriate database configuration, SQL scripts and job XML workflow.

The key concept is separating reusable batch processing logic from application-specific ETL workflow configuration.

## Next Steps

Continue to **Lesson 32 — README 3: Executing, Monitoring and Verifying the Batch Job**.

We will start WildFly, execute the batch job using an HTTP request, monitor its execution status and verify that the DWPubsSales warehouse has been populated successfully.

---

**End of Lesson 32 — README 2**