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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compensação no layout do Base II (TC 90, TC 05 com TCR 0, 1, 2 BRA e 5, TC 91, TC 92), conferido com um sistema
 * certificado (gateway-visa/tools/base2/LAYOUT.md). Cada venda leva um ARN de 23 dígitos, gravado em visa_clearing_sent: é por ele
 * que a liquidação da Visa volta. FIN-14: um gerador só, lendo core.transaction, sem alterar a venda.
 */
class CompensacaoJobTest extends InterchangePostgresTest {

    @Autowired private JobLauncher jobLauncher;
    @Autowired @Qualifier("visaOutgoingClearingJob") private Job compensacao;
    @Autowired private JdbcTemplate jdbc;

    private UUID lojista;

    @BeforeEach
    void limpar() throws IOException {
        jdbc.execute("TRUNCATE visa_interchange.visa_clearing_sent, core.transaction, ops.settlement_entry, core.merchant, core.merchant_address");
        try (Stream<Path> arquivos = Files.list(OUTBOX)) {
            for (Path p : arquivos.toList()) Files.delete(p);
        }
        lojista = UUID.randomUUID();
        jdbc.update("INSERT INTO core.merchant (id, legal_name, document, mcc) VALUES (?, 'Atacado Orion LTDA', '12.345.678/0001-95', '5812')", lojista);
        jdbc.update("INSERT INTO core.merchant_address (id, merchant_id, city, state, zip_code, is_main_address) VALUES (?, ?, 'São Paulo', 'SP', '01310100', true)",
                UUID.randomUUID(), lojista);
    }

