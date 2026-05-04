package org.erbu.config;

import org.erbu.constants.SystemConstants;
import org.erbu.service.tools.LocalLifeKbTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.ResponseErrorHandler;

@Configuration
public class CommonConfiguration {

    /**
     * 配置聊天记忆功能
     */
    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)  // 保留最近20条消息
                .build();
    }

    /**
     * 普通聊天客户端
     * 关键修改：使用 MessageChatMemoryAdvisor.builder(chatMemory).build() 替代 new MessageChatMemoryAdvisor(chatMemory)
     */
    @Bean
    public ChatClient chatClient(OllamaChatModel model, ChatMemory chatMemory) {
        return ChatClient.builder(model)
                .defaultSystem("你的名字是布布，你很帅很可爱，请以布布的语气和用户交流")
                .defaultAdvisors(
                        new SimpleLoggerAdvisor(),
                        MessageChatMemoryAdvisor.builder(chatMemory).build()  // ✅ 使用 Builder
                )
                .build();
    }

    /**
     * 游戏专用聊天客户端
     * 同样使用 Builder 方式
     */
    @Bean
    public ChatClient gameChatClient(OllamaChatModel model, ChatMemory chatMemory) {
        return ChatClient.builder(model)
                .defaultSystem(SystemConstants.GAME_SYSTEM_PROPERTY)
                .defaultAdvisors(
                        new SimpleLoggerAdvisor(),
                        MessageChatMemoryAdvisor.builder(chatMemory).build()  // ✅ 使用 Builder
                )
                .build();
    }

    /**
     * ChatPDF：向量库（SimpleVectorStore）
     */
    @Bean
    public VectorStore vectorStore(OpenAiEmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    /**
     * ChatPDF：带 RAG 的聊天客户端（OpenAI 兼容接口）
     */
    @Bean
    public ChatClient pdfChatClient(OpenAiChatModel model, ChatMemory chatMemory, VectorStore vectorStore) {
        return ChatClient
                .builder(model)
                .defaultSystem("请根据上下文回答问题。若上下文没有相关信息，请直接说“我在文档中未找到相关内容”。不要编造。")
                .defaultAdvisors(
                        new SimpleLoggerAdvisor(),
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        QuestionAnswerAdvisor
                                .builder(vectorStore)
                                .searchRequest(SearchRequest.builder()
                                        // 0.5 易把中文/PDF 切片的相似度全部滤掉，导致 qa_retrieved_documents=[]
                                        .similarityThreshold(0.0)
                                        .topK(5)
                                        .build())
                                .build()
                )
                .build();
    }

    /**
     * Function Calling：智能客服聊天客户端（OpenAI 兼容模型）
     */
    @Bean
    public ChatClient serviceChatClient(OpenAiChatModel model,
                                        ChatMemory chatMemory,
                                        LocalLifeKbTools kbTools) {
        return ChatClient
                .builder(model)
                .defaultSystem(SystemConstants.SERVICE_SYSTEM_PROMPT)
                .defaultAdvisors(
                        new SimpleLoggerAdvisor(),
                        MessageChatMemoryAdvisor.builder(chatMemory).build()
                )
                .defaultTools(kbTools)
                .build();
    }

    /**
     * 兼容 Spring AI Ollama 自动配置的依赖注入（缺省错误处理器）。
     */
    @Bean
    public ResponseErrorHandler responseErrorHandler() {
        return new DefaultResponseErrorHandler();
    }

    /**
     * Spring AI Ollama 自动配置需要的重试模板（spring-retry）。
     */
    @Bean
    public RetryTemplate retryTemplate() {
        return new RetryTemplate();
    }
}