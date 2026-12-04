package orionpay.interchange.visa.dto;

public record BaseIIRecord(
    String formattedRecord
) {
    public int length() {
        return formattedRecord.length();
    }
}
