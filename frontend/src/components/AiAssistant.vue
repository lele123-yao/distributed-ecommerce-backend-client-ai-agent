<template>
  <div class="ai-assistant">
    <!-- 悬浮入口按钮 -->
    <div v-if="!open" class="ai-fab" @click="toggleOpen">
      <el-icon :size="22"><ChatDotRound /></el-icon>
      <span class="ai-fab-text">AI 导购</span>
    </div>

    <!-- 对话面板 -->
    <transition name="slide-up">
      <div v-show="open" class="ai-panel">
        <div class="ai-panel-header">
          <div class="ai-title">
            <el-icon><ChatDotRound /></el-icon>
            <span>智能导购助手</span>
          </div>
          <div class="ai-actions">
            <el-button text size="small" @click="openKeyDialog" title="配置我自己的 API Key">
              <el-icon><Key /></el-icon>
            </el-button>
            <el-button text size="small" @click="clearSession" title="清空对话">
              <el-icon><Delete /></el-icon>
            </el-button>
            <el-icon class="ai-close" @click="toggleOpen"><Close /></el-icon>
          </div>
        </div>

        <div ref="msgBoxRef" class="ai-messages">
          <div v-if="messages.length === 0" class="ai-empty">
            <p>👋 你好，我是商城智能导购</p>
            <p class="ai-tip">可以问我：推荐手机 / 查订单 / 比价 / 退换货规则</p>
            <div class="ai-quick">
              <span @click="quickAsk('推荐一款3000元以内的手机')">推荐手机</span>
              <span @click="quickAsk('我的订单发货了吗')">查订单</span>
              <span @click="quickAsk('无线耳机哪款性价比高')">比价耳机</span>
              <span @click="quickAsk('退换货规则是什么')">售后规则</span>
            </div>
          </div>

          <div
            v-for="(msg, idx) in messages"
            :key="idx"
            class="ai-msg"
            :class="msg.role"
          >
            <div class="bubble">
              <span v-html="formatContent(msg.content)"></span>
              <div v-if="msg.sources && msg.sources.length" class="ai-sources">
                <span class="src-label">参考来源：</span>
                <span v-for="(s, i) in msg.sources" :key="i" class="src-tag">
                  {{ s.docCode }}
                </span>
              </div>
            </div>
          </div>
          <div v-if="streaming" class="ai-msg assistant">
            <div class="bubble typing"><span></span><span></span><span></span></div>
          </div>
        </div>

        <div class="ai-input">
          <el-input
            v-model="input"
            placeholder="输入您的问题，Enter 发送"
            :disabled="streaming"
            @keyup.enter="send"
          />
          <el-button type="primary" :loading="streaming" @click="send">发送</el-button>
        </div>
      </div>
    </transition>

    <!-- API Key 设置：用户自带 Key（BYOK），只保存不混淆平台额度 -->
    <el-dialog v-model="keyDialog" title="配置我的 API Key" width="360px" append-to-body>
      <div class="ai-key-box">
        <p class="ai-key-tip">
          AI 导购使用<strong>你自己的通义千问 Key</strong>，费用由你的账户承担。
          Key <strong>只保存在本机浏览器</strong>，每次请求临时传给服务端使用，服务端不存库、不记日志。
          建议在阿里云控制台创建一个<strong>有额度限制的子账号 Key</strong>，随时可撤销。
        </p>
        <div v-if="keyState.configured" class="ai-key-current">
          当前已配置：<span>{{ keyState.masked }}</span>
        </div>
        <el-input
          v-model="keyInput"
          type="password"
          show-password
          placeholder="粘贴你的 sk-xxxxxxxx API Key"
          clearable
        />
      </div>
      <template #footer>
        <el-button @click="keyDialog = false">取消</el-button>
        <el-button v-if="keyState.configured" type="danger" plain @click="clearKey">清除</el-button>
        <el-button type="primary" :loading="keySaving" @click="saveKey">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Close, Delete, Key } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const userStore = useUserStore()
const open = ref(false)
const input = ref('')
const streaming = ref(false)
const messages = ref([])
const msgBoxRef = ref(null)
const sessionId = ref(localStorage.getItem('mall_ai_session') || '')

// ==================== 我的 API Key（BYOK，仅本地保存，服务端不存） ====================
const KEY_STORAGE = 'mall_ai_apikey'
const keyDialog = ref(false)
const keyState = ref({ configured: false, masked: '' })
const keyInput = ref('')
const keySaving = ref(false)

const authHeaders = () => ({ Authorization: `Bearer ${localStorage.getItem('mall_token')}` })

