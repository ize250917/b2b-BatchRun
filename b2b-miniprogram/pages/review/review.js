const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

const TAGS = ['准时', '态度好', '包装完好'];

Page({
  data: {
    id: 0,
    order: null,
    loading: false,
    rating: 5,
    starList: [1, 2, 3, 4, 5],
    tagList: TAGS.map((label) => ({ label, active: false })),
    content: '',
    submitting: false,
    canCommit: false,
  },

  onLoad(options) {
    if (!ensureLogin()) return;
    this.setData({ id: Number(options.id || 0) });
    this.loadOrder();
  },

  async loadOrder() {
    if (!this.data.id) return;
    this.setData({ loading: true });
    try {
      const data = await request({ url: '/api/mobile/orders/' + this.data.id });
      const task = data.task || {};
      if (data.review) {
        wx.showToast({ title: '该订单已评价', icon: 'none' });
        setTimeout(() => wx.navigateBack(), 800);
        return;
      }
      this.setData({
        order: {
          orderNo: task.orderNo,
          totalText: Number(task.totalAmount || 0).toFixed(2),
        },
        canCommit: task.status === 'COMPLETED',
      });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },

  chooseStar(e) {
    this.setData({ rating: Number(e.currentTarget.dataset.star) });
  },

  toggleTag(e) {
    const index = Number(e.currentTarget.dataset.index);
    const tagList = this.data.tagList.map((item, i) =>
      i === index ? Object.assign({}, item, { active: !item.active }) : item
    );
    this.setData({ tagList });
  },

  onContentInput(e) {
    this.setData({ content: e.detail.value });
  },

  async submit() {
    if (this.data.submitting) return;
    if (!this.data.canCommit) {
      wx.showToast({ title: '订单完成后才能评价', icon: 'none' });
      return;
    }
    const tags = this.data.tagList
      .filter((item) => item.active)
      .map((item) => item.label)
      .join(',');
    this.setData({ submitting: true });
    try {
      await request({
        url: '/api/mobile/orders/' + this.data.id + '/review',
        method: 'POST',
        data: {
          rating: this.data.rating,
          content: this.data.content.trim(),
          tags,
        },
      });
      wx.showToast({ title: '评价成功', icon: 'success' });
      setTimeout(() => wx.navigateBack(), 600);
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ submitting: false });
    }
  },

  back() {
    wx.navigateBack();
  },
});
