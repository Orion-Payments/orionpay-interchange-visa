-- V4: compensação no layout do Base II (gateway-visa/tools/base2/LAYOUT.md).
-- Cada venda apresentada leva um ARN (Acquirer Reference Number, 23 dígitos), a chave da venda entre compensação,
-- liquidação e disputa. A liquidação da Visa volta pelo ARN: a conciliação acha a venda por ele.
-- Vendas apresentadas antes desta versão ficam sem ARN.
ALTER TABLE visa_interchange.visa_clearing_sent ADD COLUMN IF NOT EXISTS arn varchar(23);
CREATE UNIQUE INDEX IF NOT EXISTS ux_visa_clearing_sent_arn ON visa_interchange.visa_clearing_sent (arn) WHERE arn IS NOT NULL;

ALTER TABLE visa_interchange.visa_settlement_master ADD COLUMN IF NOT EXISTS arn varchar(23);

-- Sequência do ARN (11 dígitos): única, sem depender de arquivo ou de horário
CREATE SEQUENCE IF NOT EXISTS visa_interchange.arn_sequence MAXVALUE 99999999999 CYCLE;
