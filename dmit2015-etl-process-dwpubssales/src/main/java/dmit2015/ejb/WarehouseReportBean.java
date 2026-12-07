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