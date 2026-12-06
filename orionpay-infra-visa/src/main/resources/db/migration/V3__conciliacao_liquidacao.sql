-- V3 (FIN-15, ADR 0004 do merchant-service): conciliação da liquidação com a venda real.
-- transaction_id_orionpay era obrigatório, mas só se conhece a venda depois da conciliação: o processador antigo
-- preenchia com um UUID aleatório. Agora fica nulo até casar (UNMATCHED_VISA continua nulo).
ALTER TABLE visa_interchange.visa_settlement_master ALTER COLUMN transaction_id_orionpay DROP NOT NULL;

-- Busca da conciliação (uma liquidação MATCHED por venda) e o portão de liberação do settlement-service, que pergunta
-- "esta venda tem liquidação MATCHED?".
CREATE INDEX IF NOT EXISTS ix_visa_settlement_matched_tx
    ON visa_interchange.visa_settlement_master (transaction_id_orionpay)
    WHERE reconciliation_status = 'MATCHED';

-- Reprocessar o mesmo arquivo não pode duplicar a liquidação: o job recusa nome de arquivo já concluído.
CREATE INDEX IF NOT EXISTS ix_visa_file_control_name ON visa_interchange.visa_file_control (file_name);
