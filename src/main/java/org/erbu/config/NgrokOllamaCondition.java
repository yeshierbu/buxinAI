package org.erbu.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

/**
 * 当 {@code spring.ai.ollama.base-url} 指向 ngrok 公网域名时生效。
 * ngrok 免费隧道对「非浏览器」请求会 403，需由客户端带 {@code ngrok-skip-browser-warning} 头。
 */
public class NgrokOllamaCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        var env = context.getEnvironment();
        boolean force = Boolean.parseBoolean(env.getProperty("springai.ollama.ngrok-skip-browser-warning", "false"));
        if (force) {
            return true;
        }
        String url = env.getProperty("spring.ai.ollama.base-url", "");
        return StringUtils.hasText(url) && url.toLowerCase().contains("ngrok");
    }
}
