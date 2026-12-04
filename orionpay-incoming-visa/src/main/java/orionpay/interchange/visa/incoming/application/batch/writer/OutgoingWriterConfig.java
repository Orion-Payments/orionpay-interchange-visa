package orionpay.interchange.visa.incoming.application.batch.writer;

import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ExecutionContext;
import org.springframework.batch.item.ItemStreamWriter;
import org.springframework.batch.item.support.CompositeItemWriter;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.database.JdbcBatchItemWriter;
import org.springframework.batch.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

@Slf4j
@Configuration
public class OutgoingWriterConfig {

    @Bean
    public ItemStreamWriter<ClearingRecord> compositeClearingWriter(
            FlatFileItemWriter<ClearingRecord> outgoingClearingFileWriter,
            JdbcBatchItemWriter<ClearingRecord> transactionStatusUpdateWriter
    ) {
        final CompositeItemWriter<ClearingRecord> realWriter = new CompositeItemWriter<>();
        realWriter.setDelegates(Arrays.asList(outgoingClearingFileWriter, transactionStatusUpdateWriter));

        return new ItemStreamWriter<ClearingRecord>() {
            @Override
            public void open(ExecutionContext executionContext) {
                realWriter.open(executionContext);
            }

            @Override
            public void update(ExecutionContext executionContext) {
                realWriter.update(executionContext);
            }

            @Override
            public void close() {
                realWriter.close();
            }

            @Override
            public void write(Chunk<? extends ClearingRecord> chunk) throws Exception {
                try {
                    log.debug("Iniciando escrita do chunk com {} itens.", chunk.size());
                    realWriter.write(chunk);
                    log.debug("Chunk escrito com sucesso.");
                } catch (Throwable t) {
                    log.error("🔥🔥🔥 ERRO CATASTRÓFICO DURANTE A ESCRITA DO CHUNK (ItemWriter). 🔥🔥🔥");
                    log.error("CAUSA: {}", t.getClass().getName());
                    log.error("MENSAGEM: {}", t.getMessage());
                    log.error("STACK TRACE: ", t);
                    throw t;
                }
            }
        };
    }

    @Bean
    @StepScope
    public FlatFileItemWriter<ClearingRecord> outgoingClearingFileWriter(
            @Value("#{jobParameters['run.id']}") Long runId
    ) {
        return new FlatFileItemWriterBuilder<ClearingRecord>()
                .name("outgoingClearingFileWriter")
                .resource(new FileSystemResource("target/output/" + String.format("visa_clearing_outgoing_%s.txt", LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")))))
                .lineAggregator(ClearingRecord::formattedLine)
                .build();
    }

    @Bean
    public JdbcBatchItemWriter<ClearingRecord> transactionStatusUpdateWriter(DataSource dataSource) {
        return new JdbcBatchItemWriterBuilder<ClearingRecord>()
                .dataSource(dataSource)
                .sql("UPDATE core.transaction SET status = 'SETTLEMENT_SENT' WHERE id = CAST(:transactionId AS UUID)")
                .beanMapped()
                .build();
    }
}
