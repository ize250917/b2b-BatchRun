const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

Page({
  data: {
    items: [],
    loading: false,
    total: '0.00',
    checkedCount: 0,
    cartCount: 0,
    allChecked: false,
  },

  onShow() {
    if (!ensureLogin()) return;
    this.load();
  },

  async load() {
    this.setData({ loading: true });
    try {
      const data = await request({ url: '/api/mobile/cart' });
      const items = (data || []).map((item, index) => Object.assign({}, item, {
        initial: (item.productName || '货').slice(0, 1),
        thumbClass: 'thumb-' + (index % 3),
        priceText: Number(item.price || 0).toFixed(2),
        amountText: Number(item.amount || 0).toFixed(2),
      }));
      this.setData({ items }, () => this.recalc());
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },

  recalc() {
    const items = this.data.items;
    const valid = items.filter((item) => !item.invalid);
    const checked = items.filter((item) => item.checked && !item.invalid);
    const total = checked.reduce((sum, item) => sum + Number(item.amount || 0), 0).toFixed(2);
    const cartCount = items.reduce((sum, item) => sum + Number(item.quantity || 0), 0);
    this.setData({
      total,
      checkedCount: checked.length,
      cartCount,
      allChecked: valid.length > 0 && valid.every((item) => item.checked),
    });
  },

  async toggle(e) {
    const id = Number(e.currentTarget.dataset.id);
    const item = this.data.items.find((row) => row.id === id);
    if (!item || item.invalid) return;
    try {
      await request({
        url: '/api/mobile/cart/items/' + id,
        method: 'PUT',
        data: { checked: !item.checked },
      });
      this.load();
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  async changeQty(e) {
    const id = Number(e.currentTarget.dataset.id);
    const delta = Number(e.currentTarget.dataset.delta);
    const item = this.data.items.find((row) => row.id === id);
    if (!item) return;
    const quantity = Math.max(1, Number(item.quantity || 1) + delta);
    try {
      await request({
        url: '/api/mobile/cart/items/' + id,
        method: 'PUT',
        data: { quantity },
      });
      this.load();
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  async remove(e) {
    const id = Number(e.currentTarget.dataset.id);
    try {
      await request({ url: '/api/mobile/cart/items/' + id, method: 'DELETE' });
      this.load();
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  async toggleAll() {
    const target = !this.data.allChecked;
    const valid = this.data.items.filter((item) => !item.invalid);
    try {
      await Promise.all(valid.map((item) => request({
        url: '/api/mobile/cart/items/' + item.id,
        method: 'PUT',
        data: { checked: target },
      })));
      this.load();
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  goConfirm() {
    if (this.data.checkedCount === 0) {
      wx.showToast({ title: '先勾选要结算的商品', icon: 'none' });
      return;
    }
    wx.navigateTo({ url: '/pages/order-confirm/order-confirm' });
  },
});
