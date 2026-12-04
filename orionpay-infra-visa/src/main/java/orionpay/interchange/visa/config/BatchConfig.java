package orionpay.interchange.visa.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.PostgresPagingQueryProvider;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.transform.LineAggregator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

import orionpay.interchange.visa.dto.BaseIIRecord;
import orionpay.interchange.visa.model.Transaction;
import orionpay.interchange.visa.processor.ClearingTrailerManager; // Importar o novo gerenciador
import orionpay.interchange.visa.processor.TransactionToClearingProcessor; // Importar o novo processador
import orionpay.interchange.visa.properties.BaseIIProperties;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableBatchProcessing
public class BatchConfig {

    private static final Logger log = LoggerFactory.getLogger(BatchConfig.class);

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;
    private final TransactionToClearingProcessor transactionToClearingProcessor; // Novo processador
    private final ClearingTrailerManager clearingTrailerManager; // Novo gerenciador de trailer
    private final BaseIIProperties baseIIProperties;

    public BatchConfig(JobRepository jobRepository,
                       PlatformTransactionManager transactionManager,
                       DataSource dataSource,
                       TransactionToClearingProcessor transactionToClearingProcessor, // Injetar novo processador
                       ClearingTrailerManager clearingTrailerManager, // Injetar novo gerenciador
                       BaseIIProperties baseIIProperties) {
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.dataSource = dataSource;
        this.transactionToClearingProcessor = transactionToClearingProcessor;
        this.clearingTrailerManager = clearingTrailerManager;
        this.baseIIProperties = baseIIProperties;
    }

    @Bean
    public Job visaClearingJob(Step visaClearingStep) {
        return new JobBuilder("visaClearingJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .start(visaClearingStep)
                .build();
    }

    @Bean
    public Step visaClearingStep(
            JdbcPagingItemReader<Transaction> reader,
            FlatFileItemWriter<BaseIIRecord> writer) {
        return new StepBuilder("visaClearingStep", jobRepository)
                .<Transaction, BaseIIRecord>chunk(1000, transactionManager) // Chunk size of 1000
                .reader(reader)
                .processor(transactionToClearingProcessor) // Usar o novo processador
                .writer(writer)
                .listener(clearingTrailerManager) // Registrar o ClearingTrailerManager como StepExecutionListener
                .taskExecutor(taskExecutor()) // Use virtual threads
                .build();
    }

    @Bean
    @StepScope // Make reader step-scoped to use job parameters
    public JdbcPagingItemReader<Transaction> reader(
            @Value("#{jobParameters['processingDate']}") String processingDateStr) {

        LocalDate processingDate = LocalDate.parse(processingDateStr, DateTimeFormatter.ISO_LOCAL_DATE);
        
        // Use configurable cut-off hour and minute
        LocalDateTime startDateTime = processingDate.minusDays(1).atTime(baseIIProperties.getCutOffHour(), baseIIProperties.getCutOffMinute(), 0);
        LocalDateTime endDateTime = processingDate.atTime(baseIIProperties.getCutOffHour(), baseIIProperties.getCutOffMinute(), 59); // End of the minute

        log.info("Configuring JdbcPagingItemReader for processingDate: {}, startDateTime: {}, endDateTime: {}",
                processingDateStr, startDateTime, endDateTime);

        Map<String, Object> parameterValues = new HashMap<>();
        parameterValues.put("startDateTime", startDateTime);
        parameterValues.put("endDateTime", endDateTime);

        return new JdbcPagingItemReaderBuilder<Transaction>()
                .name("visaClearingItemReader")
                .dataSource(dataSource)
                .queryProvider(pagingQueryProvider())
                .parameterValues(parameterValues)
                .rowMapper((rs, rowNum) -> new Transaction(
                        rs.getString("id"), // Corrigido para ler como String (UUID)
                        rs.getString("response_code"),
                        rs.getBigDecimal("amount"),
                        rs.getString("merchant_id"),
                        rs.getString("terminal_id"),
                        rs.getString("nsu_adquirer"),
                        rs.getTimestamp("created_at").toLocalDateTime()
                ))
                .pageSize(1000) // Page size for reader
                .build();
    }

    @Bean
    public PagingQueryProvider pagingQueryProvider() {
        PostgresPagingQueryProvider queryProvider = new PostgresPagingQueryProvider();
        queryProvider.setSelectClause("id, response_code, amount, merchant_id, terminal_id, nsu_adquirer, created_at");
        queryProvider.setFromClause("from switch.transactions");
        queryProvider.setWhereClause("where response_code = '00' and created_at >= :startDateTime and created_at <= :endDateTime");
        Map<String, org.springframework.batch.item.database.Order> sortKeys = new HashMap<>();
        sortKeys.put("created_at", org.springframework.batch.item.database.Order.ASCENDING);
        sortKeys.put("id", org.springframework.batch.item.database.Order.ASCENDING);
        queryProvider.setSortKeys(sortKeys);
        return queryProvider;
    }

    @Bean
    @StepScope // Make writer step-scoped
    public FlatFileItemWriter<BaseIIRecord> writer() { // Removidos os @Value para totalAmount e recordCount

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd");
        String filename = "visa_clearing_" + LocalDate.now().format(formatter) + ".txt";
        String filePath = baseIIProperties.getOutputDirectory() + "/" + filename;

        log.info("Configuring FlatFileItemWriter. Output file path: {}", filePath);

        return new FlatFileItemWriterBuilder<BaseIIRecord>()
                .name("visaClearingItemWriter")
                .resource(new FileSystemResource(filePath))
                .lineAggregator(baseIILineAggregator())
                .headerCallback(writer -> {
                    // Header: Date (YYYYMMDD), Acquirer ID, filled with spaces to lineLength
                    String headerDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                    String header = String.format("HEADER%s%s", headerDate, baseIIProperties.getAcquirerId());
                    String formattedHeader = String.format("%-" + baseIIProperties.getLineLength() + "s", header);
                    writer.write(formattedHeader);
                    log.info("FlatFileItemWriter - Header written: {}", formattedHeader);
                })
                .footerCallback(clearingTrailerManager) // Usar o ClearingTrailerManager como callback do footer
                .build();
    }

    @Bean
    public LineAggregator<BaseIIRecord> baseIILineAggregator() {
        return BaseIIRecord::formattedRecord;
    }

    @Bean
    public TaskExecutor taskExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("spring_batch_virtual_thread-");
        executor.setVirtualThreads(true);
        return executor;
    }
}
