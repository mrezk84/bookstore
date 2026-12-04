package com.example.books.chat;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.NotFoundException;
import com.anthropic.models.beta.BetaCurrency;
import com.anthropic.models.beta.BetaMonetaryAmount;
import com.anthropic.models.beta.sessions.BetaManagedAgentsBudgetLimit;
import com.anthropic.models.beta.sessions.SessionCreateParams;
import com.anthropic.models.beta.sessions.events.BetaManagedAgentsUserCustomToolResultEventParams;
import com.anthropic.models.beta.sessions.events.BetaManagedAgentsUserInterruptEventParams;
import com.anthropic.models.beta.sessions.events.BetaManagedAgentsUserMessageEventParams;
import com.anthropic.models.beta.sessions.events.EventSendParams;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Traducción directa al SDK oficial; la lógica está en {@link ManagedAgentGateway}. */
class AnthropicSessionApi implements SessionApi {

    private final AnthropicClient client;
    private final ChatProperties properties;

    AnthropicSessionApi(AnthropicClient client, ChatProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public String create() {
        var budget = BetaManagedAgentsBudgetLimit.builder()
                .type(JsonValue.from("limit"))
                // En centavos, como texto entero
                .maxListCost(BetaMonetaryAmount.builder()
                        .amount(String.valueOf(properties.budgetCents()))
                        .currency(BetaCurrency.USD)
                        .build())
                .build();
        return client.beta().sessions().create(SessionCreateParams.builder()
                        .agent(properties.agentId())
                        .environmentId(properties.environmentId())
                        .budget(budget)
                        .build())
                .id();
    }

    @Override
    public EventStream stream(String sessionId) {
        var response = client.beta().sessions().events().streamStreaming(sessionId);
        return new EventStream() {
            @Override
            public java.util.Iterator<Map<String, Object>> events() {
                return response.stream().map(event -> asMap(event._json())).iterator();
            }

            @Override
            public void close() {
                response.close();
            }
        };
    }

    @Override
    public List<Map<String, Object>> history(String sessionId) {
        var events = new ArrayList<Map<String, Object>>();
        for (var event : client.beta().sessions().events().list(sessionId).autoPager()) {
            events.add(asMap(event._json()));
        }
        return events;
    }

    @Override
    public void sendMessage(String sessionId, String text) {
        send(sessionId, EventSendParams.builder().addEvent(BetaManagedAgentsUserMessageEventParams.builder()
                .type(JsonValue.from("user.message"))
                .addTextContent(text)
                .build()));
    }

    @Override
    public void sendToolResult(String sessionId, String toolUseId, String content, boolean error) {
        send(sessionId, EventSendParams.builder().addEvent(BetaManagedAgentsUserCustomToolResultEventParams.builder()
                .type(JsonValue.from("user.custom_tool_result"))
                .customToolUseId(toolUseId)
                .addTextContent(content)
                .isError(error)
                .build()));
    }

    @Override
    public void interrupt(String sessionId) {
        send(sessionId, EventSendParams.builder().addEvent(BetaManagedAgentsUserInterruptEventParams.builder()
                .type(JsonValue.from("user.interrupt"))
                .build()));
    }

    @Override
    public void delete(String sessionId) {
        try {
            client.beta().sessions().delete(sessionId);
        } catch (NotFoundException alreadyGone) {
            // Borrar dos veces no es un error
        }
    }

    private void send(String sessionId, EventSendParams.Builder params) {
        client.beta().sessions().events().send(sessionId, params.build());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Optional<JsonValue> json) {
        return json.map(value -> (Map<String, Object>) value.convert(Map.class)).orElseGet(Map::of);
    }
}