    @Test
    void apresentaCadaVendaVisaAprovadaUmaVez_noLayoutBaseII() throws Exception {
        UUID parcelada = venda("APPROVED", "VISA", "120513000001", "A1B2C3", "150.50", "CREDIT_PARCELADO", "CONTACTLESS_PIN");
        jdbc.update("INSERT INTO ops.settlement_entry (id, transaction_id, total_installments) VALUES (?, ?, 3)",
                UUID.randomUUID(), parcelada);
        UUID debito = venda("APPROVED", "VISA", "120513000002", "D4E5F6", "10.00", "DEBIT", "MANUAL");
        UUID estornada = venda("REVERSED", "VISA", "120513000003", "G7H8I9", "20.00", "DEBIT", "CONTACTLESS");
        UUID semRrn = venda("APPROVED", "VISA", null, "J1K2L3", "30.00", "DEBIT", "CONTACTLESS");
        UUID outraBandeira = venda("APPROVED", "MASTERCARD", "120513000005", "M4N5O6", "40.00", "DEBIT", "CONTACTLESS");

        assertThat(rodar().getStatus()).isEqualTo(BatchStatus.COMPLETED);

        List<Path> arquivos = arquivosGerados();
        assertThat(arquivos).hasSize(1);
        assertThat(arquivos.get(0).getFileName().toString()).matches("visa_clearing_\\d{8}_\\d{6,}\\.txt");
        List<String> linhas = Files.readAllLines(arquivos.get(0));
        // cabeçalho + 2 vendas x (TCR 0, 1, 2 BRA e 5) + TC 91 + TC 92
        assertThat(linhas).hasSize(11).allSatisfy(l -> assertThat(l).hasSize(168));

        String hoje = LocalDate.now().format(DateTimeFormatter.ofPattern("yyDDD"));
        String hojeYddd = hoje.substring(1);
        assertThat(linhas.get(0)).startsWith("90" + "498765" + hoje);

        String arnParcelada = jdbc.queryForObject("SELECT arn FROM visa_interchange.visa_clearing_sent WHERE transaction_id = ?", String.class, parcelada);
        assertThat(arnParcelada).hasSize(23).startsWith("2" + "498765" + hojeYddd);
        assertThat(luhnValido(arnParcelada)).isTrue();

        String tcr0 = linhas.stream().filter(l -> l.startsWith("0500") && l.substring(26, 49).equals(arnParcelada)).findFirst().orElseThrow();
        assertThat(tcr0.substring(4, 20)).isEqualTo("4350870000002776");   // conta mascarada
        assertThat(tcr0.substring(20, 23)).isEqualTo("000");
        assertThat(tcr0.substring(49, 57)).isEqualTo("10000001");           // Business ID
        assertThat(tcr0.substring(57, 61)).isEqualTo("1205");               // data da compra MMDD
        assertThat(tcr0.substring(61, 73)).isEqualTo("000000000000");       // valor de destino: a Visa preenche
        assertThat(tcr0.substring(73, 76)).isEqualTo("   ");
        assertThat(tcr0.substring(76, 88)).isEqualTo("000000015050");       // valor de origem
        assertThat(tcr0.substring(88, 91)).isEqualTo("986");
        assertThat(tcr0.substring(91, 116).trim()).isEqualTo("ATACADO ORION LTDA");
        assertThat(tcr0.substring(116, 129).trim()).isEqualTo("SAO PAULO");  // sem acento: o arquivo é ASCII
        assertThat(tcr0.substring(129, 132)).isEqualTo("BR ");
        assertThat(tcr0.substring(132, 136)).isEqualTo("5812");             // MCC do cadastro do lojista (DB-19)
        assertThat(tcr0.substring(136, 141)).isEqualTo("01310");
        assertThat(tcr0.substring(141, 144)).isEqualTo("SP ");
        assertThat(tcr0.charAt(146)).isEqualTo('1');                        // uso
        assertThat(tcr0.substring(147, 149)).isEqualTo("00");               // motivo
        assertThat(tcr0.charAt(149)).isEqualTo('8');                        // liquidação doméstica
        assertThat(tcr0.substring(151, 157)).isEqualTo("A1B2C3");           // autorização
        assertThat(tcr0.charAt(157)).isEqualTo('5');                        // terminal lê chip
        assertThat(tcr0.charAt(159)).isEqualTo('2');                        // portador identificado por senha
        assertThat(tcr0.substring(161, 163)).isEqualTo("07");               // aproximação
        assertThat(tcr0.substring(163, 167)).isEqualTo("0000");             // data central: a Visa preenche

        String tcr1 = linhas.get(linhas.indexOf(tcr0) + 1);
        assertThat(tcr1.substring(0, 4)).isEqualTo("0501");
        assertThat(tcr1.substring(16, 22)).isEqualTo("000000");             // referência de chargeback
        assertThat(tcr1.substring(80, 95)).isEqualTo("12345678000195 ");    // Card Acceptor ID (CNPJ)
        assertThat(tcr1.substring(95, 103)).isEqualTo("POS-ORIO");          // Terminal ID (DE 41)
        assertThat(tcr1.substring(130, 132)).isEqualTo("03");               // parcelas

        String tcr2 = linhas.get(linhas.indexOf(tcr0) + 2);
        assertThat(tcr2.substring(0, 4)).isEqualTo("0502");
        assertThat(tcr2.substring(16, 19)).isEqualTo("BR ");
        assertThat(tcr2.substring(22, 25)).isEqualTo("027");                // crédito: liquida em 27 dias
        assertThat(tcr2.substring(39, 41)).isEqualTo("11");                 // parcelado lojista, 1ª parcela
        assertThat(tcr2.substring(41, 46)).isEqualTo("99003");              // 99000 + 3 parcelas
        assertThat(tcr2.substring(47, 62)).isEqualTo("012345678000195");    // CNPJ

        String tcr5 = linhas.get(linhas.indexOf(tcr0) + 3);
        assertThat(tcr5.substring(0, 4)).isEqualTo("0505");
        assertThat(tcr5.substring(19, 31)).isEqualTo("000000015050");       // valor autorizado
        assertThat(tcr5.substring(31, 34)).isEqualTo("986");
        assertThat(tcr5.substring(34, 36)).isEqualTo("00");                 // resposta da autorização
        assertThat(tcr5.charAt(166)).isEqualTo('C');                        // funding source: crédito

        String arnDebito = jdbc.queryForObject("SELECT arn FROM visa_interchange.visa_clearing_sent WHERE transaction_id = ?", String.class, debito);
        String tcr0Debito = linhas.stream().filter(l -> l.startsWith("0500") && l.substring(26, 49).equals(arnDebito)).findFirst().orElseThrow();
        assertThat(tcr0Debito.substring(161, 163)).isEqualTo("01");         // digitada
        assertThat(tcr0Debito.charAt(159)).isEqualTo('4');                  // cartão não presente
        String tcr2Debito = linhas.get(linhas.indexOf(tcr0Debito) + 2);
        assertThat(tcr2Debito.substring(22, 25)).isEqualTo("000");          // débito: liquida no dia
        assertThat(tcr2Debito.substring(39, 46)).isEqualTo("00     ");      // à vista
        assertThat(linhas.get(linhas.indexOf(tcr0Debito) + 3).charAt(166)).isEqualTo('D');
        assertThat(arnDebito).isNotEqualTo(arnParcelada);

        String lote = linhas.get(9);
        String arquivo = linhas.get(10);
        for (String trailer : List.of(lote, arquivo)) {
            assertThat(trailer.substring(2, 4)).isEqualTo("00");
            assertThat(trailer.substring(4, 15)).isEqualTo("498765" + hoje);
            assertThat(trailer.substring(15, 30)).isEqualTo("000000000000000");  // valor de destino: em branco
            assertThat(trailer.substring(30, 42)).isEqualTo("000000000002");     // vendas
            assertThat(trailer.substring(42, 48)).isEqualTo("000001");           // lote
            assertThat(trailer.substring(101, 116)).isEqualTo("000000000016050"); // soma (valor de origem)
        }
        assertThat(lote).startsWith("91");
        assertThat(lote.substring(48, 60)).isEqualTo("000000000009");       // 8 TCRs das vendas + o trailer
        assertThat(lote.substring(66, 74)).isEqualTo("00000001");
        assertThat(lote.substring(74, 83)).isEqualTo("000000003");
        assertThat(arquivo).startsWith("92");
        assertThat(arquivo.substring(48, 60)).isEqualTo("000000000011");    // + cabeçalho e trailer do lote
        assertThat(arquivo.substring(74, 83)).isEqualTo("000000004");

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
        venda("APPROVED", "VISA", "120513000010", "P7Q8R9", "99.90", "CREDIT_A_VISTA", "CONTACTLESS");

        rodar();
        rodar(); // segunda rodada: nada novo

        assertThat(arquivosGerados()).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM visa_interchange.visa_clearing_sent", Integer.class)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- helpers

    private UUID venda(String status, String bandeira, String rrn, String autorizacao, String valor, String produto, String entrada) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO core.transaction (id, amount, auth_code, authorization_code, rrn, card_bin, card_brand, card_last_four,
                                              product_type, status, merchant_id, created_at, source_entry_mode, source_terminal_sn)
                VALUES (?, ?, ?, ?, ?, '435087', ?, '2776', ?, ?, ?, ?, ?, 'POS-ORION-992')""",
                id, new BigDecimal(valor), autorizacao, autorizacao, rrn, bandeira, produto, status, lojista,
                Timestamp.valueOf(LocalDateTime.of(2026, 12, 5, 14, 30)), entrada);
        return id;
    }

    private static boolean luhnValido(String numero) {
        int soma = 0;
        for (int i = 0; i < numero.length(); i++) {
            int d = numero.charAt(numero.length() - 1 - i) - '0';
            if (i % 2 == 1) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            soma += d;
        }
        return soma % 10 == 0;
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
