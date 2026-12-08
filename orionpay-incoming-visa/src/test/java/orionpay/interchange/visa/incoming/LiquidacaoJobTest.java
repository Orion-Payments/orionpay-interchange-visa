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
 * FIN-15 (ADR 0004 do merchant-service): a liquidação da Visa (layout Base II em gateway-visa/tools/base2/LAYOUT.md:
 * TC 50 por venda, TC 46 VSS-110 com cabeçalho e valores do dia, TC 92 nas posições oficiais) casa com a venda real pelo ARN que a OrionPay mandou na
 * compensação (visa_clearing_sent). Valor igual: MATCHED com o id da venda; valor diferente ou liquidação repetida:
 * DISPUTED; ARN desconhecido: UNMATCHED_VISA. Trailer ou resumo VSS-110 que não confere não concilia nada.
 */
class LiquidacaoJobTest extends InterchangePostgresTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 5);
    private static final String ARN_DESCONHECIDO = "24987656339900000000017";

    @Autowired private JobLauncher jobLauncher;
    @Autowired @Qualifier("visaSettlementJob") private Job liquidacao;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void limpar() {
        jdbc.execute("""
                TRUNCATE visa_interchange.visa_reconciliation_history, visa_interchange.visa_settlement_master,
                         visa_interchange.visa_file_control, visa_interchange.audit_log_base,
                         visa_interchange.visa_clearing_sent, core.transaction CASCADE""");
    }

    @Test
    void conciliaCadaLiquidacaoComAVendaRealPeloArn() throws Exception {
        UUID casa = venda("120513000001", "A1B2C3", "150.50", arn(1));
        UUID divergente = venda("120513000002", "D4E5F6", "10.00", arn(2));

        Path arquivo = arquivo("visa_settlement_20261205_a.txt", List.of(
                tc50(arn(1), "A1B2C3", 15050, 181),
                tc50(arn(2), "D4E5F6", 1100, 13),          // Visa liquidou R$ 11,00; a venda foi de R$ 10,00
                tc50(ARN_DESCONHECIDO, "Z9Z9Z9", 5000, 60), // venda que a OrionPay não mandou
                tc50(arn(1), "A1B2C3", 15050, 181)));      // a mesma venda liquidada de novo

        assertThat(rodar(arquivo).getStatus()).isEqualTo(BatchStatus.COMPLETED);

        List<Map<String, Object>> linhas = jdbc.queryForList("""
                SELECT rrn_number, arn, transaction_id_orionpay, reconciliation_status, amount_gross, amount_interchange,
                       settlement_date, date_transaction, auth_code
                  FROM visa_interchange.visa_settlement_master ORDER BY id""");
        assertThat(linhas).hasSize(4);

        Map<String, Object> primeira = linhas.get(0);
        assertThat(primeira.get("reconciliation_status")).isEqualTo("MATCHED");
        assertThat(primeira.get("transaction_id_orionpay")).isEqualTo(casa.toString());
        assertThat(primeira.get("arn")).isEqualTo(arn(1));
        assertThat(primeira.get("rrn_number")).isEqualTo("120513000001"); // vem da compensação, pelo ARN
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
        venda("120513000010", "P7Q8R9", "99.90", arn(10));
        Path arquivo = arquivo("visa_settlement_20261205_b.txt", List.of(tc50(arn(10), "P7Q8R9", 9990, 120)));

        rodar(arquivo);
        JobExecution segunda = rodar(arquivo);

        assertThat(segunda.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM visa_interchange.visa_settlement_master", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void trailerQueNaoConfereNaoConciliaNada() throws Exception {
        venda("120513000020", "S1T2U3", "50.00", arn(20));
        List<String> detalhes = List.of(tc50(arn(20), "S1T2U3", 5000, 60));
        List<String> linhas = new ArrayList<>();
        linhas.add(cabecalho());
        linhas.addAll(detalhes);
        linhas.addAll(vss110(1, 5000, 60));
        linhas.add(trailer(9999, 2, 5)); // trailer diz 2 liquidações / R$ 99,99; o arquivo tem 1 / R$ 50,00
        Path arquivo = INBOX.getParent().resolve("visa_settlement_20261205_c.txt");
        Files.write(arquivo, linhas);

        assertThat(rodar(arquivo).getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(nadaConciliado()).isTrue();
    }

    @Test
    void resumoVss110QueNaoConfereComAsVendasNaoConciliaNada() throws Exception {
        venda("120513000030", "V1W2X3", "50.00", arn(30));
        List<String> linhas = new ArrayList<>();
        linhas.add(cabecalho());
        linhas.add(tc50(arn(30), "V1W2X3", 5000, 60));
        linhas.addAll(vss110(1, 5000, 10)); // VSS-110 diz intercâmbio de R$ 0,10 (líquido R$ 49,90); o TC 50 diz R$ 0,60
        linhas.add(trailer(5000, 1, 5));
        Path arquivo = INBOX.getParent().resolve("visa_settlement_20261205_d.txt");
        Files.write(arquivo, linhas);

        assertThat(rodar(arquivo).getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(nadaConciliado()).isTrue();
    }

    // ---------------------------------------------------------------- layout (LAYOUT.md)

    /** ARN válido: '2' + BIN 498765 + YDDD 6339 + sequência + Luhn. */
    private static String arn(long sequencia) {
        String base = "2" + "498765" + "6339" + String.format("%011d", sequencia);
        return base + luhn(base);
    }

    private static String luhn(String numero) {
        int soma = 0;
        for (int i = 0; i < numero.length(); i++) {
            int d = numero.charAt(numero.length() - 1 - i) - '0';
            if (i % 2 == 0) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            soma += d;
        }
        return String.valueOf((10 - soma % 10) % 10);
    }

    private static String cabecalho() {
        return linha("90" + "400000" + "26339");
    }

    private static String tc50(String arn, String autorizacao, long brutoCentavos, long intercambioCentavos) {
        return linha("50" + "0" + "0" + "4350870000002776" + arn + num(brutoCentavos, 12) + "986"
                + num(intercambioCentavos, 12) + autorizacao + "1205" + "20261206" + "1" + "00");
    }

    /** TC 46: TCR 0 (cabeçalho do relatório VSS-110, liquidação em 06/12/2026 = 2026340) + TCR 1 (valores). */
    private static List<String> vss110(long quantidade, long brutoCentavos, long intercambioCentavos) {
        String tcr0 = linha("46" + "0" + "0" + "498765" + "400000" + "0000498765" + "001" + "2026340" + " " + " ".repeat(7)
                + " ".repeat(14) + "V" + "2" + "110" + "  " + " ".repeat(10) + " ".repeat(15) + " " + " "
                + " ".repeat(18) + " ".repeat(18) + " " + " ".repeat(10) + " " + " ".repeat(4) + "986" + "986" + "986");
        String tcr1 = linha("46" + "0" + "1" + num(quantidade, 9) + num(brutoCentavos, 15) + num(intercambioCentavos, 15)
                + num(brutoCentavos - intercambioCentavos, 15) + "C");
        return List.of(tcr0, tcr1);
    }

    /** TC 92: 31-42 quantidade de liquidações, 102-116 soma dos brutos (posições oficiais do trailer). */
    private static String trailer(long totalCentavos, long quantidade, long registros) {
        return linha("92" + "0" + "0" + "400000" + "26339" + num(0, 15) + num(quantidade, 12) + "000001"
                + num(registros, 12) + num(0, 6) + " ".repeat(8) + num(quantidade + 2, 9) + num(0, 18)
                + num(totalCentavos, 15) + num(0, 45));
    }

    private static String num(long v, int tamanho) {
        return String.format("%0" + tamanho + "d", v);
    }

    private static String linha(String conteudo) {
        return String.format("%-168s", conteudo);
    }

    private Path arquivo(String nome, List<String> detalhes) throws Exception {
        long bruto = detalhes.stream().mapToLong(l -> Long.parseLong(l.substring(43, 55))).sum();
        long intercambio = detalhes.stream().mapToLong(l -> Long.parseLong(l.substring(58, 70))).sum();
        List<String> linhas = new ArrayList<>();
        linhas.add(cabecalho());
        linhas.addAll(detalhes);
        linhas.addAll(vss110(detalhes.size(), bruto, intercambio));
        linhas.add(trailer(bruto, detalhes.size(), detalhes.size() + 4));
        Path arquivo = INBOX.getParent().resolve(nome); // fora da pasta observada pelo Camel: o teste dispara o job
        Files.write(arquivo, linhas);
        return arquivo;
    }

    /** Venda aprovada que foi na compensação com o ARN informado. */
    private UUID venda(String rrn, String autorizacao, String valor, String arn) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO core.transaction (id, amount, auth_code, authorization_code, rrn, card_bin, card_brand, card_last_four,
                                              product_type, status, merchant_id, created_at)
                VALUES (?, ?, ?, ?, ?, '435087', 'VISA', '2776', 'CREDIT_A_VISTA', 'APPROVED', ?, ?)""",
                id, new BigDecimal(valor), autorizacao, autorizacao, rrn, UUID.randomUUID(),
                Timestamp.valueOf(LocalDateTime.of(DIA, java.time.LocalTime.NOON)));
        jdbc.update("""
                INSERT INTO visa_interchange.visa_clearing_sent (transaction_id, file_name, rrn, auth_code, amount, arn)
                VALUES (?, 'visa_clearing_20261205_220000000.txt', ?, ?, ?, ?)""",
                id, rrn, autorizacao, new BigDecimal(valor), arn);
        return id;
    }

    private boolean nadaConciliado() {
        return jdbc.queryForObject("""
                SELECT count(*) FROM visa_interchange.visa_settlement_master WHERE reconciliation_status = 'MATCHED'""",
                Integer.class) == 0
                && List.of("FAILED_INTEGRITY", "FAILED").contains(
                jdbc.queryForObject("SELECT status_name FROM visa_interchange.visa_file_control", String.class));
    }

    private JobExecution rodar(Path arquivo) throws Exception {
        return jobLauncher.run(liquidacao, new JobParametersBuilder()
                .addString("fileName", arquivo.toAbsolutePath().toString())
                .addLong("time", System.nanoTime())
                .toJobParameters());
    }
}
