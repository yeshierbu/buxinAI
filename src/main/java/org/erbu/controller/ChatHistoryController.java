package org.erbu.controller;


import org.erbu.entiryvo.MessageVo;
import org.erbu.repository.ChatHistoryRepository;
import org.erbu.util.ApiInputs;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
@RestController
@RequestMapping("/ai/history")
public class ChatHistoryController {


    private final ChatHistoryRepository chatHistoryRepository;
    private final ChatMemory chatMemory;

    public ChatHistoryController(ChatHistoryRepository chatHistoryRepository, ChatMemory chatMemory) {
        this.chatHistoryRepository = chatHistoryRepository;
        this.chatMemory = chatMemory;
    }

    @GetMapping("/{type}")
    public List<String> chatIds(@PathVariable("type") String type) {
        String validatedType = ApiInputs.requireChatType(type);
        return chatHistoryRepository.getChatIds(validatedType);
    }

    @GetMapping("/{type}/{chatId}")
    public List<MessageVo> getChatHistory(@PathVariable String type, @PathVariable String chatId) {
        String validatedType = ApiInputs.requireChatType(type);
        String validatedChatId = ApiInputs.requireChatId(chatId);
        if (!chatHistoryRepository.contains(validatedType, validatedChatId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "会话不存在");
        }

        List<Message> messages = chatMemory.get(ApiInputs.memoryId(validatedType, validatedChatId));
        int maxMessages = 50;
        List<Message> limitedMessages = messages.size() > maxMessages
                ? messages.subList(messages.size() - maxMessages, messages.size())
                : messages;
        return limitedMessages.stream().map(MessageVo::new).toList();
    }
}
