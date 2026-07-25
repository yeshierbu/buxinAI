<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from "vue";

type Mode = "chat" | "service" | "pdf";
type Role = "user" | "assistant";
type ThemeMode =
  | "spring"
  | "minimal"
  | "dark"
  | "muted"
  | "custom"
  | "custom1"
  | "custom2"
  | "custom3";

interface Msg {
  role: Role;
  content: string;
}

interface Conversation {
  id: string;
  title: string;
  mode: Mode;
  pdfUploaded?: boolean;
  messages: Msg[];
  updatedAt: number;
}

interface ThemeColors {
  primary: string;
  secondary: string;
  background: string;
  text: string;
  accent: string;
  userBubble: string;
  assistantBubble: string;
  navigation: string;
  inputArea: string;
}

interface ThemeSettings {
  theme: ThemeMode;
  colors: ThemeColors;
  animations: boolean;
  animationDuration: string;
}

interface UserSettings {
  username: string;
  email: string;
  avatar: string;
  autoSave: boolean;
}

const STORAGE_KEY = "springai_deepseek_ui_v1";
const SETTINGS_KEY = "springai_deepseek_ui_settings";
const CUSTOM_THEMES_KEY = "springai_deepseek_custom_themes";
const USER_KEY = "springai_deepseek_user";

const themes: Record<ThemeMode, ThemeColors> = {
  spring: {
    primary: "#FFB6C1",
    secondary: "#98FB98",
    background: "#FFF5F5",
    text: "#2D3748",
    accent: "#FFD700",
    userBubble: "#FFB6C1",
    assistantBubble: "#98FB98",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  minimal: {
    primary: "#F8F9FA",
    secondary: "#E9ECEF",
    background: "#FFFFFF",
    text: "#1A1A1A",
    accent: "#DEE2E6",
    userBubble: "#E2E8F0",
    assistantBubble: "#E2E8F0",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  dark: {
    primary: "#1A1A1A",
    secondary: "#2D3748",
    background: "#0F1419",
    text: "#E2E8F0",
    accent: "#4A5568",
    userBubble: "#4A5568",
    assistantBubble: "#2D3748",
    navigation: "#1A1A1A",
    inputArea: "#1A1A1A",
  },
  muted: {
    primary: "#A8A2C6",
    secondary: "#B8D8BE",
    background: "#FAF7F4",
    text: "#5C6B73",
    accent: "#E8C4C4",
    userBubble: "#A8A2C6",
    assistantBubble: "#B8D8BE",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  custom: {
    primary: "#FFB6C1",
    secondary: "#98FB98",
    background: "#FFF5F5",
    text: "#2D3748",
    accent: "#FFD700",
    userBubble: "#FFB6C1",
    assistantBubble: "#98FB98",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  custom1: {
    primary: "#FFB6C1",
    secondary: "#98FB98",
    background: "#FFF5F5",
    text: "#2D3748",
    accent: "#FFD700",
    userBubble: "#FFB6C1",
    assistantBubble: "#98FB98",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  custom2: {
    primary: "#FFB6C1",
    secondary: "#98FB98",
    background: "#FFF5F5",
    text: "#2D3748",
    accent: "#FFD700",
    userBubble: "#FFB6C1",
    assistantBubble: "#98FB98",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
  custom3: {
    primary: "#FFB6C1",
    secondary: "#98FB98",
    background: "#FFF5F5",
    text: "#2D3748",
    accent: "#FFD700",
    userBubble: "#FFB6C1",
    assistantBubble: "#98FB98",
    navigation: "#FFFFFF",
    inputArea: "#FFFFFF",
  },
};

const defaultSettings: ThemeSettings = {
  theme: "spring",
  colors: { ...themes.spring },
  animations: true,
  animationDuration: "0.3s",
};

const defaultUserSettings: UserSettings = {
  username: "用户",
  email: "",
  avatar: "",
  autoSave: true,
};

function cloneThemeSettings(settings: ThemeSettings): ThemeSettings {
  return {
    ...settings,
    colors: { ...settings.colors },
  };
}

const apiBase =
  (import.meta.env.VITE_API_BASE as string | undefined)?.replace(/\/$/, "") ??
  "";
function api(path: string) {
  const p = path.startsWith("/") ? path : `/${path}`;
  return `${apiBase}${p}`;
}

function newId() {
  if (globalThis.crypto?.randomUUID) {
    return globalThis.crypto.randomUUID();
  }
  return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (char) => {
    const random = Math.floor(Math.random() * 16);
    const value = char === "x" ? random : (random & 0x3) | 0x8;
    return value.toString(16);
  });
}

function isUuid(value: string) {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
    value,
  );
}

function shortTitle(text: string) {
  const t = text.trim().replace(/\s+/g, " ");
  return t.length > 18 ? t.slice(0, 18) + "…" : t || "新对话";
}

function loadState(): Conversation[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as Conversation[];
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((c) => c && typeof c.id === "string" && Array.isArray(c.messages))
      .map((c) => {
        const mode: Mode =
          c.mode === "service" || c.mode === "pdf" ? c.mode : "chat";
        return {
          id: isUuid(c.id) ? c.id : newId(),
          title: c.title || "新对话",
          mode,
          pdfUploaded: !!c.pdfUploaded,
          messages: c.messages.map((m: any) => ({
            role: m?.role === "user" ? "user" : "assistant",
            content: String(m?.content ?? ""),
          })),
          updatedAt: typeof c.updatedAt === "number" ? c.updatedAt : Date.now(),
        };
      });
  } catch {
    return [];
  }
}

function saveState(convs: Conversation[]) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(convs));
  } catch (saveError) {
    console.error("保存对话失败:", saveError);
  }
}

const conversations = ref<Conversation[]>([]);
const currentId = ref<string>("");
const prompt = ref("");
const loading = ref(false);
const error = ref<string | null>(null);
const abortCtrl = ref<AbortController | null>(null);
const pdfFile = ref<File | null>(null);

const showNewDialog = ref(false);
const showSettings = ref(false);
const showUserSettings = ref(false);

