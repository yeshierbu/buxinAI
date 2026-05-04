# SpringAI 项目后端说明

本文档结合当前仓库代码，说明 **Java 后端**（`src/main/java`）的职责划分、配置方式、HTTP 接口与 Spring AI 集成细节。

**目录**：概述与配置见 §1–§5；HTTP API 见 §6；ChatPDF 与工具见 §7–§8；联调与示例见 §14–§16；排错见 §11 与 §14。

---

## 1. 项目概览

| 项 | 说明 |
|----|------|
| **构建** | Maven，`pom.xml` 中 `artifactId` 为 `SpringAI`，`groupId` 为 `org.erbu` |
| **JDK** | **17**（`pom.xml` → `java.version`） |
| **Spring Boot** | **3.4.0**（`spring-boot-starter-parent`） |
| **Spring AI** | **1.1.3**（BOM：`spring-ai-bom`） |
| **入口类** | `org.erbu.SpringAiApplication`：标准 `@SpringBootApplication` 启动 |

后端提供多类对话能力：**本地 Ollama 闲聊/游戏**、**阿里云百炼（DashScope）OpenAI 兼容接口**下的 **ChatPDF（RAG）** 与 **智能客服（Tool Calling）**，以及 **会话 ID 登记**、**内存聊天历史查询**。

> **说明**：`pom.xml` 中声明了 `mysql-connector-j`，但当前业务代码 **未使用** JDBC/MyBatis 等持久化；聊天与向量以 **内存 + 本地文件** 为主。

---

## 2. 依赖与 Spring AI 组件（`pom.xml`）

与后端行为直接相关的依赖包括：

- **`spring-ai-starter-model-ollama`**：接入本机 Ollama（默认 `http://localhost:11434`），提供 `OllamaChatModel`。
- **`spring-ai-starter-model-openai`**：OpenAI 兼容客户端，在本项目中通过 **`base-url` 指向 DashScope** 使用 `OpenAiChatModel`、`OpenAiEmbeddingModel`。
- **`spring-ai-advisors-vector-store`**：`QuestionAnswerAdvisor` 等，用于 ChatPDF 的向量检索增强。
- **`spring-ai-pdf-document-reader`**：`PagePdfDocumentReader` 读取 PDF 为 `Document` 列表。
- **`spring-boot-starter-web`**：Servlet MVC、`MultipartFile` 上传等。
- **`spring-retry` + `spring-aspects`**：配合 Spring AI Ollama 自动配置中的 **`RetryTemplate`**（见下文 `CommonConfiguration`）。

---

## 3. 配置（`src/main/resources/application.yaml`）

### 3.1 自动配置排除

```yaml
spring.autoconfigure.exclude:
  - org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration
```

注释中说明：若 classpath 混入 Spring AI 2.x 的 retry 自动配置，可能因缺少 `RetryTemplate` 等导致启动失败，故显式排除；同时项目在 `CommonConfiguration` 中 **自行提供了 `RetryTemplate` Bean**，以满足 Ollama 自动配置需求。

### 3.2 文件上传限制

- `max-file-size: 30MB`
- `max-request-size: 40MB`

与 `PdfController` 接收 PDF 上传一致。

### 3.3 `spring.ai` 双通道模型

| 通道 | 用途 | 关键配置 |
|------|------|----------|
| **Ollama** | `chatClient`、`gameChatClient`（流式对话） | `spring.ai.ollama.base-url`、`spring.ai.ollama.chat.model`（如 `deepseek-r1:1.5b`） |
| **OpenAI 兼容（DashScope）** | `pdfChatClient`（对话）、`serviceChatClient`（对话）、**Embedding**（向量化） | `spring.ai.openai.base-url: https://dashscope.aliyuncs.com/compatible-mode`、`api-key: ${DASHSCOPE_API_KEY}`、`chat.options.model`（如 `qwen-max`）、`embedding.options`（`text-embedding-v3`，`dimensions: 1024`） |

**运行前必须在环境中配置** `DASHSCOPE_API_KEY`，否则 ChatPDF 向量化（Embedding）会返回 401，上传接口表现为「保存或向量化失败」。

### 3.4 日志

对 `org.springframework.ai` 与 `com.erbu` 打开了 **debug**，便于排查 `ChatClient`、Advisor、向量检索等。

---

## 4. 包结构与类职责

