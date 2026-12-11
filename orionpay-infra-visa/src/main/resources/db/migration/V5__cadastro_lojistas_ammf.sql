-- Cadastro dos lojistas na Visa (AMMF, TC 50): o que a OrionPay mandou de cada lojista e o que a Visa respondeu.
-- Reenvia quando o cadastro muda (data_hash); recusado (REJECTED) só volta a ser enviado depois de corrigido.
CREATE TABLE IF NOT EXISTS visa_interchange.visa_merchant_registration (
    merchant_id    uuid PRIMARY KEY,
    document       varchar(20) NOT NULL,
    data_hash      varchar(32) NOT NULL,
    status         varchar(20) NOT NULL,   -- SENT, REGISTERED, REJECTED
    visa_ammf_id   varchar(15),
    reject_reasons varchar(1000),
    sent_file      varchar(255),
    sent_at        timestamp NOT NULL,
    answered_at    timestamp
);
