package com.loga.sms.sdk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.InputStream;
import java.util.Properties;

/**
 * Loads and manages configuration properties for the Loga SMS SDK.
 * It automatically attempts to read from 'application.properties' in the classpath.
 * <p>
 * When used with Spring Boot, properties are bound automatically from the
 * environment using the prefix {@value #PREFIX}. In plain Java, use
 * {@link #loadFromClasspath()} or the {@link com.loga.sms.sdk.LogaSmsClient.Builder}.
 */
@ConfigurationProperties(prefix = "loga.api.sms-messaging.meteor")
public class LogaSmsProperties {

    public static final String PREFIX = "loga.api.sms-messaging.meteor";
    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
    public static final int DEFAULT_READ_TIMEOUT_MS = 30_000;
    public static final int DEFAULT_MAX_RETRIES = 2;
    public static final int DEFAULT_RETRY_BACKOFF_MS = 500;

    private String tokenUrl = "https://api.sms.loga-apps.com/oauth/v2/token";
    private String grantType = "client_credentials";
    private String clientId;
    private String clientSecret;
    private String apiKey;
    private String apiBaseUrl = "https://api.sms.loga-apps.com"; // Default URL as placeholder
    private String callbackUrl;
    private String defaultSenderName;
    private int connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS;
    private int readTimeoutMs = DEFAULT_READ_TIMEOUT_MS;
    private int maxRetries = DEFAULT_MAX_RETRIES;
    private int retryBackoffMs = DEFAULT_RETRY_BACKOFF_MS;

    private final OAuth2 oauth2 = new OAuth2();
    private final RestClient restclient = new RestClient();

    public LogaSmsProperties() {
    }

    /**
     * Attempts to load properties from application.properties in the classpath.
     */
    public static LogaSmsProperties loadFromClasspath() {
        LogaSmsProperties props = new LogaSmsProperties();
        Properties systemProps = new Properties();

        try (InputStream is = LogaSmsProperties.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (is != null) {
                systemProps.load(is);
            }
        } catch (Exception e) {
            // Ignore if file doesn't exist or cannot be read. We rely on defaults or explicit builder config.
        }

        // Try application.yml ? Standard Java properties parser doesn't support YML. 
        // In Spring Boot, environment variables / Spring Environment usually injects these.
        // We will read system properties and application.properties.

        props.tokenUrl = getProperty(systemProps, PREFIX + ".oauth2.token-url", props.tokenUrl);
        props.grantType = getProperty(systemProps, PREFIX + ".oauth2.grant-type", props.grantType);
        props.clientId = getProperty(systemProps, PREFIX + ".oauth2.client-id", props.clientId);
        props.clientSecret = getProperty(systemProps, PREFIX + ".oauth2.client-secret", props.clientSecret);
        props.apiKey = getProperty(systemProps, PREFIX + ".oauth2.api-key", props.apiKey);
        props.apiBaseUrl = getProperty(systemProps, PREFIX + ".restclient.api-base-url", props.apiBaseUrl);
        props.callbackUrl = getProperty(systemProps, PREFIX + ".restclient.callback-url", props.callbackUrl);
        props.defaultSenderName = getProperty(systemProps, PREFIX + ".default-sender-name", props.defaultSenderName);
        props.connectTimeoutMs = getIntProperty(systemProps, PREFIX + ".restclient.connect-timeout-ms", props.connectTimeoutMs);
        props.readTimeoutMs = getIntProperty(systemProps, PREFIX + ".restclient.read-timeout-ms", props.readTimeoutMs);
        props.maxRetries = getIntProperty(systemProps, PREFIX + ".restclient.max-retries", props.maxRetries);
        props.retryBackoffMs = getIntProperty(systemProps, PREFIX + ".restclient.retry-backoff-ms", props.retryBackoffMs);

        return props;
    }

    private static int getIntProperty(Properties props, String key, int defaultValue) {
        String value = getProperty(props, key, null);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number, got: " + value);
        }
    }

    private static String getProperty(Properties props, String key, String defaultValue) {
        String sysProp = System.getProperty(key);
        if (sysProp != null && !sysProp.trim().isEmpty()) {
            return sysProp;
        }

        String envProp = System.getenv(key.replace('.', '_').replace('-', '_').toUpperCase());
        if (envProp != null && !envProp.trim().isEmpty()) {
            return envProp;
        }

        return props.getProperty(key, defaultValue);
    }

    // Getters and Setters

    public String getTokenUrl() {
        return tokenUrl;
    }

    public void setTokenUrl(String tokenUrl) {
        this.tokenUrl = tokenUrl;
    }

    public String getGrantType() {
        return grantType;
    }

    public void setGrantType(String grantType) {
        this.grantType = grantType;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public String getCallbackUrl() {
        return callbackUrl;
    }

    public void setCallbackUrl(String callbackUrl) {
        this.callbackUrl = callbackUrl;
    }

    public String getDefaultSenderName() {
        return defaultSenderName;
    }

    public void setDefaultSenderName(String defaultSenderName) {
        this.defaultSenderName = defaultSenderName;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public int getRetryBackoffMs() {
        return retryBackoffMs;
    }

    public void setRetryBackoffMs(int retryBackoffMs) {
        this.retryBackoffMs = retryBackoffMs;
    }

    public OAuth2 getOauth2() {
        return oauth2;
    }

    public RestClient getRestclient() {
        return restclient;
    }

    public final class OAuth2 {

        public String getTokenUrl() {
            return tokenUrl;
        }

        public void setTokenUrl(String value) {
            tokenUrl = value;
        }

        public String getGrantType() {
            return grantType;
        }

        public void setGrantType(String value) {
            grantType = value;
        }

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String value) {
            clientId = value;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String value) {
            clientSecret = value;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String value) {
            apiKey = value;
        }
    }

    public final class RestClient {

        public String getApiBaseUrl() {
            return apiBaseUrl;
        }

        public void setApiBaseUrl(String value) {
            apiBaseUrl = value;
        }

        public String getCallbackUrl() {
            return callbackUrl;
        }

        public void setCallbackUrl(String value) {
            callbackUrl = value;
        }

        public int getConnectTimeoutMs() {
            return connectTimeoutMs;
        }

        public void setConnectTimeoutMs(int value) {
            connectTimeoutMs = value;
        }

        public int getReadTimeoutMs() {
            return readTimeoutMs;
        }

        public void setReadTimeoutMs(int value) {
            readTimeoutMs = value;
        }

        public int getMaxRetries() {
            return maxRetries;
        }

        public void setMaxRetries(int value) {
            maxRetries = value;
        }

        public int getRetryBackoffMs() {
            return retryBackoffMs;
        }

        public void setRetryBackoffMs(int value) {
            retryBackoffMs = value;
        }
    }

    public void validate() {
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new IllegalArgumentException("clientId cannot be null or empty");
        }
        if (clientSecret == null || clientSecret.trim().isEmpty()) {
            throw new IllegalArgumentException("clientSecret cannot be null or empty");
        }
        if (tokenUrl == null || tokenUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("tokenUrl cannot be null or empty");
        }
        if (apiBaseUrl == null || apiBaseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("apiBaseUrl cannot be null or empty");
        }
        if (connectTimeoutMs <= 0) {
            throw new IllegalArgumentException("connectTimeoutMs must be greater than 0");
        }
        if (readTimeoutMs <= 0) {
            throw new IllegalArgumentException("readTimeoutMs must be greater than 0");
        }
    }
}
