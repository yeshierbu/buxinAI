package org.erbu.pdf;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface ChatPdfFileService {

    boolean save(String chatId, MultipartFile file);

    Resource getFile(String chatId);

    boolean hasFile(String chatId);
}

