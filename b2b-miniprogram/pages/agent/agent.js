const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

Page({
  data: {
    sessionId: '',
    messages: [],
    input: '',
    sending: false,
    scrollIntoView: '',
  },

  onLoad() {
    if (!ensureLogin()) return;
    // 每次进入客服页生成一个会话 ID；后面做多轮历史时可以用它。
    this.setData({ sessionId: 's-' + Date.now() });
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
    } catch (e) {
      this.setData({ sending: false });
      wx.showToast({ title: e.message, icon: 'none' });
    }
  },

  back() {
    wx.navigateBack();
  },
});