```
org.erbu
├── SpringAiApplication.java          # 启动入口
├── config
│   ├── CommonConfiguration.java      # ChatMemory、VectorStore、多个 ChatClient、Retry、错误处理
│   └── CorsConfiguration.java        # 全局 CORS
├── constants
│   └── SystemConstants.java          # 游戏 / 智能客服系统提示词（长文本）
├── controller
│   ├── ChatController.java           # /ai/chat
│   ├── GameController.java           # /ai/game
│   ├── ChatHistoryController.java    # /ai/history/...
├── service
│   ├── controller
│   │   └── ServiceController.java    # /ai/service
│   └── tools
│       └── LocalLifeKbTools.java     # @Tool 知识库 / 错误解释（内存 FAQ）
├── pdf
│   ├── PdfController.java            # /ai/pdf/*
│   ├── ChatPdfFileService.java       # 接口
│   └── LocalChatPdfFileService.java  # PDF 落盘 + 写入向量库
├── repository
│   ├── ChatHistoryRepository.java
│   └── InMemoryChatHistoryRespository.java  # 内存维护「类型 → 会话 ID 列表」
└── entiryvo
    └── MessageVo.java                # 将 Spring AI Message 转为 role/content DTO
```

---

## 5. 核心配置类：`CommonConfiguration`

该类集中定义 **聊天记忆**、**向量存储** 与 **四个 `ChatClient` 变体**（其中三个具名 Bean 由 `@Qualifier` 注入控制器）。

### 5.1 `ChatMemory`

```java
MessageWindowChatMemory.builder()
    .chatMemoryRepository(new InMemoryChatMemoryRepository())
    .maxMessages(20)
    .build();
```

- 使用 Spring AI 自带的 **`InMemoryChatMemoryRepository`**，进程重启后 **记忆清空**。
- **滑动窗口 20 条**，与 `MessageChatMemoryAdvisor` 配合，按 `ChatMemory.CONVERSATION_ID` 区分会话。

### 5.2 `ChatClient chatClient`（默认名，闲聊「布布」）

- **模型**：`OllamaChatModel`
- **系统提示**：固定为「布布」人设（见源码字符串）。
- **Advisor**：`SimpleLoggerAdvisor` + `MessageChatMemoryAdvisor`。

### 5.3 `ChatClient gameChatClient`

- **模型**：`OllamaChatModel`
- **系统提示**：`SystemConstants.GAME_SYSTEM_PROPERTY`（悬疑双人角色扮演长提示词）。
- **Advisor**：同上。

### 5.4 `VectorStore vectorStore`

```java
SimpleVectorStore.builder(embeddingModel).build();
```

- **Embedding**：`OpenAiEmbeddingModel`（由 starter 根据 `spring.ai.openai.embedding` 创建，实际请求 DashScope）。
- **存储形态**：内存向量库；持久化由 `LocalChatPdfFileService` 在 `@PreDestroy` 中调用 `SimpleVectorStore.save(File)` 写入 **`data/chatpdf/chat-pdf.json`**（见下文）。

### 5.5 `ChatClient pdfChatClient`（ChatPDF + RAG）

- **模型**：`OpenAiChatModel`（DashScope `qwen-max` 等）。
- **Advisor**：
  - `SimpleLoggerAdvisor`
  - `MessageChatMemoryAdvisor`
  - **`QuestionAnswerAdvisor`**：对 `vectorStore` 做相似度检索，把检索片段拼进用户 Prompt 上下文。
- **`SearchRequest`**（与检索质量强相关）：
  - `similarityThreshold(0.0)`：不在客户端再按相似度下限过滤（避免中文 PDF 切片相似度偏低导致 **检索列表为空**）。
  - `topK(5)`：每次最多取 5 条相关文档片段。

### 5.6 `ChatClient serviceChatClient`（智能客服）

- **模型**：`OpenAiChatModel`
- **系统提示**：`SystemConstants.SERVICE_SYSTEM_PROMPT`（要求优先工具检索、禁止编造等）。
- **工具**：`.defaultTools(kbTools)` → `LocalLifeKbTools` 上标注的 `@Tool` 方法。

### 5.7 其它 Bean

- **`ResponseErrorHandler`**：`DefaultResponseErrorHandler`，满足 Ollama 相关自动配置的注入。
- **`RetryTemplate`**：满足 Spring AI Ollama 对重试的依赖。

