-- V2 (FIN-14, ADR 0004 do merchant-service): registro das vendas apresentadas à bandeira na compensação.
-- Antes, o gerador gravava status = 'SETTLEMENT_SENT' em core.transaction, tabela do merchant-service. Agora o envio
-- fica aqui, no schema do interchange, e a venda não é alterada. A chave primária impede apresentar a mesma venda
-- duas vezes (duas execuções simultâneas: a segunda falha no commit e o arquivo dela é apagado).
CREATE TABLE IF NOT EXISTS visa_interchange.visa_clearing_sent (
    transaction_id uuid PRIMARY KEY,           -- core.transaction.id (sem FK: outro serviço é dono da tabela)
    file_name      varchar(120)  NOT NULL,     -- arquivo de compensação em que a venda saiu
    rrn            varchar(12)   NOT NULL,
    auth_code      varchar(6)    NOT NULL,
    amount         numeric(19,2) NOT NULL,
    sent_at        timestamp     NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_visa_clearing_sent_file ON visa_interchange.visa_clearing_sent (file_name);
