# 布欣 Spring AI

一个基于 Spring Boot、Spring AI 和 Vue 3 的多场景 AI 助手，提供普通聊天、剧情游戏、智能客服和 ChatPDF 文档问答。

## 技术栈

- Java 17、Spring Boot 3.4.0、Spring AI 1.1.3
- DeepSeek `deepseek-chat`：聊天、游戏、客服与 PDF 回答
- DashScope `text-embedding-v3`：PDF 向量化
- Vue 3、TypeScript、Vite 6
- `MessageWindowChatMemory`：进程内会话记忆
- `SimpleVectorStore`：本地 PDF 向量存储

## 功能

| 功能 | 接口 | 说明 |
| --- | --- | --- |
| 普通聊天 | `POST /ai/chat` | DeepSeek 流式对话 |
| 剧情游戏 | `POST /ai/game` | 使用游戏系统提示词的流式对话 |
| 智能客服 | `POST /ai/service` | DeepSeek Tool Calling + 本地 FAQ |
| PDF 上传 | `POST /ai/pdf/upload/{chatId}` | 保存 PDF 并调用 DashScope 生成向量 |
| PDF 对话 | `POST /ai/pdf/chat` | 按 `chatId` 隔离的 RAG 问答 |
| PDF 下载 | `GET /ai/pdf/file/{chatId}` | 下载会话关联的 PDF |
| 会话列表 | `GET /ai/history/{type}` | `type` 为 `chat`、`game`、`service` 或 `pdf` |
| 会话内容 | `GET /ai/history/{type}/{chatId}` | 返回最近的会话消息 |

所有聊天接口接收 `application/x-www-form-urlencoded`：

```text
prompt=你好&chatId=550e8400-e29b-41d4-a716-446655440000
```

`chatId` 必须是标准 UUID。不同功能使用独立的内存会话命名空间，不会因 UUID 相同而串话。流式响应类型为 `text/plain`。

## 配置

启动前设置以下环境变量：

```powershell
$env:DEEPSEEK_API_KEY = "your-deepseek-key"
$env:DASHSCOPE_API_KEY = "your-dashscope-key"
```

可选配置：

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `CHATPDF_DATA_DIR` | `data/chatpdf` | PDF、映射和向量文件目录 |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许跨域访问的前端地址 |

主要配置位于 `src/main/resources/application.yaml`。

## 本地运行

后端：

```powershell
mvn spring-boot:run
```

默认地址为 `http://localhost:8080`。后端同时提供 `src/main/resources/static` 中已经构建的 Vue 页面。

前端开发模式：

```powershell
cd frontend
npm ci
npm run dev
```

Vite 会将 `/ai` 代理到 `http://localhost:8080`。

## 构建和测试

```powershell
mvn test

cd frontend
npm ci
npm run build
npm audit
```

将前端 `dist` 内容同步到 `src/main/resources/static` 后，再执行后端打包：

```powershell
mvn package
```

## ChatPDF 数据

运行时数据结构：

```text
data/chatpdf/
├── pdfs/
├── chat-pdf.properties
└── chat-pdf.json
```

- 上传同一会话的新 PDF 时，会删除该会话的旧向量，避免重复或过期检索。
- PDF、映射和向量会在上传成功后立即持久化。
- `data/chatpdf` 已加入 `.gitignore`，不要将用户 PDF、提取文本或向量文件提交到仓库。
- 测试使用 `target/test-data`，不会读取或重写正式数据目录。

## 安全说明

项目已限制 CORS、校验 UUID、检查 PDF 文件签名并隔离不同类型的会话，但目前仍未实现用户登录和资源级授权。

在部署到公网前，必须增加身份认证，并校验当前用户是否有权访问指定的会话和 PDF。仓库中已经被 Git 跟踪的历史 PDF 也需要单独从 Git 历史中清理。
