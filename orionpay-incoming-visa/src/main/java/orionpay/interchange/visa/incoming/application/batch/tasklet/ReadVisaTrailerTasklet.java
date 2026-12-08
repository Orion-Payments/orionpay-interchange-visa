package orionpay.interchange.visa.incoming.application.batch.tasklet;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.domain.model.AuditLogBase;
import orionpay.interchange.visa.domain.model.VisaFileControl;
import orionpay.interchange.visa.domain.ports.output.AuditLogBaseRepositoryPort;
import orionpay.interchange.visa.domain.ports.output.VisaFileControlRepositoryPort;
import orionpay.interchange.visa.domain.vo.CorrelationId;
import orionpay.interchange.visa.domain.vo.MoneyAmount;
import orionpay.interchange.visa.incoming.application.batch.context.VisaProcessContext;

import java.io.BufferedReader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;

@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class ReadVisaTrailerTasklet implements Tasklet {

    private final VisaProcessContext visaProcessContext;
    private final VisaFileControlRepositoryPort fileControlRepositoryPort;
    private final AuditLogBaseRepositoryPort auditLogBaseRepositoryPort;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
        String fileName = visaProcessContext.getFileName();
        log.info("Iniciando leitura do trailer do arquivo: {}", fileName);
        String lastLine = null;
        String currentLine;
        // Totais dos TC 50 e o resumo TC 46 (VSS-110), para conferir o líquido que a Visa diz pagar
        long tc50Count = 0;
        long tc50Gross = 0;
        long tc50Interchange = 0;
        java.util.List<String> vssLines = new java.util.ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(fileName))) {
            String line;
            while ((currentLine = reader.readLine()) != null) {
                if (!currentLine.trim().isEmpty()) {
                    lastLine = currentLine;
                    if (currentLine.startsWith("50") && currentLine.length() >= 70) {
                        tc50Count++;
                        tc50Gross += Long.parseLong(currentLine.substring(43, 55));
                        tc50Interchange += Long.parseLong(currentLine.substring(58, 70));
                    } else if (currentLine.startsWith("46")) {
                        vssLines.add(currentLine);
                    }
                }
            }
        }

        // Validação de segurança idêntica à do Header
        if (lastLine == null || lastLine.length() < 27) {
            throw new IllegalStateException("Arquivo sem trailer ou linha 92 muito curta para o padrão Visa.");
        }

        if (!lastLine.startsWith("92")) {
            throw new IllegalStateException("O arquivo não termina com TCR92. Encontrado: " + lastLine.substring(0, 2));
        }

        // Audita a linha do trailer
        CorrelationId correlationId = new CorrelationId(visaProcessContext.getCorrelationId());
        AuditLogBase auditLog = AuditLogBase.builder()
                .correlationId(correlationId)
                .rawLineContent(lastLine)
                .processingStatusId(2) // COMPLETED/SUCCESS
                .statusMessage("Leitura de Trailer (TCR92)")
                .createdAt(LocalDateTime.now())
                .build();
        auditLogBaseRepositoryPort.save(auditLog);

        // Extraindo dados do Trailer (TC 92)
        try {
            // Base II (LAYOUT.md): 31-42 quantidade de transações monetárias (TC 50), 102-116 soma dos valores (centavos)
            if (lastLine.length() < 116) {
                throw new IllegalStateException("Linha 92 incompleta para validar totais (mínimo 116 caracteres).");
            }
            String totalAmountStr = lastLine.substring(101, 116).trim();
            BigDecimal expectedAmount = new BigDecimal(totalAmountStr).divide(new BigDecimal(100));

            String totalCountStr = lastLine.substring(30, 42).trim();
            Integer expectedCount = Integer.parseInt(totalCountStr);

            checkVss110(vssLines, tc50Count, tc50Gross, tc50Interchange);

            log.info("Trailer lido com sucesso. Valor Esperado: {}, Qtd Esperada: {}", expectedAmount, expectedCount);

            // Recupera o FileControl
            VisaFileControl fileControl = fileControlRepositoryPort.findById(visaProcessContext.getFileControlId())
                    .orElseThrow(() -> new IllegalStateException("FileControl não encontrado para o ID: " + visaProcessContext.getFileControlId()));

            // Atualiza os totais calculados internamente antes de validar
            fileControl.setTotalRecordCount(visaProcessContext.getTotalRecordCount().get());
            fileControl.setTotalAmount(MoneyAmount.of(visaProcessContext.getTotalAmount()));

            // Valida a integridade (Este método muda o status internamente ou lança Exception)
            fileControl.confirmIntegrity(expectedAmount, expectedCount);

            // Salva as mudanças
            fileControlRepositoryPort.save(fileControl);
            log.info("Integridade do arquivo ID {} confirmada com sucesso!", fileControl.getId());

        } catch (Exception e) {
            log.error("Falha ao validar a integridade do trailer do arquivo.", e);
            // Se a validação falhar, atualiza o status para FAILED_INTEGRITY via Exception handling no Listener ou aqui mesmo
            VisaFileControl fileControl = fileControlRepositoryPort.findById(visaProcessContext.getFileControlId()).orElse(null);
            if (fileControl != null) {
                fileControl.updateStatus("FAILED_INTEGRITY");
                fileControlRepositoryPort.save(fileControl);
            }
            throw e; // Aborta o Job
        }

        return RepeatStatus.FINISHED;
    }

    /**
     * Resumo de liquidação (TC 46, VSS-110): quantidade, bruto, intercâmbio e líquido precisam bater com a soma dos TC 50.
     * É o valor que a Visa paga à adquirente; divergência aqui significa que o detalhe e o pagamento não conferem.
     * Cada resumo tem o TCR 0 (cabeçalho do relatório: 61-63 número do relatório, "110") seguido do TCR 1 com os valores
     * (5-13 quantidade, 14-28 bruto, 29-43 intercâmbio, 44-58 líquido, 59 sinal); layout em LAYOUT.md.
     */
    static void checkVss110(java.util.List<String> vssLines, long count, long gross, long interchange) {
        if (vssLines.isEmpty()) {
            throw new IllegalStateException("Arquivo de liquidação sem o resumo TC 46 (VSS-110).");
        }
        long vssCount = 0;
        long vssGross = 0;
        long vssInterchange = 0;
        long vssNet = 0;
        boolean expectingAmounts = false;
        for (String l : vssLines) {
            char tcr = l.length() > 3 ? l.charAt(3) : ' ';
            if (tcr == '0') {
                if (expectingAmounts || l.length() < 63 || !"110".equals(l.substring(60, 63))) {
                    throw new IllegalStateException("Cabeçalho TC 46 fora do layout VSS-110: " + l.trim());
                }
                expectingAmounts = true;
            } else if (tcr == '1' && expectingAmounts && l.length() >= 59) {
                vssCount += Long.parseLong(l.substring(4, 13));
                vssGross += Long.parseLong(l.substring(13, 28));
                vssInterchange += Long.parseLong(l.substring(28, 43));
                vssNet += Long.parseLong(l.substring(43, 58)) * ("D".equals(l.substring(58, 59)) ? -1 : 1);
                expectingAmounts = false;
            } else {
                throw new IllegalStateException("Registro TC 46 fora do layout VSS-110: " + l.trim());
            }
        }
        if (expectingAmounts) {
            throw new IllegalStateException("Resumo TC 46 (VSS-110) sem o TCR 1 com os valores.");
        }
        if (vssCount != count || vssGross != gross || vssInterchange != interchange || vssNet != gross - interchange) {
            throw new IllegalStateException(String.format(
                    "Resumo VSS-110 não confere com os TC 50: VSS %d vendas / bruto %d / intercâmbio %d / líquido %d; "
                            + "TC 50 %d / %d / %d / %d (centavos)",
                    vssCount, vssGross, vssInterchange, vssNet, count, gross, interchange, gross - interchange));
        }
    }
}
