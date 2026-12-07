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
            "rafatbin2@gmail.com";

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