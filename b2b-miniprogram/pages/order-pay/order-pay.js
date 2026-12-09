const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

Page({
  data: {
    orderId: 0,
    order: null,
    orderNoText: '',
    orderTotal: '—',
    paying: false,
    paid: false,
    result: null,
  },

  onLoad(options) {
    if (!ensureLogin()) return;
    const orderId = Number(options.id || 0);
    const stored = wx.getStorageSync('lastOrder');
    const order = stored && Number(stored.id) === orderId ? stored : null;
    this.setData({
      orderId,
      order,
      orderNoText: order ? order.orderNo : '#' + orderId,
      orderTotal: order ? Number(order.totalAmount || 0).toFixed(2) : '—',
    });
    if (!order && orderId) {
      this.loadOrder();
    }
  },

  async loadOrder() {
    try {
      const data = await request({ url: '/api/mobile/orders/' + this.data.orderId });
      const task = data.task || {};
      this.setData({
        order: task,
        orderNoText: task.orderNo || '#' + this.data.orderId,
        orderTotal: Number(task.totalAmount || 0).toFixed(2),
      });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    }
  },

  async pay() {
    if (this.data.paying) return;
    this.setData({ paying: true });
    try {
      const result = await request({
        url: '/api/mobile/orders/' + this.data.orderId + '/pay',
        method: 'POST',
      });
      this.setData({
        paid: true,
        result,
        orderNoText: this.data.order ? this.data.order.orderNo : (result.orderNo || '#' + this.data.orderId),
      });
      wx.showToast({ title: '支付成功', icon: 'success' });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ paying: false });
    }
  },

  backToOrder() {
    const pages = getCurrentPages();
    if (pages.length > 1) {
      wx.navigateBack();
    } else {
      wx.reLaunch({ url: '/pages/orders/orders' });
    }
  },

  backToProducts() {
    wx.reLaunch({ url: '/pages/products/products' });
  },
});
