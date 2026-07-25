package org.erbu.pdf;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

@Service
public class LocalChatPdfFileService implements ChatPdfFileService {

    private static final Logger log = LoggerFactory.getLogger(LocalChatPdfFileService.class);

    private final VectorStore vectorStore;
    private final Properties chatFiles = new Properties();
    private final Path pdfDir;
    private final Path mappingFile;
    private final Path vectorFile;

    public LocalChatPdfFileService(VectorStore vectorStore,
                                   @Value("${app.chatpdf.base-dir:data/chatpdf}") String baseDir) {
        this.vectorStore = vectorStore;
        Path normalizedBaseDir = Path.of(baseDir).toAbsolutePath().normalize();
        this.pdfDir = normalizedBaseDir.resolve("pdfs");
        this.mappingFile = normalizedBaseDir.resolve("chat-pdf.properties");
        this.vectorFile = normalizedBaseDir.resolve("chat-pdf.json");
    }

    @Override
    public synchronized boolean save(String chatId, MultipartFile file) {
        Path temporaryFile = null;
        try {
            ensureDirs();

            String originalName = Objects.requireNonNullElse(file.getOriginalFilename(), "document.pdf");
            String safeName = originalName
                    .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_")
                    .trim();
            if (safeName.isBlank()) {
                safeName = "document.pdf";
            }

            String storedName = chatId + "-" + safeName;
            Path targetPath = resolvePdfPath(storedName);
            String previousStoredName = chatFiles.getProperty(chatId);

            temporaryFile = Files.createTempFile(pdfDir, chatId + "-", ".upload");
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
            }

            List<Document> documents = readDocuments(
                    new FileSystemResource(temporaryFile),
                    chatId,
                    safeName
            );
            vectorStore.delete(filterForChat(chatId));
            vectorStore.add(documents);

            moveReplacing(temporaryFile, targetPath);
            temporaryFile = null;

            if (previousStoredName != null && !previousStoredName.equals(storedName)) {
                Files.deleteIfExists(resolvePdfPath(previousStoredName));
            }
            chatFiles.setProperty(chatId, storedName);
            persistNow();
            return true;
        } catch (Exception exception) {
            log.error("ChatPDF 保存或向量化失败：{}", exception.getMessage(), exception);
            return false;
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException cleanupException) {
                    log.warn("清理 ChatPDF 临时文件失败：{}", temporaryFile, cleanupException);
                }
            }
        }
    }

    @Override
    public Resource getFile(String chatId) {
        String storedName = chatFiles.getProperty(chatId);
        if (storedName == null || storedName.isBlank()) {
            return new FileSystemResource(resolvePdfPath(chatId + ".pdf"));
        }
        return new FileSystemResource(resolvePdfPath(storedName));
    }

    @Override
    public boolean hasFile(String chatId) {
        Resource resource = getFile(chatId);
        return resource.exists() && resource.isReadable();
    }

    @PostConstruct
    public synchronized void init() {
        try {
            ensureDirs();
            if (Files.exists(mappingFile)) {
                try (Reader reader = new BufferedReader(new InputStreamReader(
                        Files.newInputStream(mappingFile),
                        StandardCharsets.UTF_8))) {
                    chatFiles.load(reader);
                }
            }
            if (Files.exists(vectorFile) && vectorStore instanceof SimpleVectorStore simpleVectorStore) {
                simpleVectorStore.load(new FileSystemResource(vectorFile));
            }
        } catch (Exception exception) {
            throw new IllegalStateException("初始化 ChatPDF 本地存储失败", exception);
        }
    }

    @PreDestroy
    public synchronized void persistent() {
        try {
            persistNow();
        } catch (Exception exception) {
            log.warn("持久化 ChatPDF 本地存储失败", exception);
        }
    }

    private List<Document> readDocuments(Resource resource, String chatId, String originalFilename) {
        PagePdfDocumentReader reader = new PagePdfDocumentReader(
                resource,
                PdfDocumentReaderConfig.builder()
                        .withPageExtractedTextFormatter(ExtractedTextFormatter.defaults())
                        .withPagesPerDocument(1)
                        .build()
        );
        List<Document> documents = reader.read();
        documents.forEach(document -> {
            document.getMetadata().put("chat_id", chatId);
            document.getMetadata().put("file_name", originalFilename);
        });
        return documents;
    }

    private void ensureDirs() throws IOException {
        Files.createDirectories(pdfDir);
    }

    private Path resolvePdfPath(String storedName) {
        Path resolved = pdfDir.resolve(storedName).normalize();
        if (!resolved.startsWith(pdfDir)) {
            throw new IllegalArgumentException("非法 PDF 文件路径");
        }
        return resolved;
    }

    private String filterForChat(String chatId) {
        return "chat_id == '" + chatId + "'";
    }

    private void persistNow() throws IOException {
        ensureDirs();
        try (var writer = Files.newBufferedWriter(mappingFile, StandardCharsets.UTF_8)) {
            chatFiles.store(writer, LocalDateTime.now().toString());
        }
        if (vectorStore instanceof SimpleVectorStore simpleVectorStore) {
            simpleVectorStore.save(vectorFile.toFile());
        }
    }

    private void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(
                    source,
                    target,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
