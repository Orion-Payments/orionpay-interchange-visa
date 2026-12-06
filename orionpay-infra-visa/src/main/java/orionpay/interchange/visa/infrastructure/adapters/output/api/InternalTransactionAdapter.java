package orionpay.interchange.visa.infrastructure.adapters.output.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.domain.model.InternalTransaction;
import orionpay.interchange.visa.domain.ports.output.InternalTransactionPort;
import orionpay.interchange.visa.domain.vo.MoneyAmount;

import java.util.List;
import java.util.Optional;

/**
 * Busca a venda real em core.transaction (banco compartilhado; tabela do merchant-service, só leitura) por RRN +
 * código de autorização (FIN-15). Antes era um stub que devolvia uma transação inventada de R$ 150,00.
 * Índice no merchant-service: ix_transaction_rrn_auth (V9).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InternalTransactionAdapter implements InternalTransactionPort {

    private final JdbcTemplate jdbc;

    @Override
    public Optional<InternalTransaction> findByRrnAndAuthCode(String rrn, String authCode) {
        List<InternalTransaction> found = jdbc.query("""
                        SELECT id, rrn, COALESCE(authorization_code, auth_code) AS auth, amount, status
                          FROM core.transaction
                         WHERE rrn = ? AND COALESCE(authorization_code, auth_code) = ?""",
                (rs, n) -> InternalTransaction.builder()
                        .transactionId(rs.getString("id"))
                        .rrn(rs.getString("rrn"))
                        .authCode(rs.getString("auth"))
                        .authorizedAmount(MoneyAmount.of(rs.getBigDecimal("amount")))
                        .status(rs.getString("status"))
                        .build(),
                rrn.trim(), authCode.trim());
        if (found.size() > 1) {
            // RRN + autorização deveria identificar uma venda só; com mais de uma, não há como escolher.
            log.error("Conciliação: {} vendas com RRN {} e autorização {}; tratada como não encontrada.", found.size(), rrn, authCode);
            return Optional.empty();
        }
        return found.stream().findFirst();
    }
}
