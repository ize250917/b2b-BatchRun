const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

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

function timeText(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '';
}

Page({
  data: {
    id: 0,
    detail: null,
    loading: false,
    canPay: false,
    canDelete: false,
    canReview: false,
    deleting: false,
  },

  onLoad(options) {
    if (!ensureLogin()) return;
    this.setData({ id: Number(options.id || 0) });
  },

  onShow() {
    if (this.data.id) {
      this.load();
    }
  },

  async load() {
    this.setData({ loading: true });
    try {
      const data = await request({ url: '/api/mobile/orders/' + this.data.id });
      const task = data.task || {};

      const items = (data.items || []).map((item) => Object.assign({}, item, {
        priceText: Number(item.unitPrice || 0).toFixed(2),
        amountText: Number(item.amount || 0).toFixed(2),
        equivalentText: Number(item.equivalentTotal || 0).toFixed(2),
      }));

      const logs = (data.statusLogs || []).map((log) => Object.assign({}, log, {
        fromText: log.fromStatus ? (STATUS_LABELS[log.fromStatus] || log.fromStatus) : '创建',
        toText: STATUS_LABELS[log.toStatus] || log.toStatus,
        timeText: timeText(log.createdAt),
      }));

      const appointment = (task.appointmentStart || task.appointmentEnd)
        ? `${timeText(task.appointmentStart) || '-'} ~ ${timeText(task.appointmentEnd) || '-'}`
        : '未指定';

      const reviewData = data.review || null;
      const rating = reviewData ? Number(reviewData.rating || 0) : 0;
      const review = reviewData ? {
        rating,
        stars: '★'.repeat(rating) + '☆'.repeat(Math.max(0, 5 - rating)),
        content: reviewData.content || '',
        tags: reviewData.tags || '',
        timeText: timeText(reviewData.createdAt),
      } : null;

      this.setData({
        detail: {
          task: Object.assign({}, task, {
            statusText: STATUS_LABELS[task.status] || task.status,
            payText: PAY_LABELS[task.payStatus] || task.payStatus,
            totalText: Number(task.totalAmount || 0).toFixed(2),
            appointmentText: appointment,
            deliveryText: task.deliveryDate || '待安排',
          }),
          items,
          logs,
          wave: data.wave || null,
          review,
        },
        canPay: task.status === 'PENDING_PAYMENT',
        canDelete: ['PENDING_PAYMENT', 'PENDING_ASSIGN'].includes(task.status),
        canReview: task.status === 'COMPLETED' && !reviewData,
      });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },

  goPay() {
    wx.navigateTo({ url: '/pages/order-pay/order-pay?id=' + this.data.id });
  },

  goReview() {
    wx.navigateTo({ url: '/pages/review/review?id=' + this.data.id });
  },

  confirmDelete() {
    if (this.data.deleting) return;
    wx.showModal({
      title: '删除订单',
      content: '删除后订单会取消；已支付订单会退款并回补库存。确定删除？',
      confirmText: '删除',
      confirmColor: '#b3261e',
      success: (res) => {
        if (res.confirm) {
          this.doDelete();
        }
      },
    });
  },

  async doDelete() {
    this.setData({ deleting: true });
    try {
      await request({ url: '/api/mobile/orders/' + this.data.id, method: 'DELETE' });
      wx.showToast({ title: '已删除', icon: 'success' });
      setTimeout(() => wx.navigateBack(), 500);
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ deleting: false });
    }
  },

  back() {
    wx.navigateBack();
  },
});