const currentSettings = ref<ThemeSettings>(
  cloneThemeSettings(defaultSettings),
);
const previewSettings = ref<ThemeSettings>(
  cloneThemeSettings(defaultSettings),
);
const userSettings = ref<UserSettings>({ ...defaultUserSettings });
const isPreviewing = ref(false);
const themeAnimationKey = ref(0);

type CustomThemeSlot = "custom1" | "custom2" | "custom3";
interface CustomThemes {
  custom1?: ThemeSettings;
  custom2?: ThemeSettings;
  custom3?: ThemeSettings;
}
const customThemes = ref<CustomThemes>({});

function loadCustomThemes(): CustomThemes {
  try {
    const saved = localStorage.getItem(CUSTOM_THEMES_KEY);
    if (saved) {
      return JSON.parse(saved) as CustomThemes;
    }
  } catch (error) {
    console.error("加载自定义主题失败:", error);
  }
  return {};
}

function saveCustomThemes() {
  localStorage.setItem(CUSTOM_THEMES_KEY, JSON.stringify(customThemes.value));
}

function loadCustomTheme(slot: CustomThemeSlot) {
  const theme = customThemes.value[slot];
  if (theme) {
    previewSettings.value = {
      ...cloneThemeSettings(theme),
      theme: slot,
    };
    previewTheme();
  }
}

function saveToCustomSlot(slot: CustomThemeSlot) {
  customThemes.value[slot] = {
    ...cloneThemeSettings(previewSettings.value),
    theme: slot,
  };
  saveCustomThemes();
}

function loadSettings(): ThemeSettings {
  try {
    const saved = localStorage.getItem(SETTINGS_KEY);
    if (saved) {
      const loaded = JSON.parse(saved) as ThemeSettings;
      return cloneThemeSettings({
        ...defaultSettings,
        ...loaded,
        colors: {
          ...defaultSettings.colors,
          ...(loaded.colors ?? {}),
        },
      });
    }
  } catch (error) {
    console.error("加载设置失败:", error);
  }
  return cloneThemeSettings(defaultSettings);
}

function loadUserSettings(): UserSettings {
  try {
    const saved = localStorage.getItem(USER_KEY);
    if (saved) {
      const loaded = JSON.parse(saved) as UserSettings;
      return { ...defaultUserSettings, ...loaded };
    }
  } catch (error) {
    console.error("加载用户设置失败:", error);
  }
  return { ...defaultUserSettings };
}

function saveUserSettings(settings: UserSettings) {
  const savedSettings = { ...settings };
  localStorage.setItem(USER_KEY, JSON.stringify(savedSettings));
  userSettings.value = savedSettings;
  if (savedSettings.autoSave) {
    saveState(conversations.value);
  }
}

