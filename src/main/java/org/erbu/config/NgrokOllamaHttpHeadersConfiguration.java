package org.erbu.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.boot.web.reactive.function.client.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;

/**
 * ngrok 免费/固定域名对 API 客户端默认返回 403，需在请求头中加入：
 * <pre>ngrok-skip-browser-warning: true</pre>
 * 详见 <a href="https://ngrok.com/docs/traffic-policy/actions/add-headers">ngrok 文档</a> 与社区说明。
 * <p>
 * Spring AI Ollama 通过 Spring Boot 提供的 {@link RestClientCustomizer} / {@link WebClientCustomizer}
 * 注入默认头；仅在 {@link NgrokOllamaCondition} 满足时注册。
 */
@Configuration
@Conditional(NgrokOllamaCondition.class)
public class NgrokOllamaHttpHeadersConfiguration {

    private static final String NGROK_SKIP_BROWSER_WARNING = "ngrok-skip-browser-warning";
    private static final String VALUE = "true";

    @Bean
    @ConditionalOnClass(RestClientCustomizer.class)
    public RestClientCustomizer ngrokOllamaRestClientCustomizer() {
        return builder -> builder.defaultHeader(NGROK_SKIP_BROWSER_WARNING, VALUE);
    }

    @Bean
    @ConditionalOnClass(WebClientCustomizer.class)
    public WebClientCustomizer ngrokOllamaWebClientCustomizer() {
        return builder -> builder.defaultHeader(NGROK_SKIP_BROWSER_WARNING, VALUE);
    }
}
