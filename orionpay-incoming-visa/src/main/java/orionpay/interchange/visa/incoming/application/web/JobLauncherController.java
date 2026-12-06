package orionpay.interchange.visa.incoming.application.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.incoming.application.clearing.ClearingRunner;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Compensação sob demanda (fora do corte agendado). Responde quando o arquivo já foi gerado. */
@Slf4j
@RestController
@RequestMapping("/jobs/launch")
@RequiredArgsConstructor
public class JobLauncherController {

    private final ClearingRunner clearingRunner;

    @PostMapping("/outgoing-clearing")
    public ResponseEntity<?> launchOutgoingClearingJob() {
        try {
            ClearingRunner.Result result = clearingRunner.run();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Falha ao gerar a compensação", e);
            return ResponseEntity.internalServerError().body(Map.of("status", "FAILED", "error", String.valueOf(e.getMessage())));
        }
    }
}