function applyTheme(settings: ThemeSettings) {
  const style = document.createElement("style");
  style.id = "theme-styles";

  const isMinimal = settings.theme === "minimal";
  const isDark = settings.theme === "dark";

  const css = `
    :root {
      --primary-color: ${settings.colors.primary};
      --secondary-color: ${settings.colors.secondary};
      --background-color: ${settings.colors.background};
      --text-color: ${settings.colors.text};
      --accent-color: ${settings.colors.accent};
      --user-bubble-color: ${settings.colors.userBubble};
      --assistant-bubble-color: ${settings.colors.assistantBubble};
      --navigation-color: ${settings.colors.navigation};
      --input-area-color: ${settings.colors.inputArea};
      --animation-duration: ${settings.animations ? settings.animationDuration : "0s"};
      --shadow: none;
      --gradient: ${isDark ? "#333333" : "linear-gradient(135deg, var(--primary-color), var(--secondary-color))"};
      --muted-text: ${isDark ? "rgba(255, 255, 255, 0.5)" : "rgba(0, 0, 0, 0.4)"};
      --muted-icon: ${isDark ? "rgba(255, 255, 255, 0.3)" : "rgba(0, 0, 0, 0.3)"};
      --border-color: ${isDark ? "rgba(255, 255, 255, 0.1)" : "rgba(0, 0, 0, 0.05)"};
    }

    .ds {
      background: var(--background-color);
      color: ${isDark ? "white" : "var(--text-color)"};
    }

    .ds-sidebar {
      background: ${isDark ? "#1A1A1A" : isMinimal ? "#FFFFFF" : "var(--navigation-color)"};
      border-right: ${isDark ? "1px solid rgba(255,255,255,0.1)" : isMinimal ? "1px solid #E9ECEF" : "1px solid var(--border-color)"};
    }

    .ds-brand {
      background: ${isDark ? "#333333" : isMinimal ? "#FFFFFF" : "var(--gradient)"};
      color: ${isMinimal ? "#1A1A1A" : "white"};
    }

    .ds-brand-title {
      font-weight: 700;
    }

    .ds-bubble {
      padding: 12px 16px;
      border-radius: 12px;
      max-width: 70%;
      margin-bottom: 12px;
      background: white;
    }

    .user-bubble {
      border-left: 4px solid ${isDark ? "#666666" : "var(--user-bubble-color)"};
      margin-left: auto;
    }

    .assistant-bubble {
      border-right: 4px solid ${isDark ? "#666666" : "var(--assistant-bubble-color)"};
    }

    .ds-bubble-content {
      color: #1A1A1A;
    }

    .ds-navbtn {
      background: ${isDark ? "#1A1A1A" : isMinimal ? "transparent" : "var(--navigation-color)"};
      color: ${isDark ? "white" : "var(--text-color)"};
      border: ${isDark ? "1px solid rgba(255,255,255,0.1)" : isMinimal ? "1px solid transparent" : "1px solid var(--border-color)"};
    }

    .ds-navbtn:hover {
      background: ${isDark ? "#2D2D2D" : isMinimal ? "transparent" : "rgba(168, 162, 196, 0.1)"};
      border-color: ${isDark ? "rgba(255,255,255,0.2)" : isMinimal ? "var(--text-color)" : "rgba(255,255,255,0.1)"};
    }

    .ds-navbtn.on {
      background: ${isDark ? "#333333" : isMinimal ? "#F8F9FA" : "rgba(168, 162, 196, 0.2)"};
      border-color: ${isDark ? "rgba(255,255,255,0.2)" : isMinimal ? "var(--text-color)" : "transparent"};
    }

    .ds-input {
      background: ${isDark ? "#333333" : "#F3F4F6"};
      border-top: ${isDark ? "1px solid rgba(0,0,0,0.3)" : "1px solid #E5E7EB"};
    }

    .ds-textarea {
      background: white;
      color: #1A1A1A;
      border: ${isDark ? "1px solid rgba(0,0,0,0.2)" : "1px solid #D1D5DB"};
    }

    .ds-textarea::placeholder {
      color: rgba(0, 0, 0, 0.3);
    }

    .ds-send {
      background: ${isDark ? "#666666" : isMinimal ? "var(--text-color)" : "var(--gradient)"};
      color: white;
      border: none;
    }

    .ds-send:hover:not(:disabled) {
      background: ${isDark ? "#888888" : isMinimal ? "#333333" : "rgba(255, 255, 255, 0.95)"};
      color: ${isDark ? "white" : isMinimal ? "white" : "var(--primary-color)"};
      border: ${isMinimal ? "none" : isDark ? "none" : "1px solid var(--primary-color)"};
    }

    .ds-send:disabled {
      opacity: 0.5;
      cursor: not-allowed;
    }

    .ds-settings-btn, .ds-new {
      background: ${isDark ? "rgba(255,255,255,0.1)" : isMinimal ? "transparent" : "rgba(255, 255, 255, 0.15)"};
      border: ${isDark ? "1px solid rgba(255,255,255,0.2)" : isMinimal ? "1px solid var(--text-color)" : "1px solid rgba(255, 255, 255, 0.2)"};
      color: white;
    }

    .ds-settings-btn:hover, .ds-new:hover {
      background: ${isDark ? "rgba(255,255,255,0.15)" : isMinimal ? "rgba(0,0,0,0.05)" : "rgba(255, 255, 255, 0.25)"};
    }

    .ds-header {
      background: ${isDark ? "#333333" : "#FFFFFF"};
      color: ${isDark ? "white" : "inherit"};
      border-bottom: ${isDark ? "1px solid rgba(0,0,0,0.3)" : "1px solid #E9ECEF"};
    }

    .ds-header .ds-title, .ds-header .ds-sub {
      color: inherit;
    }

    .ds-chat {
      background: ${isDark ? "#0F0F0F" : "var(--background-color)"};
    }

    .ds-empty {
      color: ${isDark ? "white" : "var(--text-color)"};
    }

    .ds-item {
      border-left: 3px solid transparent;
    }

    .ds-item.on {
      border-left-color: ${isDark ? "#888888" : "var(--primary-color)"};
      background: ${isDark ? "#2D2D2D" : isMinimal ? "#F8F9FA" : "rgba(168, 162, 196, 0.1)"};
    }

    .ds-item:hover {
      background: ${isDark ? "#2D2D2D" : isMinimal ? "#F8F9FA" : "rgba(0,0,0,0.02)"};
    }

    .ds-item-del:hover {
      color: ${isDark ? "#FF6B6B" : "#e74c3c"};
    }

    .ds-modal-overlay, .ds-settings-overlay {
      background: ${isDark ? "rgba(0, 0, 0, 0.8)" : "rgba(0, 0, 0, 0.4)"};
      backdrop-filter: blur(4px);
    }

    .ds-modal, .ds-settings {
      background: ${isDark ? "#333333" : "white"};
      color: ${isDark ? "white" : "inherit"};
      box-shadow: ${isDark ? "0 8px 32px rgba(0, 0, 0, 0.5)" : "0 8px 32px rgba(0, 0, 0, 0.15)"};
    }

    .ds-list-title, .ds-item-sub, .ds-sub, .ds-footnote {
      color: ${isDark ? "rgba(255,255,255,0.5)" : "rgba(0,0,0,0.4)"};
    }

    .ds-item-title {
      color: ${isDark ? "white" : "inherit"};
    }

    .footnote-icon, .empty-icon {
      background: ${isDark ? "rgba(255,255,255,0.3)" : "rgba(0,0,0,0.3)"};
    }

    .nav-icon {
      background: var(--primary-color);
    }

    .welcome-line {
      color: ${isDark ? "#888888" : "#000000"};
    }

    .highlight-text {
      color: ${isDark ? "#888888" : isMinimal ? "#000000" : "var(--primary-color)"};
    }

    .ds-btn {
      background: ${isDark ? "#2D2D2D" : "rgba(0, 0, 0, 0.05)"};
      color: ${isDark ? "white" : "inherit"};
    }

    .ds-btn.primary {
      background: ${isDark ? "#444444" : "var(--gradient)"};
      color: white;
    }

    .ds-btn.danger {
      background: ${isDark ? "rgba(255, 107, 107, 0.2)" : "rgba(231, 76, 60, 0.1)"};
      color: ${isDark ? "#FF6B6B" : "#e74c3c"};
    }

    .ds-btn.warning {
      background: ${isDark ? "rgba(255, 193, 7, 0.2)" : "rgba(243, 156, 18, 0.1)"};
      color: ${isDark ? "#FFC107" : "#f39c12"};
    }

    .ds-modal-btn {
      background: ${isDark ? "#2D2D2D" : "white"};
      color: ${isDark ? "white" : "inherit"};
      border: ${isDark ? "1px solid rgba(255,255,255,0.1)" : "1px solid rgba(0,0,0,0.1)"};
    }

    .modal-cancel {
      background: ${isDark ? "#444444" : "rgba(0, 0, 0, 0.05)"};
    }

    .ds-upload {
      border-color: ${isDark ? "rgba(255,255,255,0.2)" : "rgba(0, 0, 0, 0.2)"};
      color: ${isDark ? "white" : "inherit"};
    }

    .del-icon {
      background: ${isDark ? "rgba(255,255,255,0.3)" : "rgba(0,0,0,0.3)"};
    }

    .loading-dot {
      background: ${isDark ? "#888888" : "var(--primary-color)"};
    }
  `;

  const oldStyle = document.getElementById("theme-styles");
  if (oldStyle) {
    oldStyle.remove();
  }

  style.textContent = css;
  document.head.appendChild(style);
}

