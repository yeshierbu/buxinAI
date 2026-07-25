package org.erbu.repository;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Repository
public class InMemoryChatHistoryRepository implements ChatHistoryRepository {

    private final ConcurrentMap<String, CopyOnWriteArrayList<String>> chatHistory = new ConcurrentHashMap<>();

    @Override
    public void save(String type, String chatId) {
        chatHistory.computeIfAbsent(type, ignored -> new CopyOnWriteArrayList<>()).addIfAbsent(chatId);
    }

    @Override
    public List<String> getChatIds(String type) {
        List<String> chatIds = chatHistory.get(type);
        return chatIds == null ? List.of() : List.copyOf(chatIds);
    }

    @Override
    public boolean contains(String type, String chatId) {
        List<String> chatIds = chatHistory.get(type);
        return chatIds != null && chatIds.contains(chatId);
    }
}
