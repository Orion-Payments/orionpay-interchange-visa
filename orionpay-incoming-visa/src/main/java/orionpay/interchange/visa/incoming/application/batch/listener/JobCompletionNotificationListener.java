package orionpay.interchange.visa.incoming.application.batch.listener;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class JobCompletionNotificationListener implements JobExecutionListener {

    @Override
    public void beforeJob(JobExecution jobExecution) {
        log.info(">>> O JOB {} ESTÁ PRESTES A SER INICIADO.", jobExecution.getJobInstance().getJobName());
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        if (jobExecution.getStatus() == BatchStatus.COMPLETED) {
            log.info("✅✅✅ O JOB {} FOI CONCLUÍDO COM SUCESSO. ✅✅✅", jobExecution.getJobInstance().getJobName());
        } else if (jobExecution.getStatus() == BatchStatus.FAILED) {
            log.error("🔥🔥🔥 O JOB {} FALHOU. 🔥🔥🔥 Verifique os logs de erro para mais detalhes.", jobExecution.getJobInstance().getJobName());
        }
    }
}
