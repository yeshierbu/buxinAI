package org.erbu.util;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApiInputsTests {

    @Test
    void createsCanonicalChatIdWhenMissing() {
        String chatId = ApiInputs.resolveChatId(" ");

        assertEquals(chatId, UUID.fromString(chatId).toString());
    }

    @Test
    void rejectsNonUuidChatId() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> ApiInputs.requireChatId("../other")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void separatesMemoryByChatType() {
        String chatId = UUID.randomUUID().toString();

        assertNotEquals(
                ApiInputs.memoryId("chat", chatId),
                ApiInputs.memoryId("service", chatId)
        );
    }

    @Test
    void rejectsBlankPrompt() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> ApiInputs.requirePrompt(" ")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
