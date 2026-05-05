# AgentLab 独立 Vue 工作台改造设计

日期：2026-05-05

## 背景

AgentLab 当前是 Spring Boot 3 / Spring AI Alibaba 项目，已有简单 Thymeleaf UI：文档上传/列表、创建会话、非流式问答，以及占位文档详情页。后端已经提供基础 REST 和 SSE 接口，但 UI 仍是 demo 级页面，缺少独立前端工程、SPA 状态模型、文档详情、会话管理、运行状态和可扩展后台骨架。

本次改造目标是把前端升级为同仓库下的独立 Vue 项目，做成完整可用的 AgentLab 工作台，同时为未来后台产品骨架扩展预留口子。

## 已确认决策

- 范围：完整 AgentLab 工作台，而不是只替换现有 Thymeleaf UI。
- 扩展：为未来后台骨架预留路由、模块、API 类型层、配置边界。
- 仓库：同仓库新增 `/frontend`。
- 交付：Vite 独立开发；生产构建后由 Spring Boot 托管静态文件。
- 布局：三栏工作台。
- 技术栈：Vue 3 + Vite + TypeScript + Arco Design Vue。
- 后端：允许前后端一起产品化，补齐工作台所需 API。
- 权限：一期不做登录；保留前端路由 meta、API client 拦截器和后端接口分组扩展点。

## 总体架构

项目采用同仓库双项目结构：

```text
agent-lab/
  pom.xml
  src/main/java/...              # Spring Boot API + 静态托管
  src/main/resources/...
  frontend/
    package.json
    vite.config.ts
    src/
      app/                       # 应用启动、路由、全局 providers
      layouts/                   # 三栏工作台布局
      modules/
        chat/                    # 聊天、SSE、引用
        knowledge/               # 文档列表、上传、详情、删除、重试
        runs/                    # 运行状态
        settings/                # 配置查看
      shared/
        api/                     # typed API client
        components/              # 通用业务组件
        stores/                  # Pinia stores
        styles/
```

开发模式下，`frontend` 使用 Vite dev server，`/api` 代理到 Spring Boot。生产模式下，Vue 构建产物由 Spring Boot 托管为单页应用；`/api/**` 保持 REST/SSE，其他前端路由 fallback 到 `index.html`。

后端逐步移除 Thymeleaf 页面职责，保留 API、SSE 和静态资源托管能力。API 契约一期用手写 TypeScript 类型维护，不引入 OpenAPI 自动生成；等 DTO 稳定后再考虑 `springdoc` 到 `openapi-typescript` 的生成链路。

## 页面与交互

工作台采用三栏布局：

- 左栏：全局导航，包含 `Chat`、`Knowledge`、`Runs`、`Settings`。
- 中栏：当前模块上下文。Chat 页显示知识库列表、上传入口、状态筛选和失败重试；Knowledge 页显示更完整的文档管理上下文。
- 右栏：主工作区。Chat 页显示对话流、SSE 输出、引用来源和检索状态；Knowledge 页显示文档详情、chunk 摘要、元数据和错误信息。

一期页面：

```text
/chat
  RAG 聊天主工作台：文档上下文 + 流式问答 + 引用来源

/knowledge
  文档管理：上传、列表、详情、删除、失败重试

/runs
  运行状态：展示健康检查、模型、数据库、向量库状态

/settings
  配置查看：展示后端暴露的非敏感配置，例如模型名、上传限制、检索参数
```

移动端策略：

- 左栏折叠为抽屉或底部导航。
- 中栏变成可收起上下文面板。
- 聊天主区优先展示，上传和引用入口通过面板进入。

交互要求：

- 上传文档后不刷新页面，文档列表局部更新。
- 文档状态用 badge/progress 展示，失败状态提供重试和删除。
- 聊天默认使用 SSE 流式接口。
- streaming 时输入区提供“停止生成”；停止后允许继续发新问题。
- 聊天失败保留用户问题和失败 assistant 消息，提供重试。
- 引用来源不塞进回答正文，在右侧独立展示；点击引用跳转到文档详情。
- 路由 meta 预留 `requiresAuth` 和 `permission` 字段，但一期不启用登录。

## API 设计

一期后端补齐工作台所需 API：

```text
Documents
GET    /api/documents
POST   /api/documents
GET    /api/documents/{documentId}
DELETE /api/documents/{documentId}
POST   /api/documents/{documentId}/retry

Conversations
POST   /api/conversations
GET    /api/conversations
GET    /api/conversations/{conversationId}
GET    /api/conversations/{conversationId}/messages
DELETE /api/conversations/{conversationId}
POST   /api/conversations/{conversationId}/messages
POST   /api/conversations/{conversationId}/stream

Runtime
GET    /api/runtime/status
GET    /api/runtime/settings
```