const getApiKey = () => localStorage.getItem(KEY_STORAGE) || ''

const maskKey = (k) => (k && k.length > 8 ? k.slice(0, 3) + '****' + k.slice(-4) : '')

const loadKeyState = () => {
  const k = getApiKey()
  keyState.value = { configured: !!k, masked: maskKey(k) }
}

const openKeyDialog = () => {
  if (!ensureLogin()) return
  open.value = false
  keyInput.value = ''
  keyDialog.value = true
  loadKeyState()
}

const saveKey = async () => {
  const k = keyInput.value.trim()
  if (!k) {
    ElMessage.warning('请输入 API Key')
    return
  }
  keySaving.value = true
  try {
    // 只做一次可用性校验，服务端不保存
    const resp = await fetch('/api/ai/apikey/verify', {
      method: 'POST',
      headers: { ...authHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify({ apiKey: k })
    })
    const data = await resp.json()
    if (data.code === 200) {
      localStorage.setItem(KEY_STORAGE, k)
      keyInput.value = ''
      loadKeyState()
      ElMessage.success('API Key 已保存在本机，服务端不会存储')
    } else {
      ElMessage.error(data.msg || '校验失败')
    }
  } catch (e) {
    ElMessage.error('校验失败，请稍后重试')
  } finally {
    keySaving.value = false
  }
}

const clearKey = () => {
  localStorage.removeItem(KEY_STORAGE)
  keyInput.value = ''
  loadKeyState()
  ElMessage.success('已从本机清除 API Key')
}

const SESSION_KEY = 'mall_ai_session'

const toggleOpen = () => {
  open.value = !open.value
}

const quickAsk = (q) => {
  input.value = q
  send()
}

const formatContent = (text) => {
  // 简单换行渲染，来源编号高亮
  if (!text) return ''
  return text
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/\[来源:([^\]]+)\]/g, '<span class="src-ref">[来源:$1]</span>')
    .replace(/\n/g, '<br>')
}

const scrollBottom = () => {
  nextTick(() => {
    if (msgBoxRef.value) {
      msgBoxRef.value.scrollTop = msgBoxRef.value.scrollHeight
    }
  })
}

const ensureLogin = () => {
  if (!userStore.isMember) {
    ElMessage.warning('请先登录会员账号再使用智能导购')
    return false
  }
  return true
}

const send = async () => {
  const query = input.value.trim()
  if (!query) return
  if (!ensureLogin()) return
  if (streaming.value) return

  messages.value.push({ role: 'user', content: query })
  input.value = ''
  streaming.value = true
  scrollBottom()

  // 助手消息占位，流式追加
  const assistantMsg = { role: 'assistant', content: '', sources: [] }
  messages.value.push(assistantMsg)

  try {
    await streamChat(query, assistantMsg)
  } catch (e) {
    assistantMsg.content += '\n\n（请求失败，请稍后重试）'
  } finally {
    streaming.value = false
    scrollBottom()
  }
}

/**
 * SSE 流式对话：fetch + ReadableStream 解析，携带 Authorization 头
 * （原生 EventSource 不支持自定义头，无法带 JWT，故用 fetch）
 */
const streamChat = async (query, assistantMsg) => {
  const token = localStorage.getItem('mall_token')
  const headers = { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }
  const apiKey = getApiKey()
  if (apiKey) headers['X-Api-Key'] = apiKey // 仅随本次请求携带，服务端不落库
  const resp = await fetch('/api/ai/chat/stream', {
    method: 'POST',
    headers,
    body: JSON.stringify({ sessionId: sessionId.value || undefined, query })
  })

  if (resp.status === 401) {
    assistantMsg.content = '登录状态已失效，请重新登录后再试'
    return
  }
  if (!resp.ok || !resp.body) {
    throw new Error('HTTP ' + resp.status)
  }

  const reader = resp.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })

    // SSE 事件以 \n\n 分隔
    let sepIdx
    while ((sepIdx = buffer.indexOf('\n\n')) !== -1) {
      const rawEvent = buffer.slice(0, sepIdx)
      buffer = buffer.slice(sepIdx + 2)
      handleSseEvent(rawEvent, assistantMsg)
      scrollBottom()
    }
  }
  // 会话 ID 由后端首次返回时写入（这里简化：前端固定一个会话）
  if (!sessionId.value) {
    sessionId.value = 's' + Date.now()
    localStorage.setItem(SESSION_KEY, sessionId.value)
  }
}

