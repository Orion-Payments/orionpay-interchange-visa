package orionpay.interchange.visa.incoming.application.ammf;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Cadastro de lojistas na Visa (AMMF, TC 50) do lado da adquirente: o arquivo que a OrionPay manda (TC 90, cinco TCRs
 * por lojista, TC 91/92) e a leitura do retorno da Visa (ID aceito, RJ recusado). Contrato em
 * gateway-visa/tools/base2/LAYOUT.md ("Cadastro de lojistas"); o simulador lê com o mesmo layout
 * (visanet-admin-backend, AmmfLayout).
 */
public final class AmmfLayout {

    public static final int LINE = 168;
    public static final String VISA_BIN = "400000";
    public static final String SERVICE = "AMMF03";
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    /** Lojista como vai para a Visa (CNPJ como código na adquirente e Card Acceptor ID, igual ao DE 42 e ao TC 05). */
    public record Merchant(String document, String legalName, String street, String city, String state,
                           String zipCode, String mcc, LocalDate dateSigned) {
    }

    /** Resposta da Visa para um lojista. */
    public record Answer(String merchantId, boolean accepted, String visaAmmfId, List<String> reasons) {
    }

    private static final String[] REASONS = {
            "CIB da adquirente inválido", "Business ID inválido", "Código do lojista na adquirente ausente",
            "Nome fantasia ausente", "Razão social ausente", "CNPJ/CPF inválido", "Endereço ausente", "Cidade ausente",
            "UF inválida", "CEP inválido", "País inválido", "MCC inválido ou ausente", "BIN inválido",
            "Card Acceptor ID ausente", "ID do agregador inválido", "Nome do agregador inválido",
            "Tipo do agregador inválido", "Nome Base II ausente", "Tipo de pessoa inválido",
            "Nome corporativo inválido", "Data de credenciamento inválida"};

    private AmmfLayout() {
    }

    public static String file(String acquirerBin, String businessId, LocalDate date, List<Merchant> merchants) {
        List<String> lines = new ArrayList<>();
        lines.add(line("90" + txt(acquirerBin, 6) + yyddd(date)));
        for (Merchant m : merchants) lines.addAll(tc50(acquirerBin, businessId, m));
        int n = merchants.size(), tcrs = n * 5;
        lines.add(trailer("91", acquirerBin, date, n, tcrs + 1, num(1, 8), n + 1));
        lines.add(trailer("92", acquirerBin, date, n, tcrs + 3, " ".repeat(8), n + 2));
        return String.join("\n", lines) + "\n";
    }

    static List<String> tc50(String acquirerBin, String businessId, Merchant m) {
        String doc = digits(m.document());
        String name = ascii(m.legalName());
        String tcr0 = line("50" + "0" + "0" + VISA_BIN + txt(acquirerBin, 6) + SERVICE + " ".repeat(15) + "  " + " "
                + "000" + "   " + txt(acquirerBin, 6) + txt(businessId, 8) + txt(doc, 30) + " ".repeat(10)
                + " ".repeat(34) + " ".repeat(34));
        String tcr1 = line("50" + "0" + "1" + txt(name, 75) + txt(name, 75) + txt(doc, 14));
        String tcr2 = line("50" + "0" + "2" + txt(ascii(m.street()), 60) + " ".repeat(60) + txt(ascii(m.city()), 29)
                + txt(ascii(m.state()), 2) + txt(digits(m.zipCode()), 10) + "076");
        String tcr3 = line("50" + "0" + "3" + txt(m.mcc() == null ? "" : m.mcc(), 4) + "0".repeat(36) + "0"
                + " ".repeat(8) + " ".repeat(25) + " " + txt(name, 25) + (doc.length() == 11 ? "1" : "0")
                + " ".repeat(55) + (m.dateSigned() == null ? " ".repeat(8) : m.dateSigned().format(YYYYMMDD)));
        String tcr4 = line("50" + "0" + "4" + txt(acquirerBin, 6) + txt(doc, 15)
                + ("000000" + " ".repeat(15)).repeat(6) + " ".repeat(17));
        return List.of(tcr0, tcr1, tcr2, tcr3, tcr4);
    }

    /** Lê o retorno da Visa: um registro ID ou RJ por lojista (VMSG 47-48), com o código do lojista em 63-92. */
    public static List<Answer> parseReturn(String text) {
        List<Answer> answers = new ArrayList<>();
        for (String raw : text.lines().toList()) {
            if (!raw.startsWith("50")) continue;
            String l = raw.length() >= LINE ? raw : raw + " ".repeat(LINE - raw.length());
            String type = l.substring(46, 48);
            String merchantId = l.substring(62, 92).trim();
            if (type.equals("ID")) {
                answers.add(new Answer(merchantId, true, l.substring(92, 107).trim(), List.of()));
            } else if (type.equals("RJ")) {
                List<String> reasons = new ArrayList<>();
                for (int i = 0; i < REASONS.length; i++) {
                    if (l.charAt(92 + i) == '1') reasons.add(REASONS[i]);
                }
                answers.add(new Answer(merchantId, false, null, reasons));
            }
        }
        return answers;
    }

    private static String trailer(String code, String bin, LocalDate d, int count, long tcrs, String centerBatch, long tx) {
        return line(code + "0" + "0" + txt(bin, 6) + yyddd(d) + num(0, 15) + num(count, 12) + num(1, 6) + num(tcrs, 12)
                + num(0, 6) + centerBatch + num(tx, 9) + num(0, 18) + num(0, 15) + num(0, 45) + " ".repeat(7));
    }

    static String ascii(String v) {
        if (v == null) return "";
        return Normalizer.normalize(v, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^\\x20-\\x7E]", " ").toUpperCase(Locale.ROOT).trim();
    }

    private static String digits(String v) {
        return v == null ? "" : v.replaceAll("\\D", "");
    }

    private static String txt(String v, int n) {
        String s = v == null ? "" : v;
        return s.length() >= n ? s.substring(0, n) : s + " ".repeat(n - s.length());
    }

    private static String num(long v, int n) {
        String s = Long.toString(v);
        return "0".repeat(Math.max(0, n - s.length())) + s;
    }

    private static String yyddd(LocalDate d) {
        return String.format("%02d%03d", d.getYear() % 100, d.getDayOfYear());
    }

    private static String line(String c) {
        if (c.length() > LINE) throw new IllegalArgumentException("linha AMMF com " + c.length() + " caracteres");
        return c + " ".repeat(LINE - c.length());
    }
}
