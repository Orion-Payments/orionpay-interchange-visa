package orionpay.interchange.visa.incoming.application.batch.clearing;

import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import orionpay.interchange.visa.incoming.application.batch.exception.InvalidTransactionDataException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Layout do arquivo de compensação (OrionPay → Visa) no formato do Base II: TC 90, TC 05 (TCR 0, 1, 2 BRA e 5), TC 91
 * e TC 92, 168 posições por registro. Posições e valores conferidos com um sistema de compensação Visa certificado
 * no Brasil (referência em gateway-visa/tools/base2/LAYOUT.md, que é o contrato com o simulador).
 * Mudou aqui, mude lá e os testes dos dois lados.
 */
public final class ClearingLayout {

    public static final int LINE_LENGTH = 168;
    public static final String CURRENCY_BRL = "986";
    /** Prazo de liquidação da Visa doméstica (TCR 2 BRA, settlement type): crédito em 27 dias, débito no dia. */
    static final String SETTLEMENT_TYPE_CREDIT = "027";
    static final String SETTLEMENT_TYPE_DEBIT = "000";
    private static final DateTimeFormatter MMDD = DateTimeFormatter.ofPattern("MMdd");

    private ClearingLayout() {
    }

    /** TC 90: 1-2 "90", 3-8 BIN da adquirente, 9-13 data de processamento YYDDD; o resto em branco. */
    public static String header(String acquirerBin, LocalDate processingDate) {
        return line("90" + text(acquirerBin, 6) + yyddd(processingDate));
    }

    /**
     * TC 05 de uma venda: TCR 0 (dados da venda), TCR 1 (estabelecimento, terminal e parcelas), TCR 2 BRA (dados
     * nacionais: prazo, parcelado e CNPJ) e TCR 5 (autorização e funding source). Falta de dado obrigatório lança
     * {@link InvalidTransactionDataException} (a venda é pulada).
     */
    public static String sale(ClearingSale s, String arn, String businessId, String mcc, LocalDate processingDate) {
        require(s.amount() != null, s, "valor");
        require(notBlank(s.authorizationCode()), s, "código de autorização");
        require(notBlank(s.rrn()), s, "RRN");
        require(notBlank(s.cardBin()) && notBlank(s.cardLastFour()), s, "BIN ou final do cartão");
        require(s.createdAt() != null, s, "data da venda");
        require(arn != null && arn.length() == 23, s, "ARN");

        long cents = cents(s.amount());
        return String.join("\n", tcr0(s, arn, businessId, mcc, cents), tcr1(s), tcr2Bra(s), tcr5(s, cents));
    }

    /** TCR 0: o valor vai no campo de origem; o de destino (e a moeda de destino) a Visa preenche. */
    private static String tcr0(ClearingSale s, String arn, String businessId, String mcc, long cents) {
        return line("05" + "0" + "0"
                + maskedAccount(s.cardBin(), s.cardLastFour()) + "000" + " " + " " + " "
                + arn + text(businessId, 8)
                + s.createdAt().toLocalDate().format(MMDD)
                + number(0, 12) + "   " + number(cents, 12) + CURRENCY_BRL
                + text(ascii(s.merchantName()), 25) + text(ascii(s.merchantCity()), 13) + "BR " + text(mcc, 4)
                + text(digits(s.merchantZip()), 5) + text(ascii(s.merchantState()), 3)
                + " " + " " + "1" + "00" + "8" + " "
                + text(s.authorizationCode(), 6) + "5" + " " + cardholderIdMethod(s.entryMode()) + " "
                + posEntryMode(s.entryMode()) + "0000" + "0");
    }

    /** TCR 1: Card Acceptor ID (CNPJ), Terminal ID (DE 41) e quantidade de parcelas (131-132). */
    private static String tcr1(ClearingSale s) {
        return line("05" + "0" + "1"
                + " " + "  " + " ".repeat(9) + "000000" + " " + " ".repeat(50) + "  " + "   " + " " + " "
                + text(digits(s.merchantDocument()), 15) + text(s.terminalId(), 8) + number(0, 12)
                + " " + " " + number(0, 6) + " " + " " + "0" + " " + " " + " " + " "
                + number(parcelado(s) ? s.installments() : 0, 2)
                + " ".repeat(25) + number(0, 9) + " " + " ");
    }

    /**
     * TCR 2 BRA: prazo de liquidação (23-25), parcelado (40-41 e 42-46) e CNPJ (48-62). Parcelado lojista: parcela + 10
     * e "99000" + quantidade de parcelas. A OrionPay apresenta a venda inteira uma vez, como a 1ª parcela (SIM-11).
     */
    private static String tcr2Bra(ClearingSale s) {
        String installmentCode = parcelado(s) ? "11" : "00";
        String specialMerchant = parcelado(s) ? String.valueOf(99000 + s.installments()) : "     ";
        return line("05" + "0" + "2"
                + " ".repeat(12) + "BR " + "   " + (debit(s) ? SETTLEMENT_TYPE_DEBIT : SETTLEMENT_TYPE_CREDIT)
                + number(0, 10) + "0000" + installmentCode + specialMerchant + " "
                + number(Long.parseLong("0" + digits(s.merchantDocument())), 15));
    }

