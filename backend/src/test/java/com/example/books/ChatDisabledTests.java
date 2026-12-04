package com.example.books;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Configuración por defecto: sin clave y con el chat apagado. */
class ChatDisabledTests extends ShopTestSupport {

    @Test
    void theChatAnswers503() throws Exception {
        mvc.perform(post("/api/v1/chat/sessions"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("CHAT_UNAVAILABLE"));
    }
}
