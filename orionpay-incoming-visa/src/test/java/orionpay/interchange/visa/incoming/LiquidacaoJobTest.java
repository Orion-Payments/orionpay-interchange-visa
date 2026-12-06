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

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FIN-15 (ADR 0004 do merchant-service): a liquidação da Visa (TC 50, layout em gateway-visa/tools/base2/LAYOUT.md)
 * casa com a venda real de core.transaction por RRN + código de autorização. Valor igual: MATCHED com o id da venda;
 * valor diferente ou liquidação repetida: DISPUTED; RRN desconhecido: UNMATCHED_VISA. Arquivo com trailer que não
 * confere não concilia nada.
 */
class LiquidacaoJobTest extends InterchangePostgresTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 5);

    @Autowired private JobLauncher jobLauncher;
    @Autowired @Qualifier("visaSettlementJob") private Job liquidacao;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void limpar() {
        jdbc.execute("""
                TRUNCATE visa_interchange.visa_reconciliation_history, visa_interchange.visa_settlement_master,
                         visa_interchange.visa_file_control, visa_interchange.audit_log_base, core.transaction CASCADE""");
    }

    @Test
    void conciliaCadaLiquidacaoComAVendaReal() throws Exception {
        UUID casa = venda("120513000001", "A1B2C3", "150.50");
        UUID divergente = venda("120513000002", "D4E5F6", "10.00");

        Path arquivo = arquivo("visa_settlement_20261205_a.txt", List.of(
                tc50("120513000001", "A1B2C3", 15050, 181),
                tc50("120513000002", "D4E5F6", 1100, 13),     // Visa liquidou R$ 11,00; a venda foi de R$ 10,00
                tc50("900000000001", "Z9Z9Z9", 5000, 60),     // venda que a OrionPay não conhece
                tc50("120513000001", "A1B2C3", 15050, 181))); // a mesma venda liquidada de novo

        assertThat(rodar(arquivo).getStatus()).isEqualTo(BatchStatus.COMPLETED);

        List<Map<String, Object>> linhas = jdbc.queryForList("""
                SELECT rrn_number, transaction_id_orionpay, reconciliation_status, amount_gross, amount_interchange,
                       settlement_date, date_transaction, auth_code
                  FROM visa_interchange.visa_settlement_master ORDER BY id""");
        assertThat(linhas).hasSize(4);

        Map<String, Object> primeira = linhas.get(0);
        assertThat(primeira.get("reconciliation_status")).isEqualTo("MATCHED");
        assertThat(primeira.get("transaction_id_orionpay")).isEqualTo(casa.toString());
        assertThat((BigDecimal) primeira.get("amount_gross")).isEqualByComparingTo("150.50");
        assertThat((BigDecimal) primeira.get("amount_interchange")).isEqualByComparingTo("1.81");
        assertThat(primeira.get("settlement_date").toString()).isEqualTo("2026-12-06");
        assertThat(primeira.get("date_transaction").toString()).isEqualTo("2026-12-05");
        assertThat(primeira.get("auth_code")).isEqualTo("A1B2C3");

        assertThat(linhas.get(1).get("reconciliation_status")).isEqualTo("DISPUTED");
        assertThat(linhas.get(1).get("transaction_id_orionpay")).isEqualTo(divergente.toString());
        assertThat(linhas.get(2).get("reconciliation_status")).isEqualTo("UNMATCHED_VISA");
        assertThat(linhas.get(2).get("transaction_id_orionpay")).isNull();
        assertThat(linhas.get(3).get("reconciliation_status")).isEqualTo("DISPUTED");

        // uma só liquidação MATCHED por venda: é o que o settlement-service usa para liberar a parcela
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM visa_interchange.visa_settlement_master
                 WHERE transaction_id_orionpay = ? AND reconciliation_status = 'MATCHED'""", Integer.class, casa.toString()))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT reason FROM visa_interchange.visa_reconciliation_history", String.class))
                .hasSize(4)
                .anySatisfy(r -> assertThat(r).contains("Divergência de valor"))
                .anySatisfy(r -> assertThat(r).contains("duplicada"));
        assertThat(jdbc.queryForObject("SELECT status_name FROM visa_interchange.visa_file_control", String.class))
                .isEqualTo("COMPLETED");
    }

    @Test
    void mesmoArquivoProcessadoDuasVezesNaoDuplicaALiquidacao() throws Exception {
        venda("120513000010", "P7Q8R9", "99.90");
        Path arquivo = arquivo("visa_settlement_20261205_b.txt", List.of(tc50("120513000010", "P7Q8R9", 9990, 120)));

        rodar(arquivo);
        JobExecution segunda = rodar(arquivo);

        assertThat(segunda.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM visa_interchange.visa_settlement_master", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void trailerQueNaoConfereNaoConciliaNada() throws Exception {
        venda("120513000020", "S1T2U3", "50.00");
        List<String> linhas = new ArrayList<>(List.of(cabecalho(), tc50("120513000020", "S1T2U3", 5000, 60)));
        linhas.add(trailer(9999, 2)); // trailer diz 2 liquidações / R$ 99,99; o arquivo tem 1 / R$ 50,00
        Path arquivo = INBOX.getParent().resolve("visa_settlement_20261205_c.txt");
        Files.write(arquivo, linhas);

        assertThat(rodar(arquivo).getStatus()).isEqualTo(BatchStatus.FAILED);

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM visa_interchange.visa_settlement_master WHERE reconciliation_status = 'MATCHED'""",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT status_name FROM visa_interchange.visa_file_control", String.class))
                .isIn("FAILED_INTEGRITY", "FAILED");
    }

    // ---------------------------------------------------------------- layout TC 50 (LAYOUT.md)

    private static String cabecalho() {
        return linha("90" + " ".repeat(8) + "400000" + " ".repeat(3) + "20261205");
    }

    private static String tc50(String rrn, String autorizacao, long brutoCentavos, long intercambioCentavos) {
        return linha("50" + "435087" + "2776" + " ".repeat(18) + num(brutoCentavos, 12) + num(intercambioCentavos, 12)
                + autorizacao + rrn + "  " + "20261206" + "20261205" + "1" + "0000");
    }

    private static String trailer(long totalCentavos, long quantidade) {
        return linha("92" + " ".repeat(42) + num(totalCentavos, 12) + num(quantidade, 8));
    }

    private static String num(long v, int tamanho) {
        return String.format("%0" + tamanho + "d", v);
    }

    private static String linha(String conteudo) {
        return String.format("%-168s", conteudo);
    }

    private Path arquivo(String nome, List<String> detalhes) throws Exception {
        long total = detalhes.stream().mapToLong(l -> Long.parseLong(l.substring(30, 42))).sum();
        List<String> linhas = new ArrayList<>();
        linhas.add(cabecalho());
        linhas.addAll(detalhes);
        linhas.add(trailer(total, detalhes.size()));
        Path arquivo = INBOX.getParent().resolve(nome); // fora da pasta observada pelo Camel: o teste dispara o job
        Files.write(arquivo, linhas);
        return arquivo;
    }

    private UUID venda(String rrn, String autorizacao, String valor) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO core.transaction (id, amount, auth_code, authorization_code, rrn, card_bin, card_brand, card_last_four,
                                              product_type, status, merchant_id, created_at)
                VALUES (?, ?, ?, ?, ?, '435087', 'VISA', '2776', 'CREDIT_A_VISTA', 'APPROVED', ?, ?)""",
                id, new BigDecimal(valor), autorizacao, autorizacao, rrn, UUID.randomUUID(),
                Timestamp.valueOf(LocalDateTime.of(DIA, java.time.LocalTime.NOON)));
        return id;
    }

    private JobExecution rodar(Path arquivo) throws Exception {
        return jobLauncher.run(liquidacao, new JobParametersBuilder()
                .addString("fileName", arquivo.toAbsolutePath().toString())
                .addLong("time", System.nanoTime())
                .toJobParameters());
    }
}
