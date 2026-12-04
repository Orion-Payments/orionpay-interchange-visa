package orionpay.interchange.visa.incoming.application.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/jobs/launch")
@RequiredArgsConstructor
public class JobLauncherController {

    private final JobLauncher jobLauncher;

    // Injetamos o Job específico que queremos executar usando seu nome de bean
    @Qualifier("visaOutgoingClearingJob")
    private final Job visaOutgoingClearingJob;

    @PostMapping("/outgoing-clearing")
    public ResponseEntity<String> launchOutgoingClearingJob() {
        log.info(">>> Requisição REST recebida para iniciar o 'visaOutgoingClearingJob'.");
        try {
            // Usamos um timestamp para garantir que cada execução do Job seja única
            JobParameters jobParameters = new JobParametersBuilder()
                    .addLong("startTime", System.currentTimeMillis())
                    .toJobParameters();

            jobLauncher.run(visaOutgoingClearingJob, jobParameters);

            return ResponseEntity.ok("Job 'visaOutgoingClearingJob' iniciado com sucesso.");

        } catch (Exception e) {
            log.error("### Erro ao tentar iniciar o 'visaOutgoingClearingJob'. Causa: {}", e.getMessage());
            return ResponseEntity.internalServerError()
                    .body("Erro ao iniciar o job: " + e.getMessage());
        }
    }
}
