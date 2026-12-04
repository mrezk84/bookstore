package com.example.books.chat;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("app.chat")
public record ChatProperties(
        boolean enabled,
        String apiKey,
        String agentId,
        String environmentId,
        @DefaultValue("25") int budgetCents,
        @DefaultValue("20") int maxMessages,
        @DefaultValue("10") int perIpPerMinute,
        @DefaultValue("100") int perIpPerDay,
        @DefaultValue("200") int newSessionsPerDay,
        @DefaultValue("PT60S") Duration turnTimeout,
        @DefaultValue("P30D") Duration retention) {

    /** Evita que la clave termine en logs. */
    @Override
    public String toString() {
        return "ChatProperties[enabled=%s, agentId=%s, environmentId=%s]".formatted(enabled, agentId, environmentId);
    }
}