前端主要类型：

```ts
type DocumentItem = {
  id: string
  filename: string
  contentType: string
  fileSize: number
  status: 'UPLOADING' | 'PROCESSING' | 'READY' | 'FAILED'
  errorMessage?: string
  chunkCount?: number
  createdAt?: string
  updatedAt?: string
}

type ConversationDetail = {
  id: string
  title: string
  status: 'READY' | 'STREAMING' | 'FAILED'
  createdAt: string
  updatedAt: string
}

type ChatMessage = {
  id: string
  role: 'USER' | 'ASSISTANT'
  content: string
  citations: Citation[]
  createdAt: string
  errorMessage?: string
}
```

SSE 推荐升级为结构化事件：

```text
retrieval_started
retrieval_completed { citations, elapsedMs }
token { content }
completed { messageId, citations }
error { code, message }
```

如果后端结构化 SSE 改造成本高，第一版可保留 token 兼容；但前端 API 层必须封装成统一事件模型，避免组件直接依赖底层事件格式。

## 前端状态模型

- `documentsStore`：文档列表、上传队列、详情、删除、重试。
- `chatStore`：当前会话、消息列表、SSE 流状态、引用来源、重试上一问。
- `runtimeStore`：健康状态、模型/数据库/向量库状态、只读配置。
- `apiClient`：统一 baseURL、错误解析、请求取消、未来 auth token 注入口。
- `streamChat(conversationId, message, handlers)`：封装 SSE/ReadableStream，组件不直接处理 fetch 细节。

聊天状态枚举：

```text
idle
creating_conversation
retrieving
streaming
completed
failed
cancelled
```

## 错误处理

后端沿用并稳定现有 `ErrorResponse`：

```json
{
  "code": "DOCUMENT_NOT_FOUND",
  "message": "Document not found",
  "timestamp": "2026-05-05T00:00:00Z"
}
```

新增稳定错误码：

- `DOCUMENT_NOT_FOUND`
- `DOCUMENT_INGEST_FAILED`
- `CONVERSATION_NOT_FOUND`
- `CHAT_STREAM_FAILED`
- `INVALID_REQUEST`
- `RUNTIME_STATUS_UNAVAILABLE`

前端统一解析为 `AppError`，页面不直接处理原始 `fetch` 错误。SSE 断开区分用户取消、网络/后端异常和模型输出异常。

错误展示规则：

- 上传失败显示在上传区域。
- 文档解析失败显示在文档卡片和详情页。
- 聊天失败显示在 assistant 消息气泡内，并提供重试。
- Runtime 页单项失败只标红当前服务，不阻塞其他状态展示。

## 后端改造范围

后端需要补齐：

- 文档详情查询、删除、失败重试。
- 会话列表、会话详情、消息历史、会话删除。
- Runtime 状态和非敏感配置读取。
- SPA fallback：非 `/api/**` 路由返回 `index.html`。
- Thymeleaf 页面逐步下线；可在实现中移除 `spring-boot-starter-thymeleaf`，前提是测试同步调整。
- SSE 事件结构化或通过兼容层支撑前端统一事件模型。

## 测试策略

后端验证：

```bash
mvn test
```

覆盖：

- 文档详情/删除/重试。
- 会话列表/详情/消息历史/删除。
- SSE session 结构化事件或兼容封装。
- `ErrorResponse` 错误码。
- SPA fallback 行为。

前端验证：

```bash
npm run typecheck
npm run test
npm run build
```

建议测试范围：

- Vitest：API client、stores、SSE parser、状态 reducer。
- Vue Test Utils：上传、发送、停止生成、重试、错误展示。
- Playwright 可作为后续增强；一期不强制，除非实现阶段 UI 复杂度明显上升。

## 验收标准

- Vite dev server 通过代理能完整使用 Spring Boot API/SSE。
- Spring Boot 启动后能直接访问 Vue SPA。
- `/chat`、`/knowledge`、`/runs`、`/settings` 路由刷新不 404。
- 文档上传、列表、详情、删除、失败重试可用。
- 聊天创建会话、流式输出、停止生成、失败重试、引用展示可用。
- Runtime 页能展示数据库、向量库、模型配置状态。
- 后端 `mvn test` 通过。
- 前端 typecheck/test/build 通过。
- 核心功能不依赖 Thymeleaf 页面。

## 非目标

- 一期不做登录、用户、角色、菜单权限和 token 刷新。
- 一期不做多租户、团队空间、配额计费。
- 一期不做完整 trace/observability 平台。
- 一期不引入 OpenAPI 类型生成链路。
- 一期不把前端拆成独立仓库。
