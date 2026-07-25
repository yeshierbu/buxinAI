package org.erbu.service.controller;

import org.erbu.repository.ChatHistoryRepository;
import org.erbu.util.ApiInputs;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class ServiceController {

    private final ChatClient serviceChatClient;
    private final ChatHistoryRepository chatHistoryRepository;

    public ServiceController(@Qualifier("serviceChatClient") ChatClient serviceChatClient,
                             ChatHistoryRepository chatHistoryRepository) {
        this.serviceChatClient = serviceChatClient;
        this.chatHistoryRepository = chatHistoryRepository;
    }

    @PostMapping(
            value = "/service",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE
    )
    public Flux<String> service(@RequestParam("prompt") String prompt,
                                @RequestParam(value = "chatId", required = false) String chatId) {
        String finalChatId = ApiInputs.resolveChatId(chatId);
        String validatedPrompt = ApiInputs.requirePrompt(prompt);
        chatHistoryRepository.save("service", finalChatId);

        return serviceChatClient.prompt()
                .user(validatedPrompt)
                .advisors(a -> a.param(
                        ChatMemory.CONVERSATION_ID,
                        ApiInputs.memoryId("service", finalChatId)))
                .stream()
                .content();
    }
}

