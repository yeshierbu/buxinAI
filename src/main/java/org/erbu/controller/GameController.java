package org.erbu.controller;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.UUID;


/**
 * 剧情游戏模拟器
 */
@RequestMapping("/ai")
@RestController
public class GameController {


    private final ChatClient gameChatClient;

    public GameController(@Qualifier("gameChatClient") ChatClient gameChatClient) {
        this.gameChatClient = gameChatClient;
    }

    /**
     * 保存会话id
     * @param prompt
     * @param chatId
     * @return
     */
    @RequestMapping(value = "/game",produces = "text/html;charset=utf-8")
    public Flux<String> chat(@RequestParam String prompt,
                             @RequestParam(required = false) String chatId){

        //chatId为null时随机生成一个
        String conversationId = chatId != null ? chatId : UUID.randomUUID().toString();

        //返回结果
        return gameChatClient.prompt()
                .user(prompt)
                .advisors(a->a.param(
                        ChatMemory.CONVERSATION_ID,
                        conversationId))
                .stream()
                .content();
    }

}
