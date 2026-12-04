package com.example.books.chat;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.example.books.exception.ChatException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.util.ArrayList;

@Configuration
@EnableConfigurationProperties(ChatProperties.class)
class ChatConfig {

    /** Con el chat apagado no se crea el cliente: no hace falta clave. */
    @Bean
    ChatAgentGateway chatAgentGateway(ChatProperties properties) {
        if (!properties.enabled()) {
            return new DisabledGateway();
        }
        var missing = new ArrayList<String>();
        if (!StringUtils.hasText(properties.apiKey())) {
            missing.add("ANTHROPIC_API_KEY");
        }
        if (!StringUtils.hasText(properties.agentId())) {
            missing.add("CHAT_AGENT_ID");
        }
        if (!StringUtils.hasText(properties.environmentId())) {
            missing.add("CHAT_ENVIRONMENT_ID");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("CHAT_ENABLED=true requiere: " + String.join(", ", missing));
        }
        var client = AnthropicOkHttpClient.builder()
                .apiKey(properties.apiKey())
                .timeout(properties.turnTimeout())
                .build();
        return new ManagedAgentGateway(new AnthropicSessionApi(client, properties), properties.turnTimeout());
    }

    private static final class DisabledGateway implements ChatAgentGateway {
        @Override
        public String createSession() {
            throw ChatException.unavailable();
        }

        @Override
        public void runTurn(String sessionId, String text, ToolHandler tools, Listener listener) {
            throw ChatException.unavailable();
        }

        @Override
        public void deleteSession(String sessionId) {
            throw ChatException.unavailable();
        }
    }
}
