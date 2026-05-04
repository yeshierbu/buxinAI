package org.erbu.pdf;

import org.erbu.repository.ChatHistoryRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@RestController
@RequestMapping("/ai/pdf")
public class PdfController {

    private final ChatPdfFileService fileService;
    private final ChatClient pdfChatClient;
    private final ChatHistoryRepository chatHistoryRepository;

    public PdfController(ChatPdfFileService fileService,
                         @Qualifier("pdfChatClient") ChatClient pdfChatClient,
                         ChatHistoryRepository chatHistoryRepository) {
        this.fileService = fileService;
        this.pdfChatClient = pdfChatClient;
        this.chatHistoryRepository = chatHistoryRepository;
    }

    @PostMapping("/upload/{chatId}")
    public ResponseEntity<String> upload(@PathVariable String chatId, @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body("文件为空");
        }
        if (!Objects.equals(file.getContentType(), "application/pdf")) {
            return ResponseEntity.badRequest().body("只能上传PDF文件");
        }
        boolean ok = fileService.save(chatId, file);
        if (!ok) {
            return ResponseEntity.internalServerError().body("保存或向量化失败");
        }
        return ResponseEntity.ok("OK");
    }

    @GetMapping(value = "/chat", produces = "text/html;charset=UTF-8")
    public Flux<String> chat(@RequestParam("prompt") String prompt, @RequestParam("chatId") String chatId) {
        chatHistoryRepository.save("pdf", chatId);
        return pdfChatClient.prompt()
                .user(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chatId))
                .advisors(a -> a.param(QuestionAnswerAdvisor.FILTER_EXPRESSION, "chat_id == '" + chatId + "'"))
                .stream()
                .content();
    }

    @GetMapping("/file/{chatId}")
    public ResponseEntity<Resource> download(@PathVariable("chatId") String chatId) throws IOException {
        Resource resource = fileService.getFile(chatId);
        if (resource == null || !resource.exists()) {
            return ResponseEntity.notFound().build();
        }
        String filename = URLEncoder.encode(Objects.requireNonNull(resource.getFilename()), StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .body(resource);
    }
}

