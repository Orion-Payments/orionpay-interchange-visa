package orionpay.interchange.visa.incoming.application.batch.clearing;

import orionpay.interchange.visa.incoming.application.batch.exception.InvalidTransactionDataException;
import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Layout do arquivo de compensação (OrionPay → Visa). Contrato com o simulador Visa:
 * gateway-visa/tools/base2/LAYOUT.md. Mudou aqui, mude lá e os testes dos dois lados.
 */
public final class ClearingLayout {

    public static final int LINE_LENGTH = 168;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private ClearingLayout() {
    }

    /** TCR 90: 1-2 "90", 3-12 id da adquirente, 13-20 data do arquivo. */
    public static String header(String acquirerId, LocalDate fileDate) {
        return line("90" + text(acquirerId, 10) + fileDate.format(DATE));
    }

    /** TC 05, uma por venda. Falta de dado obrigatório lança {@link InvalidTransactionDataException} (a venda é pulada). */
    public static String sale(ClearingSale s) {
        require(s.amount() != null, s, "valor");
        require(notBlank(s.authorizationCode()), s, "código de autorização");
        require(notBlank(s.rrn()), s, "RRN");
        require(notBlank(s.cardBin()) && notBlank(s.cardLastFour()), s, "BIN ou final do cartão");
        require(s.createdAt() != null, s, "data da venda");
        return line("05" + text(s.id().toString(), 36) + text(s.cardBin(), 6) + text(s.cardLastFour(), 4)
                + number(cents(s.amount()), 12) + text(s.authorizationCode(), 6) + text(s.rrn(), 12)
                + s.createdAt().toLocalDate().format(DATE) + text(s.productType(), 16)
                + number(Math.max(1, s.installments()), 2));
    }

    /** TCR 92: 1-2 "92", 3-10 quantidade, 11-25 soma em centavos. */
    public static String trailer(long count, long totalCents) {
        return line("92" + number(count, 8) + number(totalCents, 15));
    }

    public static long cents(BigDecimal amount) {
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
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
