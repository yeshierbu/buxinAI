package org.erbu.repository;


import java.util.List;

public interface ChatHistoryRepository {

    void save(String type, String chatId);

    List<String> getChatIds(String type);

    boolean contains(String type, String chatId);
}
