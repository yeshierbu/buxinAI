package org.erbu.repository;

import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Repository
public class InMemoryChatHistoryRespository implements ChatHistoryRepository {

       private final HashMap<String,List<String>> chatHistory = new HashMap<>();

    @Override
    public void save(String type, String ChatId) {
        if(!chatHistory.containsKey(type)){
            chatHistory.put(type,new ArrayList<>());
        }
        List<String> chatId = chatHistory.get(type);
        if(chatId.contains(ChatId)){
          return;
        }
        chatId.add(ChatId);
    }

    @Override
    public List<String> getChatIds(String type) {
        List<String> chatId = chatHistory.get(type);
        return chatId==null?new ArrayList<>():chatId;
    }
}
