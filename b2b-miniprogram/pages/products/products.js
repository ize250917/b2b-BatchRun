const { request } = require('../../utils/request');
const { getUser, logout, ensureLogin } = require('../../utils/auth');

Page({
  data: {
    user: null,
    categories: [],
    activeCategory: 0,
    keyword: '',
    products: [],
    loading: false,
    cartCount: 0,
  },

  onShow() {
    if (!ensureLogin()) return;
    this.setData({ user: getUser() });
    this.loadCategories();
    this.loadProducts();
    this.loadCartCount();
  },

  async loadCategories() {
    try {
      const categories = await request({ url: '/api/mobile/categories' });
      this.setData({ categories: categories || [] });
    } catch (e) {
      this.toast(e.message);
    }
  },

  async loadProducts() {
    this.setData({ loading: true });
    try {
      const params = { page: 1, size: 50 };
      if (this.data.keyword) params.keyword = this.data.keyword;
      if (this.data.activeCategory) params.categoryId = this.data.activeCategory;
      const data = await request({ url: '/api/mobile/products', data: params });
      const products = (data.records || []).map((item, index) => Object.assign({}, item, {
        initial: (item.name || '货').slice(0, 1),
        thumbClass: 'thumb-' + (index % 3),
        priceText: Number(item.price || 0).toFixed(2),
      }));
      this.setData({ products });
    } catch (e) {
      this.toast(e.message);
    } finally {
      this.setData({ loading: false });
    }
  },

  async loadCartCount() {
    try {
      const items = await request({ url: '/api/mobile/cart' });
      const count = (items || []).reduce((sum, item) => sum + (item.quantity || 0), 0);
      this.setData({ cartCount: count });
    } catch (e) {
      // 购物车角标失败不影响商品浏览
    }
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value });
  },

  search() {
    this.loadProducts();
  },

  selectCategory(e) {
    const id = e.currentTarget.dataset.id;
    this.setData({ activeCategory: id === 'all' ? 0 : Number(id) }, () => this.loadProducts());
  },

  async addToCart(e) {
    const id = Number(e.currentTarget.dataset.id);
    const product = this.data.products.find((item) => item.id === id);
    if (!product) return;
    try {
      await request({
        url: '/api/mobile/cart/items',
        method: 'POST',
        data: { productId: id, quantity: product.minOrderQty || 1 },
      });
      wx.showToast({ title: '已加入购物车', icon: 'success' });
      this.loadCartCount();
    } catch (err) {
      this.toast(err.message);
    }
  },

  goAgent() {
    wx.navigateTo({ url: '/pages/agent/agent' });
  },

  logout() {
    logout();
    wx.reLaunch({ url: '/pages/login/login' });
  },

  toast(message) {
    wx.showToast({ title: message, icon: 'none' });
  },
});
