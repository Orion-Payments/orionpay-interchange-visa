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
