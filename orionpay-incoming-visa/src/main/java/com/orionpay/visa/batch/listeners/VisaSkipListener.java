package com.orionpay.visa.batch.listeners;

import org.springframework.batch.core.SkipListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.batch.item.file.FlatFileParseException;

@Slf4j
@Component
public class VisaSkipListener implements SkipListener<Object, Object> {

    @Override
    public void onSkipInRead(Throwable t) {
        if (t instanceof FlatFileParseException ffpe) {
            log.error("Erro de parsing no arquivo Visa na linha {}. Conteúdo da linha: [{}]. Erro: {}", 
                ffpe.getLineNumber(), ffpe.getInput(), ffpe.getMessage());
        } else {
            log.error("Erro crítico na leitura do arquivo Visa. Causa: {}", t.getMessage());
        }
    }

    @Override
    public void onSkipInProcess(Object item, Throwable t) {
        log.warn("Registro pulado (skipped) durante o processamento. Item: {}. Motivo: {}", item, t.getMessage());
        // Sugestão: Salvar o item em uma tabela de erro ou fila de Dead Letter (DLQ)
    }

    @Override
    public void onSkipInWrite(Object item, Throwable t) {
        log.error("Erro ao persistir registro no banco de dados. Item: {}. Erro: {}", item, t.getMessage());
    }
}