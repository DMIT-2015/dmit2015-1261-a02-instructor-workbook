# DMIT2015 — Lesson 32: Jakarta Batch — Batchlet-Based ETL Processing

## README 1 — Introduction and Project Setup

## 1. Lesson Overview

In this lesson, we will use Jakarta Batch to automate an Extract, Transform and Load (ETL) process that transfers data from the Pubs operational database into the DWPubsSales data warehouse.

This practice exercise prepares you for Assignment 8.

| README | Focus |
|---|---|
| README 1 | Introduction and project setup |
| README 2 | Implementing Jakarta Batch |
| README 3 | Executing, monitoring and verifying batch jobs |

In Lesson 33, we will extend this project with batch listeners and HTML completion emails.

## 2. Introduction to Jakarta Batch

Jakarta Batch provides a framework for executing background processing tasks without requiring continuous user interaction.

Common examples include:

- Importing large amounts of data.
- Processing payroll.
- Generating reports.
- Updating data warehouses.

### Key Components

| Component | Purpose |
|---|---|
| Job | Represents the complete processing workflow |
| Step | Represents an individual operation within a job |
| Batchlet | Performs a specific task |
| Job XML | Defines the steps, execution order and properties |
| JobOperator | Starts and monitors batch jobs |
| JobListener | Responds to job lifecycle events |

A batch job can contain multiple steps that reuse the same batchlet with different property values.

```text
Batch Job
    |
    +-- Step 1 → Execute SQL Script A
    |
    +-- Step 2 → Execute SQL Script B
    |
    +-- Step 3 → Execute SQL Script C
```

### Batchlet vs. Chunk Processing

Jakarta Batch supports two processing approaches:

| Approach | Purpose |
|---|---|
| Batchlet | Executes a task as a single operation |
| Chunk | Processes records in groups using ItemReader, ItemProcessor and ItemWriter |

We will focus on **batchlet processing** because our ETL operations are already implemented using SQL scripts.

## 3. Understanding ETL

ETL stands for:

- **Extract:** Retrieve data from a source database.
- **Transform:** Prepare data for the destination.
- **Load:** Insert transformed data into the destination database.

```text
Pubs (OLTP)
     |
     v
SQL ETL Processing
     |
     v
DWPubsSales (OLAP)
```

| Database | Type | Purpose |
|---|---|---|
| Pubs | OLTP | Operational and transactional data |
| DWPubsSales | OLAP | Reporting and analytical data |

### Dimension and Fact Tables

**Dimension tables** contain descriptive information, such as authors, stores, publishers and dates.

**Fact tables** contain business events, measurements or relationships, such as sales and title-author relationships.

Dimension tables must be populated before the related fact tables.

## 4. DWPubsSales ETL Workflow

Our batch job will execute the following 11 steps:

| Step | Operation | SQL Script |
|---|---|---|
| 1 | Drop foreign keys | `pubs-etl-drop-foreign-keys.sql` |
| 2 | Truncate tables | `pubs-etl-truncate-tables.sql` |
| 3 | Populate DimAuthors | `pubs-etl-fill-DimAuthors.sql` |
| 4 | Populate DimStores | `pubs-etl-fill-DimStores.sql` |
| 5 | Populate DimPublishers | `pubs-etl-fill-DimPublishers.sql` |
| 6 | Populate DimDates | `pubs-etl-fill-DimDates.sql` |
| 7 | Add null date lookup values | `pubs-etl-add-null-date-lookup-values.sql` |
| 8 | Populate DimTitles | `pubs-etl-fill-DimTitles.sql` |
| 9 | Populate FactTitlesAuthors | `pubs-etl-fill-FactTitleAuthors.sql` |
| 10 | Populate FactSales | `pubs-etl-fill-FactSales.sql` |
| 11 | Restore foreign keys | `pubs-etl-add-foreign-keys.sql` |

These steps represent four processing phases:

1. **Prepare:** Drop foreign keys and truncate tables.
2. **Load Dimensions:** Populate dimension tables and lookup values.
3. **Load Facts:** Populate fact tables.
4. **Finalize:** Restore foreign keys.

Foreign keys are temporarily removed so the warehouse tables can be cleared and reloaded.

The SQL scripts contain the ETL logic. Our Jakarta Batch application will automate their execution in the correct order using a reusable batchlet.

**Important:** This process clears and reloads the destination warehouse. Only use the designated classroom database.

## 5. Create the Jakarta EE Project

