package orionpay.interchange.visa.incoming.application.batch.reader;

import orionpay.interchange.visa.domain.model.outgoing.TransactionEntity;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.BeanPropertyRowMapper;

import javax.sql.DataSource;

@Configuration
public class OutgoingReaderConfig {

    @Bean
    public JdbcPagingItemReader<TransactionEntity> capturedVisaTransactionReader(DataSource dataSource) throws Exception {
        return new JdbcPagingItemReaderBuilder<TransactionEntity>()
                .name("capturedVisaTransactionReader")
                .dataSource(dataSource)
                .queryProvider(createQueryProvider(dataSource))
                .rowMapper(new BeanPropertyRowMapper<>(TransactionEntity.class))
                .pageSize(1000)
                .build();
    }

    private PagingQueryProvider createQueryProvider(DataSource dataSource) throws Exception {
        SqlPagingQueryProviderFactoryBean provider = new SqlPagingQueryProviderFactoryBean();
        provider.setDataSource(dataSource);
        // ** CORREÇÃO: Adicionando aliases para garantir o mapeamento correto **
        provider.setSelectClause(
                "SELECT " +
                "id, " +
                "amount, " +
                "auth_code AS authCode, " +
                "card_bin AS cardBin, " +
                "card_brand AS cardBrand, " +
                "card_last_four AS cardLastFour, " +
                "status, " +
                "merchant_id AS merchantId, " +
                "created_at AS createdAt"
        );
        provider.setFromClause("FROM core.transaction");
        provider.setWhereClause("WHERE status = 'APPROVED' AND card_brand = 'VISA'");
        provider.setSortKey("id");
        return provider.getObject();
    }
}
