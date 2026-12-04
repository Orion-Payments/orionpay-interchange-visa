package orionpay.interchange;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling; // Adicionado para o cron, se for usar

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@SpringBootApplication
@EnableScheduling // Habilita o agendamento, necessário se for usar o @Scheduled
public class OrionpayIncomingVisaApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrionpayIncomingVisaApplication.class, args);
    }

    @Bean
    public CommandLineRunner runVisaClearingJobOnStartup(JobLauncher jobLauncher, Job visaClearingJob) {
        return args -> {
            // Define a data de processamento para o dia atual.
            // Ajuste esta data se precisar testar com um dia específico.
            LocalDate processingDate = LocalDate.now(); 

            JobParameters jobParameters = new JobParametersBuilder()
                    .addString("processingDate", processingDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    .addLong("time", System.currentTimeMillis()) // Garante uma nova instância do Job a cada execução
                    .toJobParameters();

            System.out.println(">>> Iniciando o Job 'visaClearingJob' na inicialização com processingDate: " + processingDate);
            jobLauncher.run(visaClearingJob, jobParameters);
            System.out.println("<<< Job 'visaClearingJob' iniciado.");
        };
    }
}
