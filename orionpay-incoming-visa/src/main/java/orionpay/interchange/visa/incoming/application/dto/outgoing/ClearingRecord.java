package orionpay.interchange.visa.incoming.application.dto.outgoing;

/**
 * DTO para transportar os dados entre o Processor e o Writer do Job de Clearing.
 *
 * @param transactionId ID da transação original (como String, pois é um UUID) para permitir a atualização de status.
 * @param formattedLine Linha formatada no padrão posicional para ser escrita no arquivo.
 */
public record ClearingRecord(String transactionId, String formattedLine) {
}
