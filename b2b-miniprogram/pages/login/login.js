const { request } = require('../../utils/request');
const { saveAuth } = require('../../utils/auth');

Page({
  data: {
    phone: '13800000001',
    password: '123456',
    loading: false,
    error: '',
  },

  onShow() {
    if (wx.getStorageSync('token')) {
      wx.reLaunch({ url: '/pages/products/products' });
    }
  },

  onPhoneInput(e) {
    this.setData({ phone: e.detail.value, error: '' });
  },

  onPasswordInput(e) {
    this.setData({ password: e.detail.value, error: '' });
  },

  fillDemo() {
    this.setData({ phone: '13800000001', password: '123456', error: '' });
  },

  async login() {
    const phone = (this.data.phone || '').trim();
    const password = this.data.password || '';
    if (!phone || !password) {
      this.setData({ error: '请输入手机号和密码' });
      return;
    }
    this.setData({ loading: true, error: '' });
    try {
      const data = await request({
        url: '/api/auth/login',
        method: 'POST',
        data: { username: phone, password, type: 'CUSTOMER' },
      });
      saveAuth(data);
      wx.reLaunch({ url: '/pages/products/products' });
    } catch (e) {
      this.setData({ error: e.message });
    } finally {
      this.setData({ loading: false });
    }
  },
});
