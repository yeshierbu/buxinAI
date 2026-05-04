<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'

type Mode = 'chat' | 'service' | 'pdf'
type Role = 'user' | 'assistant'

interface Msg {
  role: Role
  content: string
}

interface Conversation {
  id: string // 内部会话ID（不展示）
  title: string
  mode: Mode
  pdfUploaded?: boolean
  messages: Msg[]
  updatedAt: number
}

const STORAGE_KEY = 'springai_deepseek_ui_v1'

/** 同域相对路径（依赖 Vite proxy）；跨域静态部署时构建前设置 VITE_API_BASE=http://后端:8080 */
const apiBase = (import.meta.env.VITE_API_BASE as string | undefined)?.replace(/\/$/, '') ?? ''
function api(path: string) {
  const p = path.startsWith('/') ? path : `/${path}`
  return `${apiBase}${p}`
}

function newId() {
  return globalThis.crypto?.randomUUID?.() ?? String(Date.now())
}

function shortTitle(text: string) {
  const t = text.trim().replace(/\s+/g, ' ')
  return t.length > 18 ? t.slice(0, 18) + '…' : t || '新对话'
}

function loadState(): Conversation[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw) as Conversation[]
    if (!Array.isArray(parsed)) return []
    return parsed
      .filter((c) => c && typeof c.id === 'string' && Array.isArray(c.messages))
      .map((c) => ({
        id: c.id,
        title: c.title || '新对话',
        mode: c.mode || 'chat',
        pdfUploaded: !!c.pdfUploaded,
        messages: c.messages.map((m: any) => ({
          role: m?.role === 'user' ? 'user' : 'assistant',
          content: String(m?.content ?? ''),
        })),
        updatedAt: typeof c.updatedAt === 'number' ? c.updatedAt : Date.now(),
      }))
  } catch {
    return []
  }
}

function saveState(convs: Conversation[]) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(convs))
}

const conversations = ref<Conversation[]>([])
const currentId = ref<string>('')
const prompt = ref('')
const loading = ref(false)
const error = ref<string | null>(null)
const abortCtrl = ref<AbortController | null>(null)
const pdfFile = ref<File | null>(null)

const current = computed(() => conversations.value.find((c) => c.id === currentId.value) ?? null)
const sortedConversations = computed(() =>
  [...conversations.value].sort((a, b) => b.updatedAt - a.updatedAt),
)

const headerTitle = computed(() => current.value?.title ?? '新对话')
const headerSub = computed(() => {
  const m = current.value?.mode ?? 'chat'
  if (m === 'chat') return '对话机器人'
  if (m === 'service') return '智能客服'
  return 'ChatPDF'
})

function ensureCurrent() {
  if (current.value) return
  const c: Conversation = {
    id: newId(),
    title: '新对话',
    mode: 'chat',
    messages: [],
    updatedAt: Date.now(),
  }
  conversations.value.unshift(c)
  currentId.value = c.id
}

function newConversation(mode: Mode = 'chat') {
  const c: Conversation = {
    id: newId(),
    title: mode === 'pdf' ? 'ChatPDF' : mode === 'service' ? '智能客服' : '新对话',
    mode,
    messages: [],
    updatedAt: Date.now(),
  }
  conversations.value.unshift(c)
  currentId.value = c.id
  prompt.value = ''
  error.value = null
  pdfFile.value = null
}

function selectConversation(id: string) {
  currentId.value = id
  prompt.value = ''
  error.value = null
  pdfFile.value = null
}

function deleteConversation(id: string) {
  const idx = conversations.value.findIndex((c) => c.id === id)
  if (idx >= 0) conversations.value.splice(idx, 1)
  if (currentId.value === id) {
    currentId.value = conversations.value[0]?.id ?? ''
  }
}

function stop() {
  abortCtrl.value?.abort()
  abortCtrl.value = null
  loading.value = false
}

function qs(params: Record<string, string>) {
  const u = new URLSearchParams(params)
  return u.toString()
}

async function readStreamAsText(resp: Response, onChunk: (s: string) => void) {
  const body = resp.body
  if (!body) {
    onChunk(await resp.text())
    return
  }
  const reader = body.getReader()
  const decoder = new TextDecoder('utf-8')
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    onChunk(decoder.decode(value, { stream: true }))
  }
}

const scrollRef = ref<HTMLElement | null>(null)
async function scrollToBottom() {
  await nextTick()
  const el = scrollRef.value
  if (!el) return
  el.scrollTop = el.scrollHeight
}

function endpointForMode(mode: Mode) {
  if (mode === 'chat') return api('/ai/chat')
  if (mode === 'service') return api('/ai/service')
  return api('/ai/pdf/chat')
}

