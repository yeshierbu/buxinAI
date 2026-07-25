package org.erbu;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.chatpdf.base-dir=target/test-data/chatpdf-${random.uuid}",
        "spring.ai.openai.api-key=test-key",
        "spring.ai.openai.embedding.api-key=test-key"
})
class SpringAiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void rejectsInvalidChatIdBeforeCallingModel() throws Exception {
        mockMvc.perform(post("/ai/chat")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("prompt", "hello")
                        .param("chatId", "../other"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnknownHistoryType() throws Exception {
        mockMvc.perform(get("/ai/history/unknown"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsSpoofedPdfContent() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "not a pdf".getBytes()
        );

        mockMvc.perform(multipart("/ai/pdf/upload/{chatId}", UUID.randomUUID())
                        .file(file))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("文件内容不是有效的 PDF"));
    }
}
