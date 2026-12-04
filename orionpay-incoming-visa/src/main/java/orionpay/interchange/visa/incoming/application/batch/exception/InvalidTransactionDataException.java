package orionpay.interchange.visa.incoming.application.batch.exception;

/**
 * Exceção customizada para ser lançada pelo ItemProcessor quando uma transação
 * possui dados inválidos ou insuficientes para gerar um registro de clearing.
 */
public class InvalidTransactionDataException extends RuntimeException {
    public InvalidTransactionDataException(String message) {
        super(message);
    }
}
