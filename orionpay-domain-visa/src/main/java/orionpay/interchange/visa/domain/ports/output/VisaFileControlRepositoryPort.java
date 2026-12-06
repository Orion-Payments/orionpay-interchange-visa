package orionpay.interchange.visa.domain.ports.output;

import orionpay.interchange.visa.domain.model.VisaFileControl;
import java.util.Optional;

public interface VisaFileControlRepositoryPort {
    VisaFileControl save(VisaFileControl fileControl);
    Optional<VisaFileControl> findById(Long id);

    /** O arquivo (nome, sem pasta) já foi processado até o fim? Reprocessar duplicaria a liquidação (FIN-15). */
    boolean existsCompletedByFileName(String fileName);
}