### Step 5.1 — Create a New Project

Open IntelliJ IDEA and select:

**File → New → Project → Jakarta EE**

| Setting | Value |
|---|---|
| Name | `dmit2015-etl-process-dwpubssales` |
| Location | Your existing DMIT2015 workbook repository |
| Language | Java |
| Template | REST Service |
| Application server | No application server |
| Build system | Maven |
| Group | `dmit2015` |
| Artifact | `dmit2015-etl-process-dwpubssales` |
| JDK | JDK 25 |

Create the project inside your existing workbook repository. Do not initialize a separate Git repository.

Click **Next**.

### Step 5.2 — Select Jakarta EE Dependencies

Select Jakarta EE 11 and the following specifications:

- Web Profile
- Batch (2.1.1)

Click **Create**.

### Step 5.3 — Configure pom.xml

Replace the existing `pom.xml` with the following:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">

    <modelVersion>4.0.0</modelVersion>

    <groupId>dmit2015</groupId>
    <artifactId>dmit2015-etl-process-dwpubssales</artifactId>
    <version>1.0-SNAPSHOT</version>
    <name>dmit2015-etl-process-dwpubssales</name>
    <packaging>war</packaging>

    <properties>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <maven.compiler.source>25</maven.compiler.source>
        <maven.compiler.target>25</maven.compiler.target>
        <junit.version>6.1.2</junit.version>
    </properties>

    <dependencies>

        <!-- Jakarta EE 11 Web Profile -->
        <dependency>
            <groupId>jakarta.platform</groupId>
            <artifactId>jakarta.jakartaee-web-api</artifactId>
            <version>11.0.0</version>
            <scope>provided</scope>
        </dependency>

        <!-- Jakarta Batch -->
        <dependency>
            <groupId>jakarta.batch</groupId>
            <artifactId>jakarta.batch-api</artifactId>
            <version>2.1.1</version>
            <scope>provided</scope>
        </dependency>

        <!-- CDI injection support -->
        <dependency>
            <groupId>jakarta.inject</groupId>
            <artifactId>jakarta.inject-api</artifactId>
            <version>2.0.1</version>
            <scope>provided</scope>
        </dependency>

        <!-- Jakarta Mail -->
        <dependency>
            <groupId>jakarta.mail</groupId>
            <artifactId>jakarta.mail-api</artifactId>
            <version>2.1.5</version>
        </dependency>

        <!-- MicroProfile Config -->
        <dependency>
            <groupId>org.eclipse.microprofile.config</groupId>
            <artifactId>microprofile-config-api</artifactId>
            <version>3.1</version>
        </dependency>

        <!-- Lombok -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <version>1.18.46</version>
            <scope>provided</scope>
        </dependency>

        <!-- Hibernate ORM -->
        <dependency>
            <groupId>org.hibernate.orm</groupId>
            <artifactId>hibernate-core</artifactId>
            <version>7.4.5.Final</version>
        </dependency>

        <dependency>
            <groupId>org.hibernate.orm</groupId>
            <artifactId>hibernate-spatial</artifactId>
            <version>7.4.5.Final</version>
        </dependency>

        <!-- Microsoft SQL Server JDBC Driver -->
        <dependency>
            <groupId>com.microsoft.sqlserver</groupId>
            <artifactId>mssql-jdbc</artifactId>
            <version>13.4.0.jre11</version>
        </dependency>

        <!-- JUnit -->
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter-api</artifactId>
            <version>${junit.version}</version>
            <scope>test</scope>
        </dependency>

        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter-engine</artifactId>
            <version>${junit.version}</version>
            <scope>test</scope>
        </dependency>

    </dependencies>

    <build>
        <plugins>

            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.15.0</version>
            </plugin>

            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-war-plugin</artifactId>
                <version>3.4.0</version>
            </plugin>

            <plugin>
                <groupId>org.wildfly.plugins</groupId>
                <artifactId>wildfly-maven-plugin</artifactId>
                <version>6.0.1.Final</version>

                <configuration>

                    <discover-provisioning-info>
                        <version>41.0.0.Final</version>

                        <excludedArchives>
                            <archive>hibernate-core-7.4.5.Final.jar</archive>
                        </excludedArchives>

                        <suggest>true</suggest>
                        <verbose>true</verbose>
                    </discover-provisioning-info>

                    <bootableJar>true</bootableJar>
                    <name>ROOT.war</name>

                    <debug>true</debug>
                    <debugPort>8787</debugPort>
                    <debugSuspend>false</debugSuspend>

                </configuration>
            </plugin>

        </plugins>
    </build>

