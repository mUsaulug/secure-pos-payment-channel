package ulug.musa.posclient.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pos")
public class PosClientProperties {

    private Acquirer acquirer = new Acquirer();
    private Tls tls = new Tls();

    private String terminalId = "TERM001";
    private int keyVersion = 1;

    private String defaultCurrency = "TRY";
    private String defaultPanToken = "tok_abc123";

    public Acquirer getAcquirer() { return acquirer; }
    public void setAcquirer(Acquirer acquirer) { this.acquirer = acquirer; }

    public Tls getTls() { return tls; }
    public void setTls(Tls tls) { this.tls = tls; }

    public String getTerminalId() { return terminalId; }
    public void setTerminalId(String terminalId) { this.terminalId = terminalId; }

    public int getKeyVersion() { return keyVersion; }
    public void setKeyVersion(int keyVersion) { this.keyVersion = keyVersion; }

    public String getDefaultCurrency() { return defaultCurrency; }
    public void setDefaultCurrency(String defaultCurrency) { this.defaultCurrency = defaultCurrency; }

    public String getDefaultPanToken() { return defaultPanToken; }
    public void setDefaultPanToken(String defaultPanToken) { this.defaultPanToken = defaultPanToken; }

    public static class Acquirer {
        private String baseUrl = "https://localhost:8443";
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    }

    public static class Tls {
        private String keyStore;
        private String keyStorePassword;
        private String trustStore;
        private String trustStorePassword;

        public String getKeyStore() { return keyStore; }
        public void setKeyStore(String keyStore) { this.keyStore = keyStore; }

        public String getKeyStorePassword() { return keyStorePassword; }
        public void setKeyStorePassword(String keyStorePassword) { this.keyStorePassword = keyStorePassword; }

        public String getTrustStore() { return trustStore; }
        public void setTrustStore(String trustStore) { this.trustStore = trustStore; }

        public String getTrustStorePassword() { return trustStorePassword; }
        public void setTrustStorePassword(String trustStorePassword) { this.trustStorePassword = trustStorePassword; }
    }
}
