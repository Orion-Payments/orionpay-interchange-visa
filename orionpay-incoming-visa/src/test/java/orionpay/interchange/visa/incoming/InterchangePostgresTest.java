package orionpay.interchange.visa.incoming;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base dos testes do interchange com Postgres real: o schema visa_interchange do banco local (pg_dump) mais o
 * pedaço de core/ops que o interchange lê; as migrations do interchange rodam por cima pelo Flyway, como em produção.
 * Container único para todas as classes (padrão singleton do Testcontainers).
 */
@SpringBootTest(properties = {
        "spring.batch.job.enabled=false",
        "spring.batch.jdbc.initialize-schema=never",
        "orionpay.interchange.visa.clearing.cron=-",
        "orionpay.interchange.visa.baseii.acquirer-id=ORIONPAY01",
        "orionpay.interchange.visa.baseii.acquirer-bin=498765",
        "orionpay.interchange.visa.baseii.business-id=10000001",
        "orionpay.interchange.visa.baseii.default-mcc=5411",
        "visa.sftp.polling-delay=600000"
})
public abstract class InterchangePostgresTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("orion_payments")
            .withUsername("test")
            .withPassword("test")
            .withInitScript("schema-interchange-test.sql");

    static final Path OUTBOX;
    static final Path INBOX;

    static {
        POSTGRES.start();
        try {
            OUTBOX = Files.createTempDirectory("interchange-outbox");
            INBOX = Files.createTempDirectory("interchange-inbox");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("orionpay.interchange.visa.baseii.output-directory", OUTBOX::toString);
        registry.add("visa.sftp.local-dir", () -> "file:" + INBOX.toString().replace('\\', '/'));
    }
}
