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
 * Layout do arquivo de compensação (OrionPay → Visa) no formato do Base II: TC 90, TC 05 (TCR 0 e TCR 1), TC 91 e
 * TC 92, 168 posições por registro. Posições do TC 05 TCR 0 de fontes públicas (a especificação oficial só é entregue a
 * membros credenciados): contrato e marcas [confirmar]/[simulação] em gateway-visa/tools/base2/LAYOUT.md.
 * Mudou aqui, mude lá e os testes dos dois lados.
 */
public final class ClearingLayout {

    public static final int LINE_LENGTH = 168;
    public static final String CURRENCY_BRL = "986";
    private static final DateTimeFormatter MMDD = DateTimeFormatter.ofPattern("MMdd");

    private ClearingLayout() {
    }

    /** TC 90: 1-2 "90", 3-8 BIN da adquirente, 9-13 data de processamento YYDDD. */
    public static String header(String acquirerBin, LocalDate processingDate) {
        return line("90" + text(acquirerBin, 6) + yyddd(processingDate));
    }

    /**
     * TC 05 TCR 0 (venda) + TCR 1 (parcelas, produto e RRN, [simulação]). Falta de dado obrigatório lança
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
        String tcr0 = line("05" + "0" + "0"
                + maskedAccount(s.cardBin(), s.cardLastFour()) + "000" + " " + " " + " "
                + arn + text(businessId, 8)
                + s.createdAt().toLocalDate().format(MMDD)
                + number(cents, 12) + CURRENCY_BRL + number(cents, 12) + CURRENCY_BRL
                + text(ascii(s.merchantName()), 25) + text(ascii(s.merchantCity()), 13) + "BR " + text(mcc, 4)
                + text(digits(s.merchantZip()), 5) + text(ascii(s.merchantState()), 3)
                + " " + " " + "1" + "00" + " " + " "
                + text(s.authorizationCode(), 6) + "5" + " " + cardholderIdMethod(s.entryMode()) + " "
                + posEntryMode(s.entryMode()) + yddd(processingDate) + "0");
        String tcr1 = line("05" + "0" + "1" + number(Math.max(1, s.installments()), 2) + text(s.productType(), 16)
                + text(s.rrn(), 12));
        return tcr0 + "\n" + tcr1;
    }

    /** TC 91 (lote) ou TC 92 (arquivo): BIN, data, soma, quantidade de vendas, lote e quantidade de TCRs. */
    public static String trailer(String code, String acquirerBin, LocalDate processingDate, long totalCents, long count, long tcrs) {
        return line(code + text(acquirerBin, 6) + yyddd(processingDate) + number(totalCents, 15) + number(count, 12)
                + "000001" + number(tcrs, 12));
    }

    /** ARN: "2" + BIN (6) + YDDD (4) + sequência (11) + dígito de Luhn. */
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

    /** POS entry mode [confirmar]: 07 aproximação, 05 chip, 90 tarja, 01 digitada. */
    static String posEntryMode(String entryMode) {
        String m = entryMode == null ? "" : entryMode.toUpperCase(Locale.ROOT);
        if (m.startsWith("CONTACTLESS")) return "07";
        if (m.startsWith("CHIP") || m.equals("EMV")) return "05";
        if (m.startsWith("MAG") || m.equals("SWIPE")) return "90";
        if (m.startsWith("MANUAL") || m.startsWith("ECOMMERCE")) return "01";
        return "00";
    }

    /** Método de identificação do portador [confirmar]: 2 senha, 4 sem verificação. */
    static String cardholderIdMethod(String entryMode) {
        return entryMode != null && entryMode.toUpperCase(Locale.ROOT).contains("PIN") ? "2" : "4";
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

    private static String line(String content) {
        if (content.length() > LINE_LENGTH) {
            throw new IllegalArgumentException("linha com " + content.length() + " caracteres");
        }
        return String.format("%-" + LINE_LENGTH + "s", content);
    }
}