/** 解析单个 SSE 事件块 */
const handleSseEvent = (rawEvent, assistantMsg) => {
  let eventName = 'message'
  let data = ''
  rawEvent.split('\n').forEach((line) => {
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      data += line.slice(5).trim()
    }
  })
  if (!data) return
  if (eventName === 'sources') {
    try {
      assistantMsg.sources = JSON.parse(data)
    } catch (e) {
      /* ignore */
    }
  } else {
    // 默认事件：增量文本，打字机追加
    assistantMsg.content += data
    if (data.includes('请先配置') && data.includes('API Key')) {
      openKeyDialog()
    }
  }
}

const clearSession = async () => {
  if (!sessionId.value) {
    messages.value = []
    return
  }
  const token = localStorage.getItem('mall_token')
  try {
    await fetch(`/api/ai/session/${sessionId.value}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token}` }
    })
  } catch (e) {
    /* ignore */
  }
  messages.value = []
  sessionId.value = ''
  localStorage.removeItem(SESSION_KEY)
  ElMessage.success('已清空对话')
}
</script>

<style scoped>
.ai-assistant {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 1999;
}

.ai-fab {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ff7a45, #ff4d4f);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 6px 20px rgba(255, 77, 79, 0.4);
  transition: transform 0.2s;
}
.ai-fab:hover {
  transform: scale(1.08);
}
.ai-fab-text {
  font-size: 10px;
  margin-top: 2px;
}

.ai-panel {
  width: 380px;
  height: 560px;
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 12px 40px rgba(31, 45, 61, 0.2);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ai-panel-header {
  height: 50px;
  padding: 0 14px;
  background: linear-gradient(135deg, #ff7a45, #ff4d4f);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.ai-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
}
.ai-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}
.ai-actions .el-button {
  color: #fff;
}
.ai-close {
  cursor: pointer;
  font-size: 18px;
}

.ai-messages {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
  background: #f6f7fb;
}
.ai-empty {
  text-align: center;
  color: #6b7280;
  padding-top: 30px;
}
.ai-empty p {
  margin: 6px 0;
  font-size: 14px;
}
.ai-tip {
  font-size: 12px !important;
  color: #9aa5b4 !important;
}
.ai-quick {
  margin-top: 18px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}
.ai-quick span {
  padding: 6px 12px;
  background: #fff;
  border: 1px solid #ffd6d6;
  border-radius: 16px;
  font-size: 12px;
  color: #ff4d4f;
  cursor: pointer;
  transition: all 0.2s;
}
.ai-quick span:hover {
  background: #fff1f0;
}

.ai-msg {
  display: flex;
  margin-bottom: 12px;
}
.ai-msg.user {
  justify-content: flex-end;
}
.ai-msg .bubble {
  max-width: 78%;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
}
.ai-msg.user .bubble {
  background: #ff4d4f;
  color: #fff;
  border-bottom-right-radius: 2px;
}
.ai-msg.assistant .bubble {
  background: #fff;
  color: #1f2d3d;
  border-bottom-left-radius: 2px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.src-ref {
  color: #ff7a45;
  font-size: 11px;
}
.ai-sources {
  margin-top: 8px;
  padding-top: 6px;
  border-top: 1px dashed #eee;
  font-size: 11px;
}
.src-label {
  color: #9aa5b4;
}
.src-tag {
  display: inline-block;
  margin: 2px 4px 0 0;
  padding: 1px 6px;
  background: #fff7f6;
  color: #ff7a45;
  border-radius: 4px;
}

/* 打字机等待动画 */
.typing {
  display: inline-flex;
  gap: 4px;
  padding: 12px;
}
.typing span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ff7a45;
  animation: blink 1.4s infinite both;
}
.typing span:nth-child(2) {
  animation-delay: 0.2s;
}
.typing span:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes blink {
  0%, 80%, 100% { opacity: 0.3; }
  40% { opacity: 1; }
}

.ai-input {
  display: flex;
  gap: 8px;
  padding: 10px;
  border-top: 1px solid #f0f0f0;
  background: #fff;
}

.ai-key-box {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.ai-key-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.7;
  color: #6b7280;
}
.ai-key-tip strong {
  color: #ff4d4f;
}
.ai-key-current {
  font-size: 12px;
  color: #1f2d3d;
}
.ai-key-current span {
  color: #ff7a45;
}

.slide-up-enter-active,
.slide-up-leave-active {
  transition: all 0.25s ease;
}
.slide-up-enter-from,
.slide-up-leave-to {
  opacity: 0;
  transform: translateY(20px);
}
</style>
