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

@RequestMapping("/ai")
@RestController
public class GameController {

    private final ChatClient gameChatClient;
    private final ChatHistoryRepository chatHistoryRepository;

    public GameController(@Qualifier("gameChatClient") ChatClient gameChatClient,
                          ChatHistoryRepository chatHistoryRepository) {
        this.gameChatClient = gameChatClient;
        this.chatHistoryRepository = chatHistoryRepository;
    }

    @PostMapping(
            value = "/game",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE
    )
    public Flux<String> chat(@RequestParam String prompt,
                             @RequestParam(required = false) String chatId) {
        String conversationId = ApiInputs.resolveChatId(chatId);
        String validatedPrompt = ApiInputs.requirePrompt(prompt);
        chatHistoryRepository.save("game", conversationId);
        return gameChatClient.prompt()
                .user(validatedPrompt)
                .advisors(a -> a.param(
                        ChatMemory.CONVERSATION_ID,
                        ApiInputs.memoryId("game", conversationId)))
                .stream()
                .content();
    }
}