</project>
```

Reload the Maven project.

The new dependency for this lesson is `jakarta.batch-api`, which provides the APIs required to implement and manage batch jobs.

### Step 5.4 — Create Java Packages

Under `src/main/java`, create the following packages:

```text
common.batch
common.producer
dmit2015.batch
dmit2015.config
```

## 6. Download SQL Scripts and Set Up the Databases

### Step 6.1 — Download the SQL Scripts

Download and extract the following archive from Brightspace:

`PubsEtlProcessSqlScriptFiles.zip`

Create the following directory in your project:

`src/main/resources/data/sql`

Copy all 13 extracted SQL files into this directory.

```text
src/main/resources/data/sql/
├── InstPubs.sql
├── Create DWPubsSales Script.sql
├── pubs-etl-drop-foreign-keys.sql
├── pubs-etl-truncate-tables.sql
├── pubs-etl-fill-DimAuthors.sql
├── pubs-etl-fill-DimStores.sql
├── pubs-etl-fill-DimPublishers.sql
├── pubs-etl-fill-DimDates.sql
├── pubs-etl-add-null-date-lookup-values.sql
├── pubs-etl-fill-DimTitles.sql
├── pubs-etl-fill-FactTitleAuthors.sql
├── pubs-etl-fill-FactSales.sql
└── pubs-etl-add-foreign-keys.sql
```

Our batchlet will access these files as classpath resources.

### Step 6.2 — Start SQL Server

Using the Ubuntu VM terminal, execute:

```bash
podman start dmit2015-sqlserver
```

Verify that the container is running:

```bash
podman ps
```

### Step 6.3 — Connect IntelliJ IDEA to SQL Server

1. Open **View → Tool Windows → Database**.
2. Click **+ → Data Source → Microsoft SQL Server**.
3. Configure the following settings:

| Setting | Value |
|---|---|
| Name | `DWPubsSales` |
| Connection type | default |
| Host | `localhost` |
| Port | `1433` |
| Authentication | User & Password |
| User | `user2015` |
| Password | Your course SQL Server password |
| Database | `master` |

4. Download missing driver files if prompted.
5. Under the Advanced tab, set `trustServerCertificate` to `true` if required.
6. Click **Test Connection**, then **OK**.

### Step 6.4 — Create the Pubs Database

The `InstPubs.sql` script creates the source database and populates it with sample data.

1. Right-click your SQL Server data source.
2. Select **SQL Scripts → Run SQL Script**.
3. Select `src/main/resources/data/sql/InstPubs.sql`.
4. Execute the complete script.

**Important:** This script recreates the Pubs database if it already exists. Only execute it against your designated classroom database environment.

### Step 6.5 — Create the DWPubsSales Database

1. Open the SQL query console connected to `master` and execute:

```sql
CREATE DATABASE DWPubsSales;
```

2. Open the data source properties and change the **Database** field from `master` to `DWPubsSales`.
3. Click **Test Connection**, then **OK**.
4. Open a new query console connected to `DWPubsSales`.
5. Open `src/main/resources/data/sql/Create DWPubsSales Script.sql`.
6. Select all the SQL statements starting from `CREATE TABLE [dbo].[DimStores]` to the end of the file.
7. Copy and paste the selected SQL into the new query console, select all the pasted statements and press **Ctrl+Enter**.

### Step 6.6 — Verify the Source Data

In the query console, execute:

```sql
SELECT TOP 5 * FROM pubs.dbo.authors;
SELECT TOP 5 * FROM pubs.dbo.stores;
SELECT TOP 5 * FROM pubs.dbo.publishers;
SELECT TOP 5 * FROM pubs.dbo.titles;
SELECT TOP 5 * FROM pubs.dbo.sales;
```

**Expected result:** Each query returns sample records.

### Step 6.7 — Verify the Warehouse Tables

Execute:

```sql
SELECT 'DimAuthors' AS TableName, COUNT(*) AS [RowCount]
FROM DWPubsSales.dbo.DimAuthors
UNION ALL
SELECT 'DimStores', COUNT(*) FROM DWPubsSales.dbo.DimStores
UNION ALL
SELECT 'DimPublishers', COUNT(*) FROM DWPubsSales.dbo.DimPublishers
UNION ALL
SELECT 'DimDates', COUNT(*) FROM DWPubsSales.dbo.DimDates
UNION ALL
SELECT 'DimTitles', COUNT(*) FROM DWPubsSales.dbo.DimTitles
UNION ALL
SELECT 'FactTitlesAuthors', COUNT(*) FROM DWPubsSales.dbo.FactTitlesAuthors
UNION ALL
SELECT 'FactSales', COUNT(*) FROM DWPubsSales.dbo.FactSales;
```

**Expected result:**

| TableName | RowCount |
|---|---:|
| DimAuthors | 0 |
| DimStores | 0 |
| DimPublishers | 0 |
| DimDates | 1827 |
| DimTitles | 0 |
| FactTitlesAuthors | 0 |
| FactSales | 0 |

We will execute this query again in README 3 after running the batch job.

**Important:** Only `InstPubs.sql` and `Create DWPubsSales Script.sql` are executed manually. The remaining 11 ETL scripts will be executed automatically through Jakarta Batch.

## 7. Configure the Application Database Connection

Our batchlet will use an EntityManager to execute SQL statements against DWPubsSales.

### Step 7.1 — Create ApplicationConfig.java

Create the following class:

`src/main/java/dmit2015/config/ApplicationConfig.java`

```java
package dmit2015.config;