function saveSettings(settings: ThemeSettings) {
  try {
    const savedSettings = cloneThemeSettings(settings);
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(savedSettings));
    currentSettings.value = savedSettings;
    previewSettings.value = cloneThemeSettings(savedSettings);
    applyTheme(savedSettings);
    isPreviewing.value = false;
  } catch (error) {
    console.error("保存设置失败:", error);
  }
}

function previewTheme() {
  applyTheme(previewSettings.value);
  isPreviewing.value = true;
}

function resetSettings() {
  saveSettings(cloneThemeSettings(defaultSettings));
}

function setTheme(theme: ThemeMode) {
  const baseTheme = theme.startsWith("custom") ? "custom" : theme;
  previewSettings.value = {
    theme,
    colors: { ...themes[baseTheme] },
    animations: currentSettings.value.animations,
    animationDuration: currentSettings.value.animationDuration,
  };
  themeAnimationKey.value++;
  previewTheme();
}

function clearAllHistory() {
  conversations.value = [];
  currentId.value = "";
  saveState(conversations.value);
  pdfFile.value = null;
  abortCtrl.value?.abort();
}

onMounted(() => {
  userSettings.value = loadUserSettings();
  conversations.value = loadState();
  currentId.value = conversations.value[0]?.id ?? "";
  currentSettings.value = loadSettings();
  previewSettings.value = cloneThemeSettings(currentSettings.value);
  customThemes.value = loadCustomThemes();
  applyTheme(currentSettings.value);
});

const current = computed(
  () => conversations.value.find((c) => c.id === currentId.value) ?? null,
);
const sortedConversations = computed(() =>
  [...conversations.value].sort((a, b) => b.updatedAt - a.updatedAt),
);

const headerTitle = computed(() => current.value?.title ?? "新对话");
const headerSub = computed(() => {
  const m = current.value?.mode ?? "chat";
  if (m === "chat") return "布欣聊天机器人";
  if (m === "service") return "布欣智能客服";
  return "布欣 ChatPDF";
});

function persistState() {
  if (userSettings.value.autoSave) {
    saveState(conversations.value);
  }
}

function getAssistantIntro(mode: Mode): string {
  if (mode === "chat") {
    return "你好！我是布欣聊天机器人，我可以：\n• 回答各种问题\n• 提供信息和知识\n• 帮助解决问题\n• 进行创意对话\n有什么我可以帮你的吗？";
  } else if (mode === "service") {
    return "您好！我是布欣智能客服，我专注于：\n• 解答产品相关问题\n• 提供技术支持\n• 处理服务咨询\n• 解决使用问题\n请问有什么可以帮助您的？";
  } else {
    return "您好！我是布欣ChatPDF，我可以：\n• 分析PDF文档内容\n• 回答文档相关问题\n• 提取关键信息\n• 总结文档要点\n请先上传您的PDF文件，然后开始提问。";
  }
}

function newConversation(mode: Mode = "chat") {
  const c: Conversation = {
    id: newId(),
    title: "新对话",
    mode,
    messages: [{ role: "assistant", content: getAssistantIntro(mode) }],
    updatedAt: Date.now(),
  };
  conversations.value.unshift(c);
  currentId.value = c.id;
  pdfFile.value = null;
  persistState();
  showNewDialog.value = false;
}

function selectConversation(id: string) {
  currentId.value = id;
  pdfFile.value = null;
  error.value = null;
}

function deleteConversation(id: string) {
  if (currentId.value === id) {
    abortCtrl.value?.abort();
  }
  const idx = conversations.value.findIndex((c) => c.id === id);
  if (idx >= 0) {
    conversations.value.splice(idx, 1);
    saveState(conversations.value);
    if (currentId.value === id) {
      currentId.value = conversations.value[0]?.id ?? "";
    }
    pdfFile.value = null;
  }
}

async function send() {
  const p = prompt.value.trim();
  if (!p) return;
  if (!current.value) return;

  const targetConversation = current.value;
  const currentChatId = targetConversation.id;
  const mode = targetConversation.mode;
  const selectedPdfFile = pdfFile.value;
  if (mode === "pdf" && !targetConversation.pdfUploaded && !selectedPdfFile) {
    error.value = "请先上传 PDF 文件";
    return;
  }

  prompt.value = "";
  targetConversation.messages.push({ role: "user", content: p });
  targetConversation.updatedAt = Date.now();
  persistState();

  if (!targetConversation.title || targetConversation.title === "新对话") {
    targetConversation.title = shortTitle(p);
    persistState();
  }

  loading.value = true;
  error.value = null;
  abortCtrl.value = new AbortController();

  try {
    // 1. 如果是 PDF 模式且有文件，先上传
    if (mode === "pdf" && selectedPdfFile) {
      const formData = new FormData();
      formData.append("file", selectedPdfFile);
      const uploadRes = await fetch(api(`/ai/pdf/upload/${currentChatId}`), {
        method: "POST",
        body: formData,
        signal: abortCtrl.value.signal,
      });
      if (!uploadRes.ok) {
        throw new Error(await uploadRes.text());
      }
      if (currentId.value === currentChatId && pdfFile.value === selectedPdfFile) {
        pdfFile.value = null;
      }
      targetConversation.pdfUploaded = true;
      persistState();
    }

    // 2. 准备请求 URL 和参数
    let url = "";
    if (mode === "chat") url = api("/ai/chat");
    else if (mode === "service") url = api("/ai/service");
    else if (mode === "pdf") url = api("/ai/pdf/chat");

    const requestBody = new URLSearchParams();
    requestBody.append("prompt", p);
    requestBody.append("chatId", currentChatId);

    // 3. 发送请求并处理流式返回
    const response = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
      },
      body: requestBody,
      signal: abortCtrl.value.signal,
    });

    if (!response.ok) {
      throw new Error(`请求失败: ${response.status}`);
    }

    const reader = response.body?.getReader();
    if (!reader) throw new Error("无法读取响应流");

    const assistantMsg: Msg = { role: "assistant", content: "" };
    targetConversation.messages.push(assistantMsg);

    const decoder = new TextDecoder();
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      assistantMsg.content += decoder.decode(value, { stream: true });
      // 滚动到底部
      await nextTick(() => {
        if (currentId.value === currentChatId) {
          const chat = document.querySelector(".ds-chat");
          if (chat) chat.scrollTop = chat.scrollHeight;
        }
      });
    }
    assistantMsg.content += decoder.decode();
  } catch (err) {
    if (
      err instanceof Error &&
      err.name !== "AbortError" &&
      currentId.value === currentChatId
    ) {
      error.value = String(err.message || "发送失败");
    }
  } finally {
    loading.value = false;
    abortCtrl.value = null;
    targetConversation.updatedAt = Date.now();
    persistState();
  }
}