---

## 6. HTTP API 说明

所有控制器返回的流式接口均使用 **`produces = "text/html;charset=utf-8"`**（或 UTF-8 大写），内容为 **分块文本流**（`Flux<String>`），便于前端用 `fetch` + `ReadableStream` 拼接展示。

### 6.1 普通聊天 — `ChatController`

| 方法 | 路径 | 参数 | 行为 |
|------|------|------|------|
| GET | `/ai/chat` | `prompt`（必填）、`chatId`（可选） | 若 `chatId` 为空或空白，生成 **随机 UUID** 作为会话 ID；调用 `chatHistory.save("chat", finalChatId)`；使用 **`chatClient`**，`ChatMemory.CONVERSATION_ID` 绑定该 ID；`stream().content()` 流式返回。 |

**Bean 注入**：`@Qualifier("chatClient")`。

---

### 6.2 剧情游戏 — `GameController`

| 方法 | 路径 | 参数 | 行为 |
|------|------|------|------|
| GET | `/ai/game` | `prompt`、`chatId`（可选） | `chatId` 缺省时随机 UUID；**`gameChatClient`** 流式输出；**注意**：当前实现 **未** 调用 `ChatHistoryRepository.save`，因此 `/ai/history/game` 可能拿不到本会话 ID（与 `ChatController` / `ServiceController` / `PdfController` 不一致）。 |

---

### 6.3 智能客服 — `ServiceController`

| 方法 | 路径 | 参数 | 行为 |
|------|------|------|------|
| GET | `/ai/service` | `prompt`、`chatId`（可选） | 会话 ID 规则同聊天；`chatHistoryRepository.save("service", finalChatId)`；**`serviceChatClient`** + `ChatMemory.CONVERSATION_ID`；可触发 **`LocalLifeKbTools`** 的 Function Calling。 |

---

### 6.4 ChatPDF — `PdfController`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/ai/pdf/upload/{chatId}` | 表单字段 **`file`**（`MultipartFile`）。校验非空、`Content-Type` 必须为 `application/pdf`。调用 `ChatPdfFileService.save(chatId, file)`；失败返回 500 与文案「保存或向量化失败」。 |
| GET | `/ai/pdf/chat` | 查询参数 **`prompt`**、**`chatId`**（必填）。`chatHistoryRepository.save("pdf", chatId)`；**`pdfChatClient`**；除 `CONVERSATION_ID` 外，为 `QuestionAnswerAdvisor` 设置 **`FILTER_EXPRESSION`**：`chat_id == '{chatId}'`，保证只检索本会话上传的 PDF 切片。 |
| GET | `/ai/pdf/file/{chatId}` | 下载该会话关联的 PDF 文件；`Content-Type: application/pdf`，`Content-Disposition` 带 UTF-8 编码的文件名。 |

**RAG 过滤与元数据对应关系**：`LocalChatPdfFileService.writeToVectorStore` 为每个 `Document` 的 `metadata` 写入 **`chat_id`**、**`file_name`**；`PdfController` 中的过滤表达式与 `chat_id` 一致，方可命中向量。

---

### 6.5 会话 ID 列表与消息历史 — `ChatHistoryController`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/ai/history/{type}` | `type` 如 `chat`、`service`、`pdf`（与各处 `save(type, id)` 一致）。返回该类型下已登记的 **会话 ID 列表**（来自 `InMemoryChatHistoryRespository`）。 |
| GET | `/ai/history/{type}/{chatId}` | 从 **`ChatMemory`** 读取该 `chatId` 的 `Message` 列表，转为 **`MessageVo`**；若超过 **50 条**，只返回 **最近 50 条**。`MessageVo` 将 `USER` / `ASSISTANT` 映射为 `user` / `assistant` 字符串，其它类型为 `unknown`。 |

**数据关系简述**：

- **`ChatHistoryRepository`**：只记录「某 `type` 下出现过哪些 `chatId`」，便于列表接口。
- **`ChatMemory`**：存每条会话的 **消息内容**；与 Advisor 使用的 `CONVERSATION_ID` 必须一致，历史接口才有数据。

---

## 7. ChatPDF 实现细节：`LocalChatPdfFileService`

### 7.1 本地目录布局（相对进程工作目录）

