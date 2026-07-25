package org.erbu.util;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;

public final class ApiInputs {

    private static final Set<String> CHAT_TYPES = Set.of("chat", "game", "service", "pdf");

    private ApiInputs() {
    }

    public static String resolveChatId(String chatId) {
        return (chatId == null || chatId.isBlank())
                ? UUID.randomUUID().toString()
                : requireChatId(chatId);
    }

    public static String requireChatId(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            throw badRequest("chatId 不能为空");
        }
        try {
            UUID parsed = UUID.fromString(chatId);
            String canonical = parsed.toString();
            if (!canonical.equalsIgnoreCase(chatId)) {
                throw badRequest("chatId 必须是标准 UUID");
            }
            return canonical;
        } catch (IllegalArgumentException exception) {
            throw badRequest("chatId 必须是标准 UUID");
        }
    }

    public static String requireChatType(String type) {
        if (type == null || !CHAT_TYPES.contains(type)) {
            throw badRequest("不支持的会话类型");
        }
        return type;
    }

    public static String memoryId(String type, String chatId) {
        return requireChatType(type) + ":" + requireChatId(chatId);
    }

    public static String requirePrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            throw badRequest("prompt 不能为空");
        }
        String normalized = prompt.trim();
        if (normalized.length() > 8_000) {
            throw badRequest("prompt 不能超过 8000 个字符");
        }
        return normalized;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
