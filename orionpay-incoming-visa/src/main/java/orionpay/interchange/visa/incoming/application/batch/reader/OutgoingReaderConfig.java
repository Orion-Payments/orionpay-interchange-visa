package orionpay.interchange.visa.incoming.application.batch.reader;

import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.util.UUID;

/**
 * Vendas que entram na compensação (FIN-14): aprovadas, Visa, com RRN e ainda não apresentadas.
 * core.transaction é do merchant-service: aqui só se lê. O envio fica em visa_interchange.visa_clearing_sent.
 * Venda estornada não está mais APPROVED e fica fora; venda sem RRN (anterior à V9 do merchant) não casaria na
 * liquidação e também fica fora.
 */
@Configuration
public class OutgoingReaderConfig {

    @Bean
    public JdbcPagingItemReader<ClearingSale> capturedVisaTransactionReader(DataSource dataSource) throws Exception {
        return new JdbcPagingItemReaderBuilder<ClearingSale>()
                .name("capturedVisaTransactionReader")
                .dataSource(dataSource)
                .queryProvider(createQueryProvider(dataSource))
                .rowMapper((rs, n) -> {
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    return new ClearingSale(
                            rs.getObject("id", UUID.class),
                            rs.getBigDecimal("amount"),
                            rs.getString("authorization_code"),
                            rs.getString("rrn"),
                            rs.getString("card_bin"),
                            rs.getString("card_last_four"),
                            rs.getString("product_type"),
                            rs.getInt("installments"),
                            createdAt == null ? null : createdAt.toLocalDateTime());
                })
                .pageSize(1000)
                .saveState(false)
                .build();
    }

    private PagingQueryProvider createQueryProvider(DataSource dataSource) throws Exception {
        SqlPagingQueryProviderFactoryBean provider = new SqlPagingQueryProviderFactoryBean();
        provider.setDataSource(dataSource);
        provider.setSelectClause("""
                SELECT t.id, t.amount, COALESCE(t.authorization_code, t.auth_code) AS authorization_code, t.rrn,
                       t.card_bin, t.card_last_four, t.product_type, t.created_at,
                       COALESCE((SELECT max(s.total_installments) FROM ops.settlement_entry s WHERE s.transaction_id = t.id), 1)
                           AS installments""");
        provider.setFromClause("FROM core.transaction t");
        provider.setWhereClause("""
                WHERE t.status = 'APPROVED'
                  AND t.card_brand = 'VISA'
                  AND t.rrn IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM visa_interchange.visa_clearing_sent c WHERE c.transaction_id = t.id)""");
        provider.setSortKey("id");
        return provider.getObject();
    }
}
