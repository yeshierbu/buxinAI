package org.erbu.controller;

import org.erbu.repository.ChatHistoryRepository;
import org.erbu.util.ApiInputs;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class ChatController {

    private final ChatClient chatClient;

    private final ChatHistoryRepository chatHistory;

    public ChatController(@Qualifier("chatClient") ChatClient chatClient, ChatHistoryRepository chatHistory) {
        this.chatClient = chatClient;
        this.chatHistory = chatHistory;
    }
    @PostMapping(
            value = "/chat",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE
    )
    public Flux<String> chat(@RequestParam String prompt,
                             @RequestParam(required = false) String chatId) {
        String finalChatId = ApiInputs.resolveChatId(chatId);
        String validatedPrompt = ApiInputs.requirePrompt(prompt);
        chatHistory.save("chat", finalChatId);
        return chatClient.prompt()
                .user(validatedPrompt)
                .advisors(a -> a.param(
                        ChatMemory.CONVERSATION_ID,
                        ApiInputs.memoryId("chat", finalChatId)))
                .stream()
                .content();
    }
}
