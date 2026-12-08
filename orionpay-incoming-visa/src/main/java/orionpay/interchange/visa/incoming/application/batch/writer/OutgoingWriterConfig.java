package orionpay.interchange.visa.incoming.application.batch.writer;

import orionpay.interchange.visa.incoming.application.batch.clearing.ClearingFile;
import orionpay.interchange.visa.incoming.application.batch.clearing.ClearingLayout;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingRecord;
import orionpay.interchange.visa.properties.BaseIIProperties;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.database.JdbcBatchItemWriter;
import org.springframework.batch.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.support.CompositeItemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Escrita da compensação (FIN-14): o arquivo (cabeçalho, uma linha por venda, trailer com os totais) e o registro do
 * envio em visa_interchange.visa_clearing_sent, no mesmo chunk. A venda do merchant-service não é alterada.
 * O arquivo é transacional (as linhas só vão para o disco no commit do chunk) e não é criado se não houver venda.
 */
@Configuration
public class OutgoingWriterConfig {

    @Bean
    @StepScope
    public ClearingFile clearingFile(BaseIIProperties properties,
                                     @Value("#{jobParameters['fileName']}") String requestedName) {
        return new ClearingFile(properties.getOutputDirectory(), requestedName, LocalDateTime.now());
    }

    @Bean
    @StepScope
    public CompositeItemWriter<ClearingRecord> compositeClearingWriter(
            ClearingFile clearingFile,
            FlatFileItemWriter<ClearingRecord> outgoingClearingFileWriter,
            JdbcBatchItemWriter<ClearingRecord> clearingSentWriter) {
        ItemWriter<ClearingRecord> totals = chunk -> chunk.forEach(r -> clearingFile.add(r.amountCents()));
        CompositeItemWriter<ClearingRecord> writer = new CompositeItemWriter<>();
        writer.setDelegates(List.of(outgoingClearingFileWriter, clearingSentWriter, totals));
        return writer;
    }

    @Bean
    @StepScope
    public FlatFileItemWriter<ClearingRecord> outgoingClearingFileWriter(ClearingFile clearingFile,
                                                                         BaseIIProperties properties) {
        return new FlatFileItemWriterBuilder<ClearingRecord>()
                .name("outgoingClearingFileWriter")
                .resource(new FileSystemResource(clearingFile.getPath()))
                .lineAggregator(ClearingRecord::formattedLines)
                .headerCallback(w -> w.write(ClearingLayout.header(properties.getAcquirerBin(), LocalDate.now())))
                // Um lote por arquivo: TC 91 (lote) e TC 92 (arquivo); contagens em ClearingLayout.batchTrailer/fileTrailer
                .footerCallback(w -> {
                    long count = clearingFile.getCount().get();
                    long total = clearingFile.getTotalCents().get();
                    long tcrs = count * ClearingRecord.TCRS_PER_SALE;
                    w.write(ClearingLayout.batchTrailer(properties.getAcquirerBin(), LocalDate.now(), total, count, tcrs));
                    w.write("\n");
                    w.write(ClearingLayout.fileTrailer(properties.getAcquirerBin(), LocalDate.now(), total, count, tcrs));
                })
                .lineSeparator("\n")
                .shouldDeleteIfEmpty(true)
                .transactional(true)
                .build();
    }

    @Bean
    @StepScope
    public JdbcBatchItemWriter<ClearingRecord> clearingSentWriter(DataSource dataSource, ClearingFile clearingFile) {
        // Sem ON CONFLICT: duas execuções simultâneas apresentando a mesma venda falham no commit, em vez de
        // mandar a venda duas vezes para a bandeira.
        return new JdbcBatchItemWriterBuilder<ClearingRecord>()
                .dataSource(dataSource)
                .sql("""
                        INSERT INTO visa_interchange.visa_clearing_sent (transaction_id, file_name, rrn, auth_code, amount, arn)
                        VALUES (?, ?, ?, ?, ?, ?)""")
                .itemPreparedStatementSetter((r, ps) -> {
                    ps.setObject(1, r.transactionId());
                    ps.setString(2, clearingFile.getFileName());
                    ps.setString(3, r.rrn());
                    ps.setString(4, r.authorizationCode());
                    ps.setBigDecimal(5, r.amount());
                    ps.setString(6, r.arn());
                })
                .assertUpdates(true)
                .build();
    }
}
