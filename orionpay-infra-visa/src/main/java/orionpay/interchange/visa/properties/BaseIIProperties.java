package orionpay.interchange.visa.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "orionpay.interchange.visa.baseii")
public class BaseIIProperties {

    /**
     * The expected fixed length of each record in the Base II file.
     */
    private int lineLength = 168; // Default Base II record length

    /**
     * The acquirer ID to be included in the file header.
     */
    private String acquirerId = "DEFAULT_ACQUIRER";

    /** BIN da adquirente no Base II (cabeçalho, trailers e ARN). Simulado até o credenciamento na Visa. */
    private String acquirerBin = "498765";

    /** Business ID da adquirente (TC 05 TCR 0, posições 50-57). */
    private String businessId = "10000001";

    /** MCC usado enquanto a OrionPay não guarda MCC por lojista (TC 05 TCR 0, posições 133-136). */
    private String defaultMcc = "5999";

    /**
     * The directory where the generated Base II files will be stored.
     */
    private String outputDirectory = "outbox";

    /**
     * The hour for the cut-off window (e.g., 22 for 10 PM).
     */
    private int cutOffHour = 22;

    /**
     * The minute for the cut-off window (e.g., 0 for :00).
     */
    private int cutOffMinute = 0;

    public int getLineLength() {
        return lineLength;
    }

    public void setLineLength(int lineLength) {
        this.lineLength = lineLength;
    }

    public String getAcquirerId() {
        return acquirerId;
    }

    public void setAcquirerId(String acquirerId) {
        this.acquirerId = acquirerId;
    }

    public String getAcquirerBin() {
        return acquirerBin;
    }

    public void setAcquirerBin(String acquirerBin) {
        this.acquirerBin = acquirerBin;
    }

    public String getBusinessId() {
        return businessId;
    }

    public void setBusinessId(String businessId) {
        this.businessId = businessId;
    }

    public String getDefaultMcc() {
        return defaultMcc;
    }

    public void setDefaultMcc(String defaultMcc) {
        this.defaultMcc = defaultMcc;
    }

    public String getOutputDirectory() {
        return outputDirectory;
    }

    public void setOutputDirectory(String outputDirectory) {
        this.outputDirectory = outputDirectory;
    }

    public int getCutOffHour() {
        return cutOffHour;
    }

    public void setCutOffHour(int cutOffHour) {
        this.cutOffHour = cutOffHour;
    }

    public int getCutOffMinute() {
        return cutOffMinute;
    }

    public void setCutOffMinute(int cutOffMinute) {
        this.cutOffMinute = cutOffMinute;
    }
}
