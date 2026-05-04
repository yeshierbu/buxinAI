package org.erbu.controller;

import org.erbu.repository.ChatHistoryRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.UUID;

@RestController
@RequestMapping("/ai")
public class ChatController {

    private final ChatClient chatClient;

    private final ChatHistoryRepository chatHistory;

    public ChatController(@Qualifier("chatClient") ChatClient chatClient, ChatHistoryRepository chatHistory) {
        this.chatClient = chatClient;
        this.chatHistory = chatHistory;
    }
//
//    @RequestMapping("/chat")
//    public String chat(String prompt){
//        return chatClient.prompt()
//                .user(prompt)
//                .call()
//                .content();
//    }

    /**
     * 保存会话id
     * @param prompt
     * @param chatId
     * @return
     */
    @RequestMapping(value = "/chat",produces = "text/html;charset=utf-8")
    public Flux<String> chat(@RequestParam String prompt,
                             @RequestParam(required = false) String chatId){
            //会话id为空
           String finalChatId = (chatId == null || chatId.isBlank())
                ? UUID.randomUUID().toString()
                : chatId;
          //保存会话id
           chatHistory.save("chat",finalChatId);
          //返回结果
           return chatClient.prompt()
                 .user(prompt)
                .advisors(a->a.param(
                        ChatMemory.CONVERSATION_ID,
                        finalChatId))
                .stream()
                .content();
    }


}
