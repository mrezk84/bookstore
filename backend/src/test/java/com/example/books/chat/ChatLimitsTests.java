package com.example.books.chat;

import com.example.books.exception.ChatException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatLimitsTests {

    private Instant now = Instant.parse("2026-01-01T10:00:00Z");

    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final ChatLimits limits = new ChatLimits(new ChatProperties(true, "k", "a", "e", 25, 20, 2, 3, 2,
            Duration.ofSeconds(60), Duration.ofDays(30)), clock);

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOf(ChatException.class).extracting("code").isEqualTo(code);
    }

    @Test
    void limitsMessagesPerMinuteAndPerDayForEachIp() {
        limits.message("a");
        limits.message("a");
        assertCode(() -> limits.message("a"), "RATE_LIMITED");
        assertThatCode(() -> limits.message("b")).doesNotThrowAnyException();

        now = now.plusSeconds(60);
        limits.message("a");
        now = now.plusSeconds(60);
        assertCode(() -> limits.message("a"), "RATE_LIMITED");

        now = now.plus(Duration.ofDays(1));
        assertThatCode(() -> limits.message("a")).doesNotThrowAnyException();
    }

    @Test
    void limitsNewConversationsInTheWholeStore() {
        limits.newSession("a");
        limits.newSession("b");
        assertCode(() -> limits.newSession("c"), "CHAT_LIMIT_REACHED");

        now = now.plus(Duration.ofDays(1));
        assertThatCode(() -> limits.newSession("c")).doesNotThrowAnyException();
    }

    @Test
    void theMinuteWindowSurvivesMidnight() {
        now = Instant.parse("2026-01-01T23:59:50Z");
        limits.message("a");
        limits.message("a");

        now = now.plusSeconds(20);
        assertCode(() -> limits.message("a"), "RATE_LIMITED");

        now = now.plusSeconds(40);
        assertThatCode(() -> limits.message("a")).doesNotThrowAnyException();
    }

    @Test
    void releasesTheConversation() {
        UUID id = UUID.randomUUID();
        limits.acquire(id);
        assertCode(() -> limits.acquire(id), "CONFLICT");
        limits.release(id);
        assertThatCode(() -> limits.acquire(id)).doesNotThrowAnyException();
    }
}
