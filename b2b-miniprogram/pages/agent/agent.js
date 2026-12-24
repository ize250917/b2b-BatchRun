const { request } = require('../../utils/request');
const { ensureLogin, getUser } = require('../../utils/auth');

//定义两个读写函数
//加载会话
function loadSession() {
  const user = getUser() || {};
  const key = 'agent_session_' + (user.userId || 'anon');
  return wx.getStorageSync(key) || null;
}
//保存会话
function saveSession(data) {
  const user = getUser() || {};
  const key = 'agent_session_' + (user.userId || 'anon');
  wx.setStorageSync(key, data);
}


Page({
  data: {
    sessionId: '',
    messages: [],
    input: '',
    sending: false,
    scrollIntoView: '',
  },

  //页面生命周期钩子，页面首次被创建时自动执行一次
  onLoad() {
    if (!ensureLogin()) return;
    const saved = loadSession();
    const sessionId = saved?.sessionId || `s-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    this.setData({
      sessionId,
      messages: saved?.messages || [],
    });
    if (!saved?.sessionId) {
      saveSession({ sessionId, messages: [] });
    }
  },

  onInput(e) {
    this.setData({ input: e.detail.value });
  },

  async send() {
    const text = (this.data.input || '').trim();
    if (!text || this.data.sending) return;

    const messages = this.data.messages.concat({ role: 'user', text });
    this.setData({
      messages,
      input: '',
      sending: true,
      scrollIntoView: 'msg-' + (messages.length - 1),
    });
    saveSession({ sessionId: this.data.sessionId, messages });

    try {
      const data = await request({
        url: '/api/agent/chat',
        method: 'POST',
        data: {
          sessionId: this.data.sessionId,
          message: text,
        },
      });

      const next = messages.concat({
        role: 'agent',
        text: data.reply || '（客服没有返回内容）',
        handoff: !!data.handoff,
      });
      this.setData({
        messages: next,
        sending: false,
        scrollIntoView: 'msg-' + (next.length - 1),
      });
      saveSession({ sessionId: this.data.sessionId, messages: next });
    } catch (e) {
      this.setData({ sending: false });
      wx.showToast({ title: e.message, icon: 'none' });
    }
  },

  // 清空会话：换一个新 sessionId 并清掉本地消息，模型上下文从头开始
  clearChat() {
    if (this.data.sending) return;
    wx.showModal({
      title: '清空会话',
      content: '清空后当前对话上下文将丢失，确定开始新会话吗？',
      success: (res) => {
        if (!res.confirm) return;
        const sessionId = `s-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
        this.setData({
          sessionId,
          messages: [],
          input: '',
          scrollIntoView: '',
        });
        saveSession({ sessionId, messages: [] });
      },
    });
  },

  back() {
    wx.navigateBack();
  },
});