| 路径 | 用途 |
|------|------|
| `data/chatpdf/pdfs/` | 上传 PDF 物理文件，磁盘文件名：`{chatId}-{安全化原始文件名}.pdf` |
| `data/chatpdf/chat-pdf.properties` | `chatId` → 磁盘文件名的映射（`Properties`） |
| `data/chatpdf/chat-pdf.json` | `SimpleVectorStore` 序列化文件 |

### 7.2 生命周期

- **`@PostConstruct init()`**：创建目录；加载 `properties`；若存在 `chat-pdf.json` 且 `vectorStore` 为 `SimpleVectorStore`，则 **`load`** 恢复向量（重启后可继续检索，前提是上次进程正常触发保存）。
- **`@PreDestroy persistent()`**：将 `properties` 与向量 JSON 写回磁盘；若退出阶段 IO 失败，仅吞异常，不抛给容器。

### 7.3 `save(chatId, file)` 流程

1. `ensureDirs()`。
2. 原始文件名清洗非法字符 → `safeName`；目标路径 `PDF_DIR / (chatId + "-" + safeName)`。
3. **若目标文件尚不存在**，则 `Files.copy` 保存上传流（已存在则跳过复制，仍会走后续向量化逻辑）。
4. `chatFiles.put(chatId, storedName)` 更新内存映射。
5. **`writeToVectorStore`**：`PagePdfDocumentReader` 按 **每页一个 Document**（`withPagesPerDocument(1)`）读取；为每条文档设置 **`chat_id`**、**`file_name`**；**`vectorStore.add(documents)`** 调用 Embedding 并写入向量库。
6. 任一步异常：`log.error` 记录完整堆栈，返回 `false`。

### 7.4 `getFile(chatId)`

优先从 `properties` 取 `storedName`；若无，则回退为 `PDF_DIR / (chatId + ".pdf")`，与旧数据或手工放置文件兼容。

---

## 8. 智能客服工具：`LocalLifeKbTools`

- Spring AI **`@Tool`** 组件，方法包括（详见 `LocalLifeKbTools.java`）：
  - **`searchKnowledge`**：在内存 **FAQ 列表** 上做简单分词打分，分数过低返回 `NOT_FOUND`，否则返回至多 3 条 Q/A 文本供模型引用。
  - **`explainError`**：根据预置 **`ERROR_INFOS`** 映射解释常见错误文案。
  - **`getContact`**：返回人工客服联系方式与服务时间（可选 `userType`：`user` / `merchant`）。

模型是否调用工具由 **`serviceChatClient`** + DashScope 的 tool 协议决定，与 Ollama 闲聊通道相互独立。

---

## 9. CORS：`CorsConfiguration`

```java
registry.addMapping("/**")
    .allowedOrigins("*")
    .allowedMethods("*")
    .allowedHeaders("*")
    .exposedHeaders("Content-Disposition");
```

便于前端跨域访问（例如静态页与 API 不同端口时）；**`Content-Disposition`** 暴露给浏览器，便于 PDF 下载解析文件名。

---

## 10. 典型请求链路（小结）

### 10.1 闲聊（Ollama）

浏览器 → `GET /ai/chat?prompt=...&chatId=...` → `ChatController` → `OllamaChatModel`（本机 **11434** 须可用）→ 流式返回。

### 10.2 ChatPDF

1. `POST /ai/pdf/upload/{chatId}` → 落盘 + **DashScope Embedding** 写入 `SimpleVectorStore`。
2. `GET /ai/pdf/chat?prompt=...&chatId=同一ID` → **`QuestionAnswerAdvisor`** 按 `chat_id` 过滤并检索 topK → **`OpenAiChatModel`** 结合上下文回答 → 流式返回。

### 10.3 智能客服

`GET /ai/service?...` → **`OpenAiChatModel`** + **`LocalLifeKbTools`** 工具调用 → 流式返回。

---

## 11. 运行与排错要点

| 现象 | 可能原因 |
|------|----------|
| 闲聊报连接错误 | **Ollama 未启动**或未监听 `spring.ai.ollama.base-url` |
| ChatPDF 上传失败 / 日志 401 | **`DASHSCOPE_API_KEY` 无效或未设置**（Embedding 走 DashScope） |
| PDF 对话总说「未找到相关内容」 | 曾可能与 **`similarityThreshold` 过高**有关；当前代码为 `0.0` + `topK(5)`；仍需保证 **上传与对话使用同一 `chatId`** |
| 前端 `Failed to fetch`、后端无日志 | 请求未到达 Spring（端口错误、未启动、前端未走 Vite 代理等） |
| 重启后向量丢失 | 依赖 **`@PreDestroy`** 正常写回 `chat-pdf.json`；强杀进程可能导致未持久化 |

