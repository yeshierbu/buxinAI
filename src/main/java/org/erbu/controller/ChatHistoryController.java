package org.erbu.controller;


import org.erbu.entiryvo.MessageVo;
import org.erbu.repository.InMemoryChatHistoryRespository;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
@RestController
@RequestMapping("/ai/history")
public class ChatHistoryController {


    private final InMemoryChatHistoryRespository inMemoryChatHistoryRespository;
    private final ChatMemory chatMemory;

    public ChatHistoryController(InMemoryChatHistoryRespository inMemoryChatHistoryRespository, ChatMemory chatMemory) {
        this.inMemoryChatHistoryRespository = inMemoryChatHistoryRespository;
        this.chatMemory = chatMemory;
    }

    /**
     * 会话id查询
     * @param type
     * @return
     */
    @RequestMapping("/{type}")
      public List<String> chatIds(@PathVariable("type") String type){
        List<String> chatIds = inMemoryChatHistoryRespository.getChatIds(type);
               return chatIds;
    }

    /**
     * 历史会话内容查询
     * @param type
     * @param chatId
     * @return
     */
      @RequestMapping("/{type}/{chatId}")
    public List<MessageVo> getChatHistory(@PathVariable String type, @PathVariable String chatId){

          List<Message> messages = chatMemory.get(chatId);

          if(messages==null){
              return List.of();
          }
                 //限制返回条数
          int maxMessages = 50;
          List<Message> limitedMessages = messages.size() > maxMessages
                  ? messages.subList(messages.size() - maxMessages, messages.size())
                  : messages;

           return limitedMessages.stream().map(MessageVo::new).toList();



      }


}
