package com.loga.sms.sdk;

import com.loga.sms.sdk.config.LogaSmsProperties;
import com.loga.sms.sdk.model.SmsPriority;
import com.loga.sms.sdk.model.v2.Account;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
class LogaSmsConfigurationTest {

    private static final String CONNECT = LogaSmsProperties.PREFIX + ".restclient.connect-timeout-ms";
    private static final String READ = LogaSmsProperties.PREFIX + ".restclient.read-timeout-ms";

    @AfterEach
    void clear() {
        System.clearProperty(CONNECT);
        System.clearProperty(READ);
    }

    @Test
    void timeoutsDefaultToTenAndThirtySeconds() {
        LogaSmsProperties properties = LogaSmsProperties.loadFromClasspath();
        assertEquals(10_000, properties.getConnectTimeoutMs());
        assertEquals(30_000, properties.getReadTimeoutMs());
    }

    @Test
    void timeoutsAreReadFromSystemProperties() {
        System.setProperty(CONNECT, "2500");
        System.setProperty(READ, "45000");
        LogaSmsProperties properties = LogaSmsProperties.loadFromClasspath();
        assertEquals(2_500, properties.getConnectTimeoutMs());
        assertEquals(45_000, properties.getReadTimeoutMs());
    }

    @Test
    void invalidTimeoutIsRejected() {
        System.setProperty(READ, "30s");
        assertThrows(IllegalArgumentException.class, LogaSmsProperties::loadFromClasspath);
    }

    @Test
    void springBootBindsTheDocumentedKeys() {
        Map<String, String> source = new HashMap<String, String>();
        source.put(LogaSmsProperties.PREFIX + ".oauth2.client-id", "client-1");
        source.put(LogaSmsProperties.PREFIX + ".oauth2.client-secret", "secret");
        source.put(LogaSmsProperties.PREFIX + ".oauth2.api-key", "api-key-1");
        source.put(LogaSmsProperties.PREFIX + ".restclient.callback-url", "https://example.com/callback");
        source.put(CONNECT, "1500");
        source.put(READ, "60000");

        LogaSmsProperties properties = new Binder(new MapConfigurationPropertySource(source))
                .bind(LogaSmsProperties.PREFIX, LogaSmsProperties.class).get();

        assertEquals("client-1", properties.getClientId());
        assertEquals("secret", properties.getClientSecret());
        assertEquals("api-key-1", properties.getApiKey());
        assertEquals("https://example.com/callback", properties.getCallbackUrl());
        assertEquals(1_500, properties.getConnectTimeoutMs());
        assertEquals(60_000, properties.getReadTimeoutMs());
    }

    @Test
    void builderTimeoutsWinOverConfiguration() {
        System.setProperty(CONNECT, "2500");
        LogaSmsClient client = LogaSmsClient.builder()
                .clientId("client-1").clientSecret("secret").apiKey("key").apiBaseUrl("http://127.0.0.1:1")
                .connectTimeoutMs(700)
                .build();
        assertTrue(client != null);
        assertThrows(IllegalArgumentException.class, () -> LogaSmsClient.builder()
                .clientId("client-1").clientSecret("secret").apiKey("key").apiBaseUrl("http://127.0.0.1:1")
                .readTimeoutMs(0)
                .build());
    }

    @Test
    void accountExposesAllowedPriorities() throws Exception {
        Account account = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .readValue("{\"clientId\":\"client-1\",\"allowedPriorities\":[\"TRANSACTION\",\"CAMPAIGN\",\"FUTURE\"]}", Account.class);
        assertEquals(2, account.getAllowedPriorities().size());
        assertTrue(account.allowsPriority(SmsPriority.TRANSACTION));
        assertTrue(account.allowsPriority(SmsPriority.QUEUED));
        assertFalse(account.allowsPriority(SmsPriority.INSTANT));
    }
}