import jakarta.annotation.sql.DataSourceDefinition;
import jakarta.enterprise.context.ApplicationScoped;

@DataSourceDefinition(
        name = "java:app/datasources/MSSQLServerDWPubsSalesDS",
        className = "com.microsoft.sqlserver.jdbc.SQLServerDataSource",
        url = "jdbc:sqlserver://localhost:1433;databaseName=DWPubsSales;TrustServerCertificate=true",
        user = "user2015",
        password = "REPLACE_WITH_LOCAL_DATABASE_PASSWORD"
)
@ApplicationScoped
public class ApplicationConfig {
}
```

Use the hostname, port, database name, username and password from the SQL Server connection configured in Step 6.3, with the database changed to DWPubsSales as in Step 6.5.


### Step 7.2 — Update persistence.xml

Open:

`src/main/resources/META-INF/persistence.xml`

Replace its content with:

```xml
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<persistence xmlns="https://jakarta.ee/xml/ns/persistence"
             xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
             xsi:schemaLocation="https://jakarta.ee/xml/ns/persistence https://jakarta.ee/xml/ns/persistence/persistence_3_2.xsd"
             version="3.2">

    <persistence-unit name="mssql-dwpubsales-jpa-pu"
                      transaction-type="JTA">

        <jta-data-source>java:app/datasources/MSSQLServerDWPubsSalesDS</jta-data-source>

        <properties>
            <property name="hibernate.dialect"
                      value="org.hibernate.dialect.SQLServerDialect"/>

            <property name="jakarta.persistence.schema-generation.database.action"
                      value="none"/>

            <property name="hibernate.jdbc.batch_size"
                      value="50"/>
        </properties>

    </persistence-unit>
</persistence>
```

The persistence unit references the data source defined in `ApplicationConfig.java`.

Our reusable batchlet will use this persistence unit to execute the ETL scripts.

## 8. Configure REST

Open the generated `HelloApplication.java` class and update the application path:

```java
@ApplicationPath("/restapi")
```

Retain the generated package declaration and remaining code.

Keep the existing `HelloResource.java` and generated CDI 4.1 `beans.xml` files.

## 9. Connection to Assignment 8

Assignment 8 follows the same ETL architecture demonstrated in this practice exercise.

| Component | Classroom Practice | Assignment 8 |
|---|---|---|
| Source database | Pubs | Northwind |
| Data warehouse | DWPubsSales | DWNorthwindOrders |
| Processing | Batchlets | Batchlets |
| ETL workflow | Ordered SQL scripts | Ordered SQL scripts |
| Execution | REST API | REST API |
| Monitoring | JobOperator | JobOperator |
| Completion email | Lesson 33 | Required |

Refer to Brightspace for the official Assignment 8 requirements.

## Next Steps

Continue to **Lesson 32 — README 2: Implementing the Jakarta Batch ETL Process**.

We will implement:

1. LoggerProducer.
2. A reusable multi-line SQL batchlet.
3. Job XML containing all 11 ETL steps.
4. BatchJobResource REST API.

We will use the DMIT2015 IntelliJ file templates wherever applicable.

---

**End of Lesson 32 — README 1**