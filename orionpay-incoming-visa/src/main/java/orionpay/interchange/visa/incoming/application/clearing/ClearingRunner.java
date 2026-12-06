package orionpay.interchange.visa.incoming.application.clearing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Dispara a compensação: no corte do dia ({@code orionpay.interchange.visa.clearing.cron}, padrão 22h; "-" desliga)
 * ou sob demanda pelo controller REST. O JobLauncher padrão é síncrono: o resultado já vem com o arquivo gerado.
 */
@Slf4j
@Component
public class ClearingRunner {

    public record Result(String status, long sales, String file) {
    }

    private final JobLauncher jobLauncher;
    private final Job visaOutgoingClearingJob;

    public ClearingRunner(JobLauncher jobLauncher, @Qualifier("visaOutgoingClearingJob") Job visaOutgoingClearingJob) {
        this.jobLauncher = jobLauncher;
        this.visaOutgoingClearingJob = visaOutgoingClearingJob;
    }

    public synchronized Result run() throws Exception {
        JobExecution execution = jobLauncher.run(visaOutgoingClearingJob, new JobParametersBuilder()
                .addLong("startTime", System.currentTimeMillis())
                .toJobParameters());
        var context = execution.getExecutionContext();
        return new Result(execution.getStatus().name(),
                context.containsKey("clearingCount") ? context.getLong("clearingCount") : 0,
                context.containsKey("clearingFile") ? context.getString("clearingFile") : "");
    }

    @Scheduled(cron = "${orionpay.interchange.visa.clearing.cron:0 0 22 * * *}")
    public void scheduled() {
        try {
            Result result = run();
            log.info("Compensação do corte: {} ({} vendas) {}", result.status(), result.sales(), result.file());
        } catch (Exception e) {
            log.error("Compensação do corte falhou; as vendas entram na próxima execução.", e);
        }
    }
}
