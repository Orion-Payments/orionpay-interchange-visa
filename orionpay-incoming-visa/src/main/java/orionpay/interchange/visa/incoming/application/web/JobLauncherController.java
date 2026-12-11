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
    private final orionpay.interchange.visa.incoming.application.ammf.AmmfRegistrationService ammf;

    /** Cadastro de lojistas na Visa (AMMF) sob demanda; agendado todo dia às 21h. */
    @PostMapping("/merchant-registration")
    public ResponseEntity<?> launchMerchantRegistration() {
        try {
            return ResponseEntity.ok(ammf.send());
        } catch (Exception e) {
            log.error("Falha ao gerar o cadastro de lojistas (AMMF)", e);
            return ResponseEntity.internalServerError().body(Map.of("status", "FAILED", "error", String.valueOf(e.getMessage())));
        }
    }

    @org.springframework.web.bind.annotation.GetMapping("/merchant-registration")
    public java.util.List<Map<String, Object>> merchantRegistrations() {
        return ammf.registrations();
    }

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
