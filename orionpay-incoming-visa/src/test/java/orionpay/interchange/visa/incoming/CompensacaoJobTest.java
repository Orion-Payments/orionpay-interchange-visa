package orionpay.interchange.visa.incoming;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FIN-14 (ADR 0004 do merchant-service): um gerador de compensação só, lendo core.transaction, com RRN e código de
 * autorização no arquivo (layout em gateway-visa/tools/base2/LAYOUT.md), registrando o envio na tabela do próprio
 * interchange e sem alterar a venda do merchant-service.
 */
class CompensacaoJobTest extends InterchangePostgresTest {

    @Autowired private JobLauncher jobLauncher;
    @Autowired @Qualifier("visaOutgoingClearingJob") private Job compensacao;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void limpar() throws IOException {
        jdbc.execute("TRUNCATE visa_interchange.visa_clearing_sent, core.transaction, ops.settlement_entry");
        try (Stream<Path> arquivos = Files.list(OUTBOX)) {
            for (Path p : arquivos.toList()) Files.delete(p);
        }
    }

    @Test
    void apresentaCadaVendaVisaAprovadaComRrnUmaVez_semAlterarAVenda() throws Exception {
        UUID parcelada = venda("APPROVED", "VISA", "120513000001", "A1B2C3", "150.50", "CREDIT_PARCELADO");
        jdbc.update("INSERT INTO ops.settlement_entry (id, transaction_id, total_installments) VALUES (?, ?, 3)",
                UUID.randomUUID(), parcelada);
        UUID debito = venda("APPROVED", "VISA", "120513000002", "D4E5F6", "10.00", "DEBIT");
        UUID estornada = venda("REVERSED", "VISA", "120513000003", "G7H8I9", "20.00", "DEBIT");
        UUID semRrn = venda("APPROVED", "VISA", null, "J1K2L3", "30.00", "DEBIT");
        UUID outraBandeira = venda("APPROVED", "MASTERCARD", "120513000005", "M4N5O6", "40.00", "DEBIT");

        // When
        assertThat(rodar().getStatus()).isEqualTo(BatchStatus.COMPLETED);

        // Then: um arquivo, com cabeçalho, as duas vendas elegíveis e o trailer com os totais
        List<Path> arquivos = arquivosGerados();
        assertThat(arquivos).hasSize(1);
        assertThat(arquivos.get(0).getFileName().toString()).matches("visa_clearing_\\d{8}_\\d{6,}\\.txt");
        List<String> linhas = Files.readAllLines(arquivos.get(0));
        assertThat(linhas).hasSize(4).allSatisfy(l -> assertThat(l).hasSize(168));
        assertThat(linhas.get(0)).startsWith("90ORIONPAY01");

        String linhaParcelada = linhas.stream().filter(l -> l.substring(2, 38).equals(parcelada.toString())).findFirst().orElseThrow();
        assertThat(linhaParcelada.substring(0, 2)).isEqualTo("05");
        assertThat(linhaParcelada.substring(38, 44)).isEqualTo("435087");
        assertThat(linhaParcelada.substring(44, 48)).isEqualTo("2776");
        assertThat(linhaParcelada.substring(48, 60)).isEqualTo("000000015050");
        assertThat(linhaParcelada.substring(60, 66)).isEqualTo("A1B2C3");
        assertThat(linhaParcelada.substring(66, 78)).isEqualTo("120513000001");
        assertThat(linhaParcelada.substring(78, 86)).isEqualTo("20261205");
        assertThat(linhaParcelada.substring(86, 102).trim()).isEqualTo("CREDIT_PARCELADO");
        assertThat(linhaParcelada.substring(102, 104)).isEqualTo("03");
        assertThat(linhas.stream().filter(l -> l.startsWith("05")).map(l -> l.substring(2, 38)))
                .containsExactlyInAnyOrder(parcelada.toString(), debito.toString());

        String trailer = linhas.get(3);
        assertThat(trailer.substring(0, 2)).isEqualTo("92");
        assertThat(trailer.substring(2, 10)).isEqualTo("00000002");
        assertThat(trailer.substring(10, 25)).isEqualTo("000000000016050");

        // o envio fica registrado no interchange; a venda do merchant-service não muda
        assertThat(jdbc.queryForList("SELECT transaction_id FROM visa_interchange.visa_clearing_sent", UUID.class))
                .containsExactlyInAnyOrder(parcelada, debito);
        assertThat(jdbc.queryForObject("SELECT file_name FROM visa_interchange.visa_clearing_sent WHERE transaction_id = ?",
                String.class, parcelada)).isEqualTo(arquivos.get(0).getFileName().toString());
        assertThat(jdbc.queryForList("SELECT DISTINCT status FROM core.transaction WHERE id IN (?, ?)", String.class,
                parcelada, debito)).containsExactly("APPROVED");
        assertThat(List.of(estornada, semRrn, outraBandeira)).allSatisfy(id ->
                assertThat(jdbc.queryForObject("SELECT count(*) FROM visa_interchange.visa_clearing_sent WHERE transaction_id = ?",
                        Integer.class, id)).isZero());
    }

    @Test
    void naoReapresentaVendaJaEnviada() throws Exception {
        venda("APPROVED", "VISA", "120513000010", "P7Q8R9", "99.90", "CREDIT_A_VISTA");

        rodar();
        rodar(); // segunda rodada: nada novo

        assertThat(arquivosGerados()).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM visa_interchange.visa_clearing_sent", Integer.class)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- helpers

    private UUID venda(String status, String bandeira, String rrn, String autorizacao, String valor, String produto) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO core.transaction (id, amount, auth_code, authorization_code, rrn, card_bin, card_brand, card_last_four,
                                              product_type, status, merchant_id, created_at)
                VALUES (?, ?, ?, ?, ?, '435087', ?, '2776', ?, ?, ?, ?)""",
                id, new BigDecimal(valor), autorizacao, autorizacao, rrn, bandeira, produto, status, UUID.randomUUID(),
                Timestamp.valueOf(LocalDateTime.of(2026, 12, 5, 14, 30)));
        return id;
    }

    private JobExecution rodar() throws Exception {
        return jobLauncher.run(compensacao, new JobParametersBuilder()
                .addLong("startTime", System.nanoTime()).toJobParameters());
    }

    private List<Path> arquivosGerados() throws IOException {
        try (Stream<Path> arquivos = Files.list(OUTBOX)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".txt")).toList();
        }
    }
}