function cancel() {
  abortCtrl.value?.abort();
  loading.value = false;
}

function handleFileChange(e: Event) {
  const target = e.target as HTMLInputElement;
  const file = target.files?.[0] ?? null;
  if (file && current.value?.mode === "pdf") {
    pdfFile.value = file;
  }
}

function clearFile() {
  pdfFile.value = null;
}

</script>

<template>
  <div class="ds">
    <div
      v-if="showNewDialog"
      class="ds-modal-overlay"
      @click="showNewDialog = false"
    >
      <div class="ds-modal" @click.stop>
        <h3>选择对话类型</h3>
        <div class="ds-modal-buttons-horizontal">
          <button
            class="ds-modal-btn ds-modal-chat"
            @click="newConversation('chat')"
          >
            <div class="ds-modal-icon"></div>
            <div class="ds-modal-content">
              <span class="modal-title">对话机器人</span>
              <span class="modal-desc">通用AI聊天助手</span>
            </div>
          </button>
          <button
            class="ds-modal-btn ds-modal-service"
            @click="newConversation('service')"
          >
            <div class="ds-modal-icon"></div>
            <div class="ds-modal-content">
              <span class="modal-title">智能客服</span>
              <span class="modal-desc">专业客服支持</span>
            </div>
          </button>
          <button
            class="ds-modal-btn ds-modal-pdf"
            @click="newConversation('pdf')"
          >
            <div class="ds-modal-icon"></div>
            <div class="ds-modal-content">
              <span class="modal-title">ChatPDF</span>
              <span class="modal-desc">文档智能问答</span>
            </div>
          </button>
        </div>
        <button class="ds-btn modal-cancel" @click="showNewDialog = false">
          取消
        </button>
      </div>
    </div>

    <div
      v-if="showSettings"
      class="ds-settings-overlay"
      @click="showSettings = false"
    >
      <div class="ds-settings" @click.stop>
        <div class="settings-header">
          <h3>外观设置</h3>
          <button class="settings-close" @click="showSettings = false">
            ×
          </button>
        </div>

        <div class="settings-content">
          <div class="settings-section">
            <h4>主题</h4>
            <div class="theme-options">
              <div
                class="theme-option"
                :class="{ active: previewSettings.theme === 'spring' }"
                @click="setTheme('spring')"
              >
                <div class="theme-preview spring"></div>
                <span>春日主题</span>
              </div>
              <div
                class="theme-option"
                :class="{ active: previewSettings.theme === 'minimal' }"
                @click="setTheme('minimal')"
              >
                <div class="theme-preview minimal"></div>
                <span>简洁主题</span>
              </div>
              <div
                class="theme-option"
                :class="{ active: previewSettings.theme === 'dark' }"
                @click="setTheme('dark')"
              >
                <div class="theme-preview dark"></div>
                <span>深色主题</span>
              </div>
              <div
                class="theme-option"
                :class="{ active: previewSettings.theme === 'muted' }"
                @click="setTheme('muted')"
              >
                <div class="theme-preview muted"></div>
                <span>莫兰迪主题</span>
              </div>
              <div
                class="theme-option custom-slot"
                :class="{ active: previewSettings.theme === 'custom1' }"
                @click="loadCustomTheme('custom1')"
              >
                <div
                  class="theme-preview"
                  :style="
                    customThemes.custom1
                      ? {
                          background: `linear-gradient(135deg, ${customThemes.custom1.colors.primary}, ${customThemes.custom1.colors.secondary})`,
                        }
                      : { background: '#f0f0f0', border: '1px dashed #ccc' }
                  "
                ></div>
                <span>自定义1</span>
              </div>
              <div
                class="theme-option custom-slot"
                :class="{ active: previewSettings.theme === 'custom2' }"
                @click="loadCustomTheme('custom2')"
              >
                <div
                  class="theme-preview"
                  :style="
                    customThemes.custom2
                      ? {
                          background: `linear-gradient(135deg, ${customThemes.custom2.colors.primary}, ${customThemes.custom2.colors.secondary})`,
                        }
                      : { background: '#f0f0f0', border: '1px dashed #ccc' }
                  "
                ></div>
                <span>自定义2</span>
              </div>
              <div
                class="theme-option custom-slot"
                :class="{ active: previewSettings.theme === 'custom3' }"
                @click="loadCustomTheme('custom3')"
              >
                <div
                  class="theme-preview"
                  :style="
                    customThemes.custom3
                      ? {
                          background: `linear-gradient(135deg, ${customThemes.custom3.colors.primary}, ${customThemes.custom3.colors.secondary})`,
                        }
                      : { background: '#f0f0f0', border: '1px dashed #ccc' }
                  "
                ></div>
                <span>自定义3</span>
              </div>
            </div>
          </div>

          <div class="settings-section">
            <h4>自定义颜色</h4>
            <div class="settings-group">
              <label>主色调</label>
              <input
                type="color"
                v-model="previewSettings.colors.primary"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
            <div class="settings-group">
              <label>辅助色</label>
              <input
                type="color"
                v-model="previewSettings.colors.secondary"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
            <div class="settings-group">
              <label>背景色</label>
              <input
                type="color"
                v-model="previewSettings.colors.background"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
            <div class="settings-group">
              <label>文字颜色</label>
              <input
                type="color"
                v-model="previewSettings.colors.text"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
            <div class="settings-group">
              <label>用户气泡色</label>
              <input
                type="color"
                v-model="previewSettings.colors.userBubble"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
            <div class="settings-group">
              <label>AI气泡色</label>
              <input
                type="color"
                v-model="previewSettings.colors.assistantBubble"
                @change="
                  previewSettings.theme = 'custom';
                  previewTheme();
                "
              />
            </div>
          </div>

          <div class="settings-section">
            <h4>动画效果</h4>
            <div class="settings-group">
              <label>启用动画</label>
              <input
                type="checkbox"
                v-model="previewSettings.animations"
                @change="previewTheme()"
              />
            </div>
            <div class="settings-group">
              <label>动画时长</label>
              <select
                v-model="previewSettings.animationDuration"
                @change="previewTheme()"
              >
                <option value="0.1s">快速</option>
                <option value="0.3s">中等</option>
                <option value="0.5s">慢速</option>
              </select>
            </div>
          </div>
        </div>

        <div class="settings-footer">
          <button class="ds-btn danger" @click="resetSettings">
            重置为默认
          </button>
          <button
            v-if="isPreviewing"
            class="ds-btn warning"
            @click="
              applyTheme(currentSettings);
              isPreviewing = false;
            "
          >
            取消预览
          </button>
          <button class="ds-btn primary" @click="saveSettings(previewSettings)">
            {{ isPreviewing ? "应用并保存" : "保存" }}
          </button>
        </div>
        <div class="custom-save-section">
          <h4>保存到自定义挡位</h4>
          <div class="custom-save-buttons">
            <button
              class="ds-btn custom-save-btn"
              @click="
                saveToCustomSlot('custom1');
                saveSettings(previewSettings);
              "
            >
              保存到自定义1
            </button>
            <button
              class="ds-btn custom-save-btn"
              @click="
                saveToCustomSlot('custom2');
                saveSettings(previewSettings);
              "
            >
              保存到自定义2
            </button>
            <button
              class="ds-btn custom-save-btn"
              @click="
                saveToCustomSlot('custom3');
                saveSettings(previewSettings);
              "
            >
              保存到自定义3
            </button>
          </div>
        </div>
      </div>
    </div>

    <div
      v-if="showUserSettings"
      class="ds-settings-overlay"
      @click="showUserSettings = false"
    >
      <div class="ds-settings" @click.stop>
        <div class="settings-header">
          <h3>账号设置</h3>
          <button class="settings-close" @click="showUserSettings = false">
            ×
          </button>
        </div>

        <div class="settings-content">
          <div class="settings-section">
            <h4>个人信息</h4>
            <div class="settings-group">
              <label>用户名</label>
              <input
                type="text"
                v-model="userSettings.username"
                placeholder="请输入用户名"
              />
            </div>
            <div class="settings-group">
              <label>邮箱</label>
              <input
                type="email"
                v-model="userSettings.email"
                placeholder="请输入邮箱"
              />
            </div>
          </div>

          <div class="settings-section">
            <h4>数据设置</h4>
            <div class="settings-group">
              <label>自动保存对话</label>
              <input type="checkbox" v-model="userSettings.autoSave" />
            </div>
          </div>

          <div class="settings-section">
            <h4>危险操作</h4>
            <button class="ds-btn danger full-width" @click="clearAllHistory">
              清空本机对话记录
            </button>
          </div>
        </div>

        <div class="settings-footer">
          <button
            class="ds-btn primary"
            @click="
              saveUserSettings(userSettings);
              showUserSettings = false;
            "
          >
            保存设置
          </button>
        </div>
      </div>
    </div>

    <aside class="ds-sidebar">
      <div class="ds-brand">
        <div class="ds-brand-title">布欣</div>
      </div>
      <div class="ds-nav">
        <button
          class="ds-navbtn"
          :class="{ on: showNewDialog }"
          @click="showNewDialog = !showNewDialog"
        >
          <div class="nav-icon"></div>
          <span>新建对话</span>
        </button>
        <button
          class="ds-navbtn"
          :class="{ on: showUserSettings }"
          @click="showUserSettings = !showUserSettings"
        >
          <div class="nav-icon"></div>
          <span>账号设置</span>
        </button>
        <button
          class="ds-navbtn"
          :class="{ on: showSettings }"
          @click="showSettings = !showSettings"
        >
          <div class="nav-icon"></div>
          <span>外观设置</span>
        </button>
      </div>
      <div class="ds-list">
        <div class="ds-list-title">对话列表</div>
        <div
          v-for="c in sortedConversations"
          :key="c.id"
          class="ds-item"
          :class="{ on: c.id === currentId }"
          @click="selectConversation(c.id)"
        >
          <div class="ds-item-main">
            <div class="ds-item-title">{{ c.title }}</div>
            <div class="ds-item-sub">
              {{
                c.mode === "chat"
                  ? "聊天机器人"
                  : c.mode === "service"
                    ? "智能客服"
                    : "ChatPDF"
              }}
            </div>
          </div>
          <button class="ds-item-del" @click.stop="deleteConversation(c.id)">
            <span class="del-icon"></span>
          </button>
        </div>
        <div v-if="sortedConversations.length === 0" class="ds-empty">
          暂无对话<br />
          点击"新建对话"开始
        </div>
      </div>
    </aside>

    <main class="ds-main">
      <header class="ds-header">
        <div class="ds-header-left">
          <div class="ds-title">{{ headerTitle }}</div>
          <div class="ds-sub">{{ headerSub }}</div>
        </div>
        <div class="ds-header-right">
          <button
            v-if="current?.mode === 'pdf'"
            class="ds-upload"
            @click="($refs.fileInput as HTMLInputElement)?.click()"
          >
            {{ pdfFile ? pdfFile.name : "上传PDF" }}
          </button>
          <input
            ref="fileInput"
            type="file"
            accept="application/pdf"
            class="ds-file-input"
            @change="handleFileChange"
          />
          <button v-if="pdfFile" class="ds-btn" @click="clearFile">
            清除文件
          </button>
        </div>
      </header>

      <div class="ds-chat" v-if="current">
        <div
          v-for="(msg, i) in current.messages"
          :key="i"
          class="ds-bubble"
          :class="msg.role === 'user' ? 'user-bubble' : 'assistant-bubble'"
        >
          <pre class="ds-bubble-content">{{ msg.content }}</pre>
        </div>
        <div v-if="loading" class="ds-loading">
          <div class="loading-dot"></div>
          <div class="loading-dot"></div>
          <div class="loading-dot"></div>
        </div>
        <div v-if="error" class="ds-error">{{ error }}</div>
      </div>

      <div v-else class="ds-empty-state">
        <div class="welcome-text" :key="themeAnimationKey">
          <div class="welcome-line">
            <span class="char-item" :style="{ animationDelay: '0.1s' }"
              >您</span
            >
            <span class="char-item" :style="{ animationDelay: '0.2s' }"
              >好</span
            >
            <span class="char-item" :style="{ animationDelay: '0.25s' }"
              >，</span
            >
            <span class="char-item" :style="{ animationDelay: '0.35s' }"
              >我</span
            >
            <span class="char-item" :style="{ animationDelay: '0.45s' }"
              >是</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '0.55s' }"
              >布</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '0.6s' }"
              >欣</span
            >
            <span class="char-item" :style="{ animationDelay: '0.85s' }"
              >，</span
            >
          </div>
          <div class="welcome-line highlight-large">
            <span class="char-item" :style="{ animationDelay: '1s' }">您</span>
            <span class="char-item" :style="{ animationDelay: '1.1s' }"
              >的</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.2s' }"
              >日</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.25s' }"
              >常</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.3s' }"
              >生</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.35s' }"
              >活</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.4s' }"
              >小</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.45s' }"
              >助</span
            >
            <span
              class="char-item highlight-text"
              :style="{ animationDelay: '1.5s' }"
              >手</span
            >
            <span class="char-item" :style="{ animationDelay: '1.6s' }"
              >。</span
            >
          </div>
        </div>
      </div>

      <footer v-if="current" class="ds-input">
        <textarea
          v-model="prompt"
          class="ds-textarea"
          :placeholder="
            current.mode === 'pdf' && !current.pdfUploaded && !pdfFile
              ? '请先上传PDF文件'
              : '输入消息...'
          "
          rows="1"
          @keydown.enter.meta="send"
          @keydown.enter.ctrl="send"
          :disabled="
            loading ||
            (current.mode === 'pdf' && !current.pdfUploaded && !pdfFile)
          "
        ></textarea>
        <div class="ds-actions">
          <button v-if="loading" class="ds-btn" @click="cancel">取消</button>
          <button
            class="ds-send"
            :disabled="
              !prompt.trim() ||
              loading ||
              (current.mode === 'pdf' && !current.pdfUploaded && !pdfFile)
            "
            @click="send"
          >
            <span class="send-icon"></span>
            <span>发送</span>
          </button>
        </div>
        <div class="ds-footnote">
          <span class="footnote-icon"></span>
          <span>按 Ctrl/Cmd + Enter 发送</span>
        </div>
      </footer>
    </main>
  </div>
