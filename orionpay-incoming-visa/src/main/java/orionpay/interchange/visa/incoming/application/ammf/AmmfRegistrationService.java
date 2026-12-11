package orionpay.interchange.visa.incoming.application.ammf;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import orionpay.interchange.visa.properties.BaseIIProperties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cadastro dos lojistas na Visa (AMMF): manda no outbox o TC 50 de cada lojista novo ou alterado e lê o retorno
 * (ID/RJ) que a Visa deixa na pasta de entrada. A Visa liquida com a adquirente, mas precisa conhecer o lojista para
 * intercâmbio, risco e disputas; venda de lojista não cadastrado aparece no monitor da Visa simulada.
 */
@Slf4j
@Service
public class AmmfRegistrationService {

    public record SendResult(String file, int merchants) {
    }

    public record ReturnResult(int registered, int rejected) {
    }

    private record Row(UUID id, AmmfLayout.Merchant merchant, String hash) {
    }

    private final JdbcTemplate jdbc;
    private final BaseIIProperties properties;

    public AmmfRegistrationService(JdbcTemplate jdbc, BaseIIProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    /** Todo dia antes do corte da compensação (22h): lojista novo entra na Visa antes da primeira venda apresentada. */
    @Scheduled(cron = "${orionpay.interchange.visa.ammf.cron:0 0 21 * * *}")
    public void scheduled() {
        try {
            SendResult r = send();
            if (r.merchants() > 0) log.info("AMMF: {} lojista(s) enviado(s) em {}", r.merchants(), r.file());
        } catch (Exception e) {
            log.error("AMMF: falha ao gerar o cadastro de lojistas", e);
        }
    }

    /** Gera o arquivo com os lojistas sem cadastro na Visa ou com cadastro alterado (recusado só volta corrigido). */
    @Transactional
    public synchronized SendResult send() throws IOException {
        List<Row> pending = jdbc.query("""
                SELECT m.id, m.document, m.legal_name, m.mcc, m.created_at::date,
                       a.street, a.number, a.neighborhood, a.city, a.state, a.zip_code,
                       r.data_hash, r.status
                  FROM core.merchant m
                  LEFT JOIN LATERAL (SELECT * FROM core.merchant_address x WHERE x.merchant_id = m.id
                                      ORDER BY x.is_main_address DESC NULLS LAST LIMIT 1) a ON true
                  LEFT JOIN visa_interchange.visa_merchant_registration r ON r.merchant_id = m.id
                 WHERE m.status <> 'TERMINATED'
                 ORDER BY m.created_at""",
                (rs, n) -> {
                    String street = String.join(",", nz(rs.getString("street")), nz(rs.getString("number")),
                            nz(rs.getString("neighborhood"))).replaceAll("^,+|,+$", "");
                    AmmfLayout.Merchant m = new AmmfLayout.Merchant(rs.getString("document"),
                            rs.getString("legal_name"), street, rs.getString("city"), rs.getString("state"),
                            rs.getString("zip_code"), rs.getString("mcc"),
                            rs.getDate(5) == null ? null : rs.getDate(5).toLocalDate());
                    String hash = md5(m.toString());
                    boolean unchanged = hash.equals(rs.getString("data_hash"));
                    boolean waiting = "SENT".equals(rs.getString("status"));
                    return unchanged || waiting ? null : new Row(rs.getObject("id", UUID.class), m, hash);
                }).stream().filter(java.util.Objects::nonNull).toList();
        if (pending.isEmpty()) return new SendResult(null, 0);

        LocalDate today = LocalDate.now();
        Path outbox = Path.of(properties.getOutputDirectory());
        Files.createDirectories(outbox);
        String name = nextName(outbox, today);
        String text = AmmfLayout.file(properties.getAcquirerBin(), properties.getBusinessId(), today,
                pending.stream().map(Row::merchant).toList());
        Path tmp = outbox.resolve(name + ".tmp");
        Files.writeString(tmp, text, StandardCharsets.ISO_8859_1);
        Files.move(tmp, outbox.resolve(name), StandardCopyOption.ATOMIC_MOVE);

        for (Row r : pending) {
            jdbc.update("""
                    INSERT INTO visa_interchange.visa_merchant_registration
                        (merchant_id, document, data_hash, status, sent_file, sent_at)
                    VALUES (?, ?, ?, 'SENT', ?, now())
                    ON CONFLICT (merchant_id) DO UPDATE SET document = EXCLUDED.document, data_hash = EXCLUDED.data_hash,
                        status = 'SENT', sent_file = EXCLUDED.sent_file, sent_at = now(), answered_at = NULL""",
                    r.id(), r.merchant().document().replaceAll("\\D", ""), r.hash(), name);
        }
        return new SendResult(name, pending.size());
    }

    /** Retorno da Visa: ID cadastra (guarda o código AMMF), RJ recusa (guarda os motivos). Casa pelo CNPJ (MID). */
    @Transactional
    public ReturnResult processReturn(Path file) throws IOException {
        int registered = 0, rejected = 0;
        for (AmmfLayout.Answer a : AmmfLayout.parseReturn(Files.readString(file, StandardCharsets.ISO_8859_1))) {
            int updated = a.accepted()
                    ? jdbc.update("""
                        UPDATE visa_interchange.visa_merchant_registration SET status = 'REGISTERED', visa_ammf_id = ?,
                               reject_reasons = NULL, answered_at = now() WHERE document = ?""", a.visaAmmfId(), a.merchantId())
                    : jdbc.update("""
                        UPDATE visa_interchange.visa_merchant_registration SET status = 'REJECTED', reject_reasons = ?,
                               answered_at = now() WHERE document = ?""", String.join("; ", a.reasons()), a.merchantId());
            if (updated == 0) log.warn("AMMF: retorno para lojista {} que não foi enviado", a.merchantId());
            if (a.accepted()) registered++;
            else rejected++;
        }
        log.info("AMMF: retorno {}: {} cadastrado(s), {} recusado(s)", file.getFileName(), registered, rejected);
        return new ReturnResult(registered, rejected);
    }

    public List<Map<String, Object>> registrations() {
        return jdbc.queryForList("""
                SELECT r.merchant_id, m.legal_name, r.document, r.status, r.visa_ammf_id, r.reject_reasons,
                       r.sent_file, r.sent_at, r.answered_at
                  FROM visa_interchange.visa_merchant_registration r
                  LEFT JOIN core.merchant m ON m.id = r.merchant_id ORDER BY r.sent_at DESC""");
    }

    /** AMMF_A&lt;BIN&gt;_D&lt;data&gt;_S&lt;seq&gt;.txt, como o sistema de referência; sequência do dia. */
    private String nextName(Path outbox, LocalDate today) throws IOException {
        String prefix = "AMMF_A" + properties.getAcquirerBin() + "_D" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + "_S";
        int seq = 1;
        while (Files.exists(outbox.resolve(String.format("%s%03d.txt", prefix, seq)))) seq++;
        return String.format("%s%03d.txt", prefix, seq);
    }

    private static String nz(String v) {
        return v == null ? "" : v.trim();
    }

    private static String md5(String v) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(v.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
