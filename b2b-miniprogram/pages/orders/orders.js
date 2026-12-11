const { request } = require('../../utils/request');
const { getUser, logout, ensureLogin } = require('../../utils/auth');

const STATUS_LABELS = {
  PENDING_PAYMENT: '待付款',
  PENDING_ASSIGN: '待分配',
  ASSIGNED: '已分车',
  PENDING_DELIVERY: '待配送',
  DELIVERING: '配送中',
  COMPLETED: '已完成',
  ABNORMAL: '异常',
  CANCELED: '已取消',
};

const PAY_LABELS = {
  UNPAID: '未支付',
  PAID: '已支付',
  REFUNDED: '已退款',
};

Page({
  data: {
    user: null,
    tabs: [
      { label: '全部', status: '' },
      { label: '待付款', status: 'PENDING_PAYMENT' },
      { label: '待分配', status: 'PENDING_ASSIGN' },
      { label: '已分车', status: 'ASSIGNED' },
      { label: '配送中', status: 'DELIVERING' },
      { label: '已完成', status: 'COMPLETED' },
      { label: '已取消', status: 'CANCELED' },
    ],
    activeStatus: '',
    orders: [],
    loading: false,
    cartCount: 0,
  },

  onShow() {
    if (!ensureLogin()) return;
    this.setData({ user: getUser() });
    this.load();
    this.loadCartCount();
  },

  async load() {
    this.setData({ loading: true });
    try {
      const params = { page: 1, size: 50 };
      if (this.data.activeStatus) {
        params.status = this.data.activeStatus;
      }
      const data = await request({ url: '/api/mobile/orders', data: params });
      const orders = (data.records || []).map((order) => Object.assign({}, order, {
        statusText: STATUS_LABELS[order.status] || order.status,
        payText: PAY_LABELS[order.payStatus] || order.payStatus,
        totalText: Number(order.totalAmount || 0).toFixed(2),
        boxText: order.totalBoxes || 0,
        deliveryText: order.deliveryDate || '待安排',
        createdText: (order.createdAt || '').replace('T', ' ').slice(0, 16),
      }));
      this.setData({ orders });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },

  switchTab(e) {
    const status = e.currentTarget.dataset.status || '';
    this.setData({ activeStatus: status }, () => this.load());
  },

  goDetail(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + id });
  },

  goPay(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: '/pages/order-pay/order-pay?id=' + id });
  },

  goAgent() {
    wx.navigateTo({ url: '/pages/agent/agent' });
  },

  async loadCartCount() {
    try {
      const items = await request({ url: '/api/mobile/cart' });
      const count = (items || []).reduce((sum, item) => sum + (item.quantity || 0), 0);
      this.setData({ cartCount: count });
    } catch (e) {
      // 角标失败不影响订单列表
    }
  },

  logout() {
    logout();
    wx.reLaunch({ url: '/pages/login/login' });
  },
});
