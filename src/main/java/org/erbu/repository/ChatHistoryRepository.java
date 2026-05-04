package org.erbu.repository;


import java.util.List;

public interface ChatHistoryRepository {

    /**
     * 保存会话历史
     * @param type  会话类型
     * @param ChatId  会话id
     */
      void save(String type,String ChatId);

    /**
     * 获取会话id
     * @param type
     * @return
     */
      List<String> getChatIds(String type);


}
