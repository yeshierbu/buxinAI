package org.erbu.pdf;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

@Service
public class LocalChatPdfFileService implements ChatPdfFileService {

    private static final Logger log = LoggerFactory.getLogger(LocalChatPdfFileService.class);

    private static final Path BASE_DIR = Path.of("data", "chatpdf");
    private static final Path PDF_DIR = BASE_DIR.resolve("pdfs");
    private static final Path MAPPING_FILE = BASE_DIR.resolve("chat-pdf.properties");
    private static final Path VECTOR_FILE = BASE_DIR.resolve("chat-pdf.json");

    private final VectorStore vectorStore;
    private final Properties chatFiles = new Properties();

    public LocalChatPdfFileService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public boolean save(String chatId, MultipartFile file) {
        try {
            ensureDirs();

            String originalName = Objects.requireNonNullElse(file.getOriginalFilename(), "document.pdf");
            String safeName = originalName.replaceAll("[\\\\/:*?\"<>|]+", "_");
            String storedName = chatId + "-" + safeName;
            Path targetPath = PDF_DIR.resolve(storedName);

            if (!Files.exists(targetPath)) {
                Files.copy(file.getInputStream(), targetPath);
            }

            chatFiles.put(chatId, storedName);
            writeToVectorStore(new FileSystemResource(targetPath), chatId, safeName);
            return true;
        } catch (Exception e) {
            log.error("ChatPDF 保存或向量化失败（PDF 已解析则多为 Embedding 接口异常）: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public Resource getFile(String chatId) {
        String storedName = chatFiles.getProperty(chatId);
        if (storedName == null || storedName.isBlank()) {
            return new FileSystemResource(PDF_DIR.resolve(chatId + ".pdf"));
        }
        return new FileSystemResource(PDF_DIR.resolve(storedName));
    }

    @PostConstruct
    public void init() {
        try {
            ensureDirs();
            if (Files.exists(MAPPING_FILE)) {
                try (Reader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(MAPPING_FILE), StandardCharsets.UTF_8))) {
                    chatFiles.load(reader);
                }
            }
            if (Files.exists(VECTOR_FILE) && vectorStore instanceof SimpleVectorStore simpleVectorStore) {
                simpleVectorStore.load(new FileSystemResource(VECTOR_FILE));
            }
        } catch (IOException e) {
            throw new IllegalStateException("初始化 ChatPDF 本地存储失败", e);
        }
    }

    @PreDestroy
    public void persistent() {
        try {
            ensureDirs();
            try (FileWriter writer = new FileWriter(MAPPING_FILE.toFile(), StandardCharsets.UTF_8)) {
                chatFiles.store(writer, LocalDateTime.now().toString());
            }
            if (vectorStore instanceof SimpleVectorStore simpleVectorStore) {
                simpleVectorStore.save(VECTOR_FILE.toFile());
            }
        } catch (IOException e) {
            // 进程退出阶段失败不影响主流程
        }
    }

    private void writeToVectorStore(Resource resource, String chatId, String originalFilename) {
        PagePdfDocumentReader reader = new PagePdfDocumentReader(
                resource,
                PdfDocumentReaderConfig.builder()
                        .withPageExtractedTextFormatter(ExtractedTextFormatter.defaults())
                        .withPagesPerDocument(1)
                        .build()
        );
        List<Document> documents = reader.read();
        documents.forEach(d -> {
            d.getMetadata().put("chat_id", chatId);
            d.getMetadata().put("file_name", originalFilename);
        });
        vectorStore.add(documents);
    }

    private void ensureDirs() throws IOException {
        Files.createDirectories(PDF_DIR);
    }
}

