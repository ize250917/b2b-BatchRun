const { request } = require('../../utils/request');
const { ensureLogin } = require('../../utils/auth');

Page({
  data: {
    items: [],
    addresses: [],
    addressId: 0,
    remark: '',
    total: '0.00',
    loading: false,
    submitting: false,
    showAddressForm: false,
    form: {
      detailAddress: '',
      contactName: '',
      phone: '',
    },
  },

  onShow() {
    if (!ensureLogin()) return;
    this.load();
  },

  async load() {
    this.setData({ loading: true });
    try {
      const results = await Promise.all([
        request({ url: '/api/mobile/cart' }),
        request({ url: '/api/mobile/addresses' }),
      ]);
      const items = (results[0] || [])
        .filter((item) => item.checked && !item.invalid)
        .map((item) => Object.assign({}, item, {
          amountText: Number(item.amount || 0).toFixed(2),
        }));
      const addresses = results[1] || [];
      const defaultAddress = addresses.find((item) => item.isDefault) || addresses[0];
      const total = items.reduce((sum, item) => sum + Number(item.amount || 0), 0).toFixed(2);
      this.setData({
        items,
        addresses,
        addressId: defaultAddress ? defaultAddress.id : 0,
        total,
      });
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },

  selectAddress(e) {
    this.setData({ addressId: Number(e.currentTarget.dataset.id) });
  },

  onRemarkInput(e) {
    this.setData({ remark: e.detail.value });
  },

  toggleAddressForm() {
    this.setData({ showAddressForm: !this.data.showAddressForm });
  },

  onFormInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ ['form.' + field]: e.detail.value });
  },

  async saveAddress() {
    const form = this.data.form;
    if (!form.detailAddress || !form.contactName || !form.phone) {
      wx.showToast({ title: '地址、联系人、电话都要填', icon: 'none' });
      return;
    }
    try {
      await request({
        url: '/api/mobile/addresses',
        method: 'POST',
        data: {
          name: '小程序地址',
          detailAddress: form.detailAddress,
          contactName: form.contactName,
          phone: form.phone,
          regionId: 1,
          longitude: 118.700000,
          latitude: 32.000000,
          isDefault: true,
        },
      });
      this.setData({
        showAddressForm: false,
        form: { detailAddress: '', contactName: '', phone: '' },
      });
      this.load();
    } catch (e) {
      wx.showToast({ title: e.message, icon: 'none' });
    }
  },

  async submit() {
    if (!this.data.addressId) {
      wx.showToast({ title: '先选择收货地址', icon: 'none' });
      return;
    }
    if (this.data.items.length === 0) {
      wx.showToast({ title: '没有可结算的商品', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    try {
      const order = await request({
        url: '/api/mobile/orders',
        method: 'POST',
        data: { addressId: this.data.addressId, remark: this.data.remark },
      });
      wx.setStorageSync('lastOrder', order);
      wx.navigateTo({ url: '/pages/order-pay/order-pay?id=' + order.id });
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