---

## 12. 构建与启动命令（后端）

```bash
# 项目根目录
mvn -q -DskipTests package
mvn spring-boot:run
```

默认 Web 端口以 Spring Boot 为准（一般为 **8080**）。若与前端开发代理不一致，需同步修改前端代理或 `VITE_API_BASE` 等配置。

---

## 13. 文档与代码一致性

本文档依据仓库中 **`pom.xml`**、**`application.yaml`** 及 **`src/main/java/org/erbu/**`** 下 Java 源文件整理。若后续增删接口或 Bean，请以代码为准并更新本 README。

---

## 14. 前端与后端联调（`frontend/`）

仓库内 Vue 前端通过 **相对路径** 访问 `/ai/...`。开发环境下由 **Vite 开发服务器** 把 `/ai` **代理**到 Spring Boot（默认 `http://localhost:8080`），配置见 `frontend/vite.config.ts` 中的 `server.proxy` 与 **`preview.proxy`**（`npm run preview` 也会转发 `/ai`，避免仅 dev 有代理而出现 **`Failed to fetch`**）。

| 场景 | 建议 |
|------|------|
| 日常开发 | 先启动后端（8080），在 `frontend` 目录执行 **`npm run dev`**，用终端输出的本地 URL 打开页面 |
| 预览构建产物 | **`npm run preview`**（需已配置 `preview.proxy`）且后端已启动 |
| 前端与 API 不同源 | 构建时设置环境变量 **`VITE_API_BASE=http://主机:8080`**（无前缀时由 `App.vue` 中 `api()` 拼接），并重新 **`npm run build`** |
| 直接打开 `dist/index.html` | **不推荐**：`file://` 下 `fetch('/ai/...')` 无法指向后端 |

流式接口返回 **`text/html;charset=utf-8`** 的字符流，前端用 `fetch` + `ReadableStream` 按块追加到界面即可（实现见 `frontend/src/App.vue`）。

---

## 15. Maven 与依赖仓库

- 默认使用用户目录下 **`~/.m2/settings.xml`** 中的镜像与仓库配置。
- 若公司/地区镜像异常，可使用项目根目录可选文件 **`settings-nomirror.xml`**（仅 Central、无 mirror），例如：

```bash
mvn -s settings-nomirror.xml -U clean package
```

拉取 **`spring-ai-*`** 等依赖仍需能访问 Maven Central（或等价仓库）；若 TLS/网络超时，需检查代理、DNS（例如异常解析到 `198.18.*` 等）或换网络环境。

---

## 16. HTTP 调用示例（cURL）

以下假定后端运行在 **`http://localhost:8080`**。流式接口会持续输出直至连接结束，可用 **`Ctrl+C`** 中断。

**普通聊天（Ollama）**

```bash
curl -N "http://localhost:8080/ai/chat?prompt=你好&chatId=test-chat-1"
```

**智能客服（DashScope 对话 + 工具）**

```bash
curl -N "http://localhost:8080/ai/service?prompt=优惠券怎么用&chatId=test-svc-1"
```

**剧情游戏**

```bash
curl -N "http://localhost:8080/ai/game?prompt=开始游戏&chatId=test-game-1"
```

**ChatPDF：上传（需本地 PDF 文件路径）**

```bash
curl -s -o upload-result.txt -w "%{http_code}" -X POST \
  "http://localhost:8080/ai/pdf/upload/your-chat-id-here" \
  -F "file=@/path/to/document.pdf"
```

**ChatPDF：对话（`chatId` 必须与上传路径中的一致）**

```bash
curl -N "http://localhost:8080/ai/pdf/chat?prompt=文档主要内容是什么&chatId=your-chat-id-here"
```

**会话 ID 列表与历史**

```bash
curl -s "http://localhost:8080/ai/history/chat"
curl -s "http://localhost:8080/ai/history/chat/test-chat-1"
```

---

## 17. 核心 Spring Bean 关系（示意）

