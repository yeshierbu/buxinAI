package org.erbu.repository;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryChatHistoryRepositoryTests {

    @Test
    void savesEachChatIdOnlyOnceAndReturnsSnapshot() {
        InMemoryChatHistoryRepository repository = new InMemoryChatHistoryRepository();

        repository.save("chat", "one");
        repository.save("chat", "one");
        repository.save("chat", "two");

        List<String> chatIds = repository.getChatIds("chat");
        assertEquals(List.of("one", "two"), chatIds);
        assertTrue(repository.contains("chat", "one"));
        assertThrowsOnMutation(chatIds);
    }

    private void assertThrowsOnMutation(List<String> chatIds) {
        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class,
                () -> chatIds.add("three")
        );
    }
}