async function send() {
  ensureCurrent()
  const c = current.value!
  const text = prompt.value.trim()
  if (!text || loading.value) return

  error.value = null
  loading.value = true
  abortCtrl.value = new AbortController()

  if (c.messages.length === 0) {
    c.title = shortTitle(text)
  }
  c.messages.push({ role: 'user', content: text })
  const assistantMsg: Msg = { role: 'assistant', content: '' }
  c.messages.push(assistantMsg)
  c.updatedAt = Date.now()
  prompt.value = ''
  await scrollToBottom()

  try {
    const url = `${endpointForMode(c.mode)}?${qs({ prompt: text, chatId: c.id })}`
    const resp = await fetch(url, { signal: abortCtrl.value.signal })
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`)
    await readStreamAsText(resp, (chunk) => {
      assistantMsg.content += chunk
    })
  } catch (e: any) {
    if (e?.name !== 'AbortError') {
      error.value = e?.message ?? String(e)
      assistantMsg.content = `（请求失败）${error.value}`
    }
  } finally {
    loading.value = false
    abortCtrl.value = null
    c.updatedAt = Date.now()
    await scrollToBottom()
  }
}

async function uploadPdf() {
  ensureCurrent()
  const c = current.value!
  if (c.mode !== 'pdf' || !pdfFile.value || loading.value) return
  error.value = null
  loading.value = true
  abortCtrl.value = new AbortController()
  try {
    const form = new FormData()
    form.append('file', pdfFile.value)
    const resp = await fetch(api(`/ai/pdf/upload/${encodeURIComponent(c.id)}`), {
      method: 'POST',
      body: form,
      signal: abortCtrl.value.signal,
    })
    const text = await resp.text()
    if (!resp.ok) throw new Error(text || `HTTP ${resp.status}`)
    c.pdfUploaded = true
    c.messages.push({ role: 'assistant', content: 'PDF 上传成功，可以开始提问了。' })
    c.updatedAt = Date.now()
    await scrollToBottom()
  } catch (e: any) {
    if (e?.name !== 'AbortError') {
      error.value = e?.message ?? String(e)
    }
  } finally {
    loading.value = false
    abortCtrl.value = null
  }
}

function parseFilenameFromDisposition(disposition: string | null) {
  if (!disposition) return null
  const m = /filename="([^"]+)"/.exec(disposition)
  return m?.[1] ?? null
}

async function downloadPdf() {
  ensureCurrent()
  const c = current.value!
  if (c.mode !== 'pdf' || loading.value) return
  error.value = null
  loading.value = true
  abortCtrl.value = new AbortController()
  try {
    const resp = await fetch(api(`/ai/pdf/file/${encodeURIComponent(c.id)}`), {
      signal: abortCtrl.value.signal,
    })
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`)
    const filename =
      parseFilenameFromDisposition(resp.headers.get('Content-Disposition')) ?? `${c.id}.pdf`
    const blob = await resp.blob()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = decodeURIComponent(filename)
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (e: any) {
    if (e?.name !== 'AbortError') {
      error.value = e?.message ?? String(e)
    }
  } finally {
    loading.value = false
    abortCtrl.value = null
  }
}

onMounted(() => {
  conversations.value = loadState()
  currentId.value = conversations.value[0]?.id ?? ''
  ensureCurrent()
})

watch(
  conversations,
  (v) => {
    saveState(v)
  },
  { deep: true },
)
</script>

<template>
  <div class="ds">
    <aside class="ds-sidebar">
      <div class="ds-brand">
        <div class="ds-logo">deepseek</div>
        <button class="ds-new" @click="newConversation('chat')">开启新对话</button>
      </div>

      <div class="ds-nav">
        <button class="ds-navbtn" @click="newConversation('chat')">对话机器人</button>
        <button class="ds-navbtn" @click="newConversation('service')">智能客服</button>
        <button class="ds-navbtn" @click="newConversation('pdf')">ChatPDF</button>
      </div>

      <div class="ds-list">
        <div class="ds-list-title">会话</div>
        <button
          v-for="c in sortedConversations"
          :key="c.id"
          class="ds-item"
          :class="{ on: c.id === currentId }"
          @click="selectConversation(c.id)"
        >
          <div class="ds-item-main">
            <div class="ds-item-title">{{ c.title }}</div>
            <div class="ds-item-sub">
              {{ c.mode === 'chat' ? '对话' : c.mode === 'service' ? '客服' : 'PDF' }}
            </div>
          </div>
          <button class="ds-item-del" title="删除" @click.stop="deleteConversation(c.id)">×</button>
        </button>
      </div>
    </aside>

    <main class="ds-main">
      <header class="ds-header">
        <div class="ds-header-left">
          <div class="ds-title">{{ headerTitle }}</div>
          <div class="ds-sub">{{ headerSub }}</div>
        </div>
        <div class="ds-header-right">
          <template v-if="current?.mode === 'pdf'">
            <label class="ds-upload">
              <input
                type="file"
                accept="application/pdf"
                @change="(e:any) => { pdfFile = e.target.files?.[0] ?? null }"
              />
              选择PDF
            </label>
            <button class="ds-btn" :disabled="loading || !pdfFile" @click="uploadPdf">上传</button>
            <button class="ds-btn ghost" :disabled="loading" @click="downloadPdf">下载</button>
          </template>
          <button class="ds-btn danger" :disabled="!loading" @click="stop">停止</button>
        </div>
      </header>

      <section class="ds-chat" ref="scrollRef">
        <div v-if="!current || current.messages.length === 0" class="ds-empty">
          <div class="ds-empty-title">你好，我是 AI 助手</div>
          <div class="ds-empty-sub">
            {{ current?.mode === 'pdf' ? '先上传 PDF，然后提问' : '请输入你的问题' }}
          </div>
        </div>

        <div v-for="(m, idx) in current?.messages ?? []" :key="idx" class="ds-msg" :class="m.role">
          <div class="ds-bubble">
            <pre class="ds-text">{{ m.content }}</pre>
          </div>
        </div>
      </section>

      <footer class="ds-input">
        <div v-if="error" class="ds-error">错误：{{ error }}</div>
        <div class="ds-input-row">
          <textarea
            v-model="prompt"
            class="ds-textarea"
            placeholder="给我发消息…"
            @keydown.enter.exact.prevent="send"
          />
          <button class="ds-send" :disabled="loading || !prompt.trim()" @click="send">发送</button>
        </div>
        <div class="ds-footnote">Enter 发送，Shift+Enter 换行</div>
      </footer>
    </main>
  </div>
</template>