下列依赖便于理解「谁注入谁」；箭头表示构造注入或 `@Bean` 方法参数依赖。

```mermaid
flowchart TB
  subgraph controllers [Controllers]
    CC[ChatController]
    GC[GameController]
    SC[ServiceController]
    PC[PdfController]
    HC[ChatHistoryController]
  end

  subgraph config [CommonConfiguration]
    CM[(ChatMemory)]
    VS[(VectorStore)]
    CLI[chatClient]
    GCI[gameChatClient]
    PCI[pdfChatClient]
    SCI[serviceChatClient]
  end

  subgraph models [Spring AI Models]
    OCM[OllamaChatModel]
    OAI[OpenAiChatModel]
    OEM[OpenAiEmbeddingModel]
  end

  subgraph infra [Infra]
    LCFS[LocalChatPdfFileService]
    REPO[InMemoryChatHistoryRespository]
    TOOLS[LocalLifeKbTools]
  end

  OCM --> CLI
  OCM --> GCI
  CM --> CLI
  CM --> GCI
  CM --> PCI
  CM --> SCI

  OAI --> PCI
  OAI --> SCI
  OEM --> VS
  VS --> PCI
  VS --> LCFS
  TOOLS --> SCI

  CLI --> CC
  GCI --> GC
  SCI --> SC
  PCI --> PC
  LCFS --> PC
  CM --> HC
  REPO --> HC
  CC --> REPO
  SC --> REPO
  PC --> REPO
```

**说明**：`GameController` 当前未注入 `ChatHistoryRepository`，故上图未画 `GC --> REPO`；若希望游戏会话也出现在 `/ai/history/game`，需在 `GameController` 中补充与 `ChatController` 相同的 `save` 调用。

---

## 18. 测试

- **`SpringAiApplicationTests`**：`@SpringBootTest` + 空 `contextLoads()`，仅验证 **Spring 上下文能启动**。
- 运行测试会尝试加载全部 Bean（含 Ollama / OpenAI 客户端配置）；若环境变量缺失，部分场景可能需 **`@MockBean`** 或测试 profile 才能稳定通过 CI，当前仓库未做该拆分。

```bash
mvn test
```

---

## 19. 安全与上线注意（简要）

| 项 | 说明 |
|----|------|
| **API Key** | `DASHSCOPE_API_KEY` 勿提交到 Git；生产用密钥托管或环境注入 |
| **CORS** | 当前 **`allowedOrigins("*")`** 适合本地与演示；生产建议改为明确域名列表 |
| **GET 传参** | 对话与 PDF 聊天将 **`prompt` 放在 URL** 中，过长可能被代理截断或进入访问日志；敏感内容建议后续改为 POST + body |
| **会话与记忆** | 均在 **进程内存**；多实例部署时不会共享，需自行接 Redis 等若要做集群 |
| **PDF 存储** | 文件落在 **`data/chatpdf/`**，注意磁盘权限与备份策略 |

---

## 20. 已知限制与可演进方向

1. **`GameController` 未写入 `ChatHistoryRepository`**：历史列表 `/ai/history/game` 可能为空，与注释「保存会话 id」不完全一致。  
2. **`InMemoryChatHistoryRespository` 类名拼写**：`Respository` 为历史拼写，对外包名无影响，重构时可择机改正。  
3. **MySQL 依赖未使用**：若未来要做用户、订单、持久化聊天记录，可引入 JPA/MyBatis 并删除无用依赖或真正连库。  
4. **向量检索**：当前为 **`SimpleVectorStore` 全内存 + 单机 JSON 持久化**；数据量大时可换 Milvus、PgVector、Elasticsearch 等，并调整 `QuestionAnswerAdvisor` 使用的 `VectorStore` 实现。  
5. **Embedding 与对话均依赖 DashScope 时**：需保证账号额度、模型开通状态与 **`text-embedding-v3` / `qwen-max`** 等配置与控制台一致。

---

## 21. 版本速查

| 组件 | 版本（以 `pom.xml` 为准） |
|------|---------------------------|
| Java | 17 |
| Spring Boot | 3.4.0 |
| Spring AI BOM | 1.1.3 |

若升级 Spring AI 大版本，请重点回归 **MessageChatMemoryAdvisor**、**QuestionAnswerAdvisor** 的 API 与 **spring.ai.retry** 自动配置是否仍需排除。