</template>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html,
body,
#app {
  height: 100%;
}

.ds {
  display: flex;
  height: 100%;
  font-family:
    -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue",
    Arial, sans-serif;
}

.ds-sidebar {
  width: 280px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ds-brand {
  padding: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ds-brand-title {
  font-size: 20px;
}

.ds-nav {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  border-top: 1px solid rgba(0, 0, 0, 0.05);
}

.ds-navbtn {
  padding: 12px 16px;
  border-radius: 10px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}

.nav-icon {
  width: 20px;
  height: 20px;
  border-radius: 6px;
}

.ds-list {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
  border-top: 1px solid rgba(0, 0, 0, 0.05);
}

.ds-list-title {
  font-size: 12px;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  margin-bottom: 12px;
  padding-left: 8px;
}

.ds-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  margin-bottom: 4px;
}

.ds-item-main {
  flex: 1;
  min-width: 0;
}

.ds-item-title {
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ds-item-sub {
  font-size: 12px;
  margin-top: 2px;
}

.ds-item-del {
  background: none;
  border: none;
  padding: 6px;
  border-radius: 6px;
  cursor: pointer;
  opacity: 0.6;
}

.ds-item:hover .ds-item-del {
  opacity: 1;
}

.del-icon {
  width: 16px;
  height: 16px;
  display: block;
  background: var(--muted-icon);
  mask: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%23000' stroke-width='2'%3E%3Cline x1='18' y1='6' x2='6' y2='18'/%3E%3Cline x1='6' y1='6' x2='18' y2='18'/%3E%3C/svg%3E")
    center/cover;
}

.ds-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ds-header {
  padding: 16px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.ds-header-left {
  display: flex;
  flex-direction: column;
}

.ds-title {
  font-size: 16px;
  font-weight: 600;
}

.ds-sub {
  font-size: 12px;
  margin-top: 2px;
}

.ds-header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.ds-upload {
  padding: 8px 16px;
  border: 1px dashed var(--muted-icon);
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
}

.ds-upload:hover {
  border-color: var(--primary-color);
  color: var(--primary-color);
}

.ds-file-input {
  display: none;
}

.ds-chat {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
  display: flex;
  flex-direction: column;
}

.ds-bubble-content {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.6;
}

.ds-loading {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
}

.loading-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--primary-color);
  animation: loading 1.4s ease-in-out infinite;
}

.loading-dot:nth-child(2) {
  animation-delay: 0.2s;
}

.loading-dot:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes loading {
  0%,
  80%,
  100% {
    transform: scale(0);
  }
  40% {
    transform: scale(1);
  }
}

.ds-error {
  color: #e74c3c;
  padding: 12px;
  background: rgba(231, 76, 60, 0.1);
  border-radius: 8px;
  margin-top: 12px;
}

.ds-empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.welcome-text {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

.welcome-line {
  font-size: 20px;
  font-weight: 500;
  display: flex;
  align-items: flex-end;
}

.welcome-line.highlight-large {
  font-size: 24px;
}

.char-item {
  opacity: 0;
  animation: charFadeIn 0.4s ease forwards;
}

.char-item.highlight-text {
  font-size: 1.3em;
  font-weight: 700;
}

@keyframes charFadeIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.ds-input {
  padding: 16px 24px;
  display: flex;
  flex-direction: column;
}

.ds-textarea {
  padding: 12px 16px;
  border-radius: 12px;
  font-size: 14px;
  resize: none;
  outline: none;
}

.ds-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 12px;
}

.ds-btn {
  padding: 10px 20px;
  border-radius: 10px;
  border: none;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
}

.ds-btn.danger {
  background: rgba(231, 76, 60, 0.1);
  color: #e74c3c;
}

.ds-btn.warning {
  background: rgba(243, 156, 18, 0.1);
  color: #f39c12;
}

.ds-btn.primary {
  background: var(--gradient);
  color: white;
}

.ds-btn.full-width {
  width: 100%;
}

.ds-send {
  padding: 14px 24px;
  border-radius: 18px;
  font-size: 14px;
  font-weight: 500;
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.send-icon {
  width: 18px;
  height: 18px;
  background: white;
  mask: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%23000' stroke-width='2'%3E%3Cpath d='M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z'/%3E%3C/svg%3E")
    center/cover;
}

.ds-footnote {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 12px;
  font-size: 12px;
}

.footnote-icon {
  width: 12px;
  height: 12px;
  mask: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='%23fff' stroke-width='2'%3E%3Ccircle cx='12' cy='12' r='10'/%3E%3Cline x1='12' y1='16' x2='12' y2='12'/%3E%3Cline x1='12' y1='8' x2='12' y2='8'/%3E%3C/svg%3E")
    center/cover;
}

.ds-modal-overlay,
.ds-settings-overlay {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
}

.ds-modal,
.ds-settings {
  padding: 24px;
  border-radius: 20px;
  width: 90%;
  max-width: 600px;
  max-height: 80vh;
  overflow-y: auto;
}

.settings-header,
.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.settings-close,
.modal-close {
  background: none;
  border: none;
  font-size: 24px;
  cursor: pointer;
  color: var(--muted-text);
  padding: 4px;
}

.ds-modal h3 {
  margin-bottom: 20px;
  font-size: 18px;
}

.ds-modal-buttons-horizontal {
  display: flex;
  gap: 12px;
  justify-content: center;
}

.ds-modal-btn {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px 16px;
  border: 2px solid var(--border-color);
  border-radius: 14px;
  cursor: pointer;
  background: var(--input-area-color);
  transition: all 0.2s ease;
}

.ds-modal-btn:hover {
  border-color: var(--primary-color);
  background: rgba(168, 162, 196, 0.1);
}

.ds-modal-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
}

.ds-modal-chat .ds-modal-icon {
  background: linear-gradient(135deg, #a8a2c6, #e8c4c4);
}

.ds-modal-service .ds-modal-icon {
  background: linear-gradient(135deg, #b8d8be, #a8c6d8);
}

.ds-modal-pdf .ds-modal-icon {
  background: linear-gradient(135deg, #a8c6d8, #e8d8a8);
}

.modal-title {
  font-size: 14px;
  font-weight: 600;
  display: block;
}

.modal-desc {
  font-size: 12px;
}

.modal-cancel {
  margin-top: 20px;
  width: 100%;
  background: rgba(0, 0, 0, 0.05);
}

.settings-content {
  max-height: 400px;
  overflow-y: auto;
}

.settings-section {
  margin-bottom: 24px;
}

.settings-section h4 {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 16px;
  color: rgba(0, 0, 0, 0.7);
}

.theme-options {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}

.theme-option {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 16px;
  border: 2px solid rgba(0, 0, 0, 0.08);
  border-radius: 12px;
  cursor: pointer;
}

.theme-option:hover {
  border-color: var(--primary-color);
}

.theme-option.active {
  border-color: var(--primary-color);
  box-shadow: 0 0 0 2px rgba(255, 182, 193, 0.3);
  background: rgba(255, 182, 193, 0.05);
}

.theme-preview {
  width: 60px;
  height: 40px;
  border-radius: 8px;
  margin-bottom: 8px;
}

.theme-preview.spring {
  background: linear-gradient(135deg, #ffb6c1, #98fb98);
}

.theme-preview.minimal {
  background: linear-gradient(135deg, #ffffff, #f8f9fa);
  border: 1px solid #e2e8f0;
}

.theme-preview.dark {
  background: linear-gradient(135deg, #1a1a1a, #2d3748);
}

.theme-preview.muted {
  background: linear-gradient(135deg, #a8a2c6, #b8d8be);
}

.settings-group {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.settings-group label {
  font-size: 13px;
  color: rgba(0, 0, 0, 0.6);
}

.settings-group input[type="color"] {
  width: 40px;
  height: 32px;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.settings-group input[type="text"],
.settings-group input[type="email"] {
  padding: 8px 12px;
  border: 1px solid rgba(0, 0, 0, 0.1);
  border-radius: 8px;
  font-size: 13px;
  width: 150px;
}

.settings-group input[type="checkbox"] {
  width: 18px;
  height: 18px;
  cursor: pointer;
}

.settings-group select {
  padding: 8px 12px;
  border: 1px solid rgba(0, 0, 0, 0.1);
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
}

.settings-footer {
  display: flex;
  gap: 12px;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px solid rgba(0, 0, 0, 0.05);
}

.settings-footer .ds-btn {
  flex: 1;
  justify-content: center;
}

.custom-save-section {
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid rgba(0, 0, 0, 0.05);
}

.custom-save-section h4 {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 12px;
  color: rgba(0, 0, 0, 0.7);
}

.custom-save-buttons {
  display: flex;
  gap: 8px;
}

.custom-save-btn {
  flex: 1;
  background: rgba(0, 0, 0, 0.03);
  border: 1px solid rgba(0, 0, 0, 0.08);
  color: rgba(0, 0, 0, 0.7);
  font-size: 12px;
  padding: 10px 12px;
}

.custom-save-btn:hover {
  background: rgba(255, 182, 193, 0.1);
  border-color: var(--primary-color);
}

@media (max-width: 768px) {
  .ds-sidebar {
    width: 100%;
    position: fixed;
    left: -100%;
    z-index: 900;
    height: 100vh;
    background: white;
    transition: left 0.3s ease;
  }

  .ds-sidebar.open {
    left: 0;
  }

  .ds-main {
    width: 100%;
  }

  .ds-bubble {
    max-width: 85%;
  }

  .ds-header-right {
    flex-wrap: wrap;
  }

  .theme-options {
    grid-template-columns: repeat(2, 1fr);
  }

  .ds-modal-buttons-horizontal {
    flex-direction: column;
  }
}
</style>
