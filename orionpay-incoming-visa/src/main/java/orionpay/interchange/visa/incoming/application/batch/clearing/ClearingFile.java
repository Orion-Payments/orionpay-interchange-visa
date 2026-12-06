package orionpay.interchange.visa.incoming.application.batch.clearing;

import lombok.Getter;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;

/**
 * O arquivo de compensação de uma execução: nome, caminho e os totais que vão para o trailer.
 * Um por step (bean @StepScope em {@code OutgoingWriterConfig}).
 */
@Getter
public class ClearingFile {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmssSSS");

    private final String fileName;
    private final Path path;
    private final AtomicLong count = new AtomicLong();
    private final AtomicLong totalCents = new AtomicLong();

    public ClearingFile(String outputDirectory, String requestedName, LocalDateTime now) {
        this.fileName = (requestedName == null || requestedName.isBlank())
                ? "visa_clearing_" + now.format(STAMP) + ".txt"
                : requestedName;
        this.path = Path.of(outputDirectory).resolve(fileName);
    }

    public void add(long cents) {
        count.incrementAndGet();
        totalCents.addAndGet(cents);
    }
}
