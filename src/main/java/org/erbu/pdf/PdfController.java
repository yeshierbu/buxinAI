package org.erbu.pdf;

import org.erbu.repository.ChatHistoryRepository;
import org.erbu.util.ApiInputs;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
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
        String validatedChatId = ApiInputs.requireChatId(chatId);
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body("文件不能为空");
        }
        if (!Objects.equals(file.getContentType(), "application/pdf")) {
            return ResponseEntity.badRequest().body("只能上传 PDF 文件");
        }
        if (!hasPdfSignature(file)) {
            return ResponseEntity.badRequest().body("文件内容不是有效的 PDF");
        }
        boolean ok = fileService.save(validatedChatId, file);
        if (!ok) {
            return ResponseEntity.internalServerError().body("保存或向量化失败");
        }
        return ResponseEntity.ok("OK");
    }

    @PostMapping(
            value = "/chat",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE
    )
    public Flux<String> chat(@RequestParam("prompt") String prompt, @RequestParam("chatId") String chatId) {
        String validatedChatId = ApiInputs.requireChatId(chatId);
        String validatedPrompt = ApiInputs.requirePrompt(prompt);
        if (!fileService.hasFile(validatedChatId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先上传 PDF 文件");
        }
        chatHistoryRepository.save("pdf", validatedChatId);
        return pdfChatClient.prompt()
                .user(validatedPrompt)
                .advisors(a -> a.param(
                        ChatMemory.CONVERSATION_ID,
                        ApiInputs.memoryId("pdf", validatedChatId)))
                .advisors(a -> a.param(
                        QuestionAnswerAdvisor.FILTER_EXPRESSION,
                        "chat_id == '" + validatedChatId + "'"))
                .stream()
                .content();
    }

    @GetMapping("/file/{chatId}")
    public ResponseEntity<Resource> download(@PathVariable("chatId") String chatId) throws IOException {
        String validatedChatId = ApiInputs.requireChatId(chatId);
        Resource resource = fileService.getFile(validatedChatId);
        if (resource == null || !resource.exists()) {
            return ResponseEntity.notFound().build();
        }
        String filename = URLEncoder.encode(Objects.requireNonNull(resource.getFilename()), StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .body(resource);
    }

    private boolean hasPdfSignature(MultipartFile file) {
        byte[] signature = "%PDF-".getBytes(StandardCharsets.US_ASCII);
        try (InputStream inputStream = file.getInputStream()) {
            return Arrays.equals(signature, inputStream.readNBytes(signature.length));
        } catch (IOException exception) {
            return false;
        }
    }
}