    /** TCR 5: valor e moeda autorizados, resposta "00" e funding source (167): D débito, C crédito. */
    private static String tcr5(ClearingSale s, long cents) {
        return line("05" + "0" + "5"
                + number(0, 15) + number(cents, 12) + CURRENCY_BRL + "00" + "    " + " " + " " + "  " + "00" + "01" + " "
                + number(cents, 12) + " " + " ".repeat(14) + " " + "  " + "  " + " ".repeat(10)
                + number(0, 15) + " " + number(0, 8) + number(0, 8) + number(0, 12) + "  " + " ".repeat(6) + " "
                + "    " + " " + number(0, 16) + " " + (debit(s) ? "D" : "C") + " ");
    }

    /**
     * TC 91 (lote): soma dos valores no campo de origem (102-116), quantidade de vendas (31-42), lote 1 (43-48),
     * TCRs do lote mais o próprio trailer (49-60), lote do centro (67-74) e transações mais o trailer (75-83).
     */
    public static String batchTrailer(String acquirerBin, LocalDate processingDate, long totalCents, long count, long saleTcrs) {
        return trailer("91", acquirerBin, processingDate, totalCents, count, saleTcrs + 1, number(1, 8), count + 1);
    }

    /** TC 92 (arquivo): como o TC 91, contando também o cabeçalho e o trailer de lote (TCRs) e o lote (transações). */
    public static String fileTrailer(String acquirerBin, LocalDate processingDate, long totalCents, long count, long saleTcrs) {
        return trailer("92", acquirerBin, processingDate, totalCents, count, saleTcrs + 3, " ".repeat(8), count + 2);
    }

    private static String trailer(String code, String acquirerBin, LocalDate processingDate, long totalCents, long count,
                                  long tcrs, String centerBatchId, long transactions) {
        return line(code + "0" + "0" + text(acquirerBin, 6) + yyddd(processingDate) + number(0, 15)
                + number(count, 12) + number(1, 6) + number(tcrs, 12) + number(0, 6) + centerBatchId
                + number(transactions, 9) + number(0, 18) + number(totalCents, 15)
                + number(0, 15) + number(0, 15) + number(0, 15) + " ".repeat(7));
    }

    /** ARN: "2" (venda) + BIN (6) + YDDD (4) + sequência (11) + dígito de Luhn. */
    public static String arn(String acquirerBin, LocalDate processingDate, long sequence) {
        String base = "2" + text(acquirerBin, 6) + yddd(processingDate) + number(sequence, 11);
        return base + luhn(base);
    }

    public static long cents(BigDecimal amount) {
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** PAN não é guardado pela OrionPay: BIN + zeros + últimos 4, em 16 posições (LAYOUT.md, Convenções). */
    static String maskedAccount(String bin, String lastFour) {
        return bin.trim() + "0".repeat(16 - bin.trim().length() - lastFour.trim().length()) + lastFour.trim();
    }

    /** POS entry mode: 07 aproximação, 05 chip, 90 tarja, 01 digitada. */
    static String posEntryMode(String entryMode) {
        String m = entryMode == null ? "" : entryMode.toUpperCase(Locale.ROOT);
        if (m.startsWith("CONTACTLESS")) return "07";
        if (m.startsWith("CHIP") || m.equals("EMV")) return "05";
        if (m.startsWith("MAG") || m.equals("SWIPE")) return "90";
        if (m.startsWith("MANUAL") || m.startsWith("ECOMMERCE")) return "01";
        return "00";
    }

    /** Método de identificação do portador: 2 senha, 4 digitada (sem cartão presente), 1 nos demais. */
    static String cardholderIdMethod(String entryMode) {
        String m = entryMode == null ? "" : entryMode.toUpperCase(Locale.ROOT);
        if (m.contains("PIN")) return "2";
        if ("01".equals(posEntryMode(entryMode))) return "4";
        return "1";
    }

    static boolean debit(ClearingSale s) {
        return s.productType() != null && s.productType().toUpperCase(Locale.ROOT).startsWith("DEBIT");
    }

    static boolean parcelado(ClearingSale s) {
        return !debit(s) && s.installments() > 1;
    }

    static String yyddd(LocalDate d) {
        return String.format("%02d%03d", d.getYear() % 100, d.getDayOfYear());
    }

    static String yddd(LocalDate d) {
        return String.format("%01d%03d", d.getYear() % 10, d.getDayOfYear());
    }

    static String luhn(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            int d = digits.charAt(digits.length() - 1 - i) - '0';
            if (i % 2 == 0) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
        }
        return String.valueOf((10 - sum % 10) % 10);
    }

    /** O arquivo é ASCII: tira acentos e põe em maiúsculas ("São Paulo" → "SAO PAULO"). */
    static String ascii(String value) {
        if (value == null) return "";
        String noAccents = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.replaceAll("[^\\x20-\\x7E]", " ").toUpperCase(Locale.ROOT);
    }

    private static String digits(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }

    private static void require(boolean ok, ClearingSale s, String field) {
        if (!ok) {
            throw new InvalidTransactionDataException("Venda " + s.id() + " sem " + field + "; fica fora da compensação.");
        }
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }

    private static String text(String value, int size) {
        String v = value == null ? "" : value.trim();
        return String.format("%-" + size + "." + size + "s", v);
    }

    private static String number(long value, int size) {
        String v = Long.toString(value);
        if (value < 0 || v.length() > size) {
            throw new IllegalArgumentException("valor " + value + " não cabe em " + size + " dígitos");
        }
        return "0".repeat(size - v.length()) + v;
    }

    /** Cada registro tem exatamente 168 posições: conteúdo maior é erro de layout, menor é completado com espaços. */
    private static String line(String content) {
        if (content.length() > LINE_LENGTH) {
            throw new IllegalArgumentException("linha com " + content.length() + " caracteres");
        }
        return String.format("%-" + LINE_LENGTH + "s", content);
    }
}
