Component({
  options: {
    styleIsolation: 'apply-shared',
  },

  properties: {
    active: {
      type: String,
      value: '',
    },
    cartCount: {
      type: Number,
      value: 0,
    },
  },

  methods: {
    goProducts() {
      if (this.data.active !== 'products') {
        wx.redirectTo({ url: '/pages/products/products' });
      }
    },
    goCart() {
      if (this.data.active !== 'cart') {
        wx.redirectTo({ url: '/pages/cart/cart' });
      }
    },
    goOrders() {
      if (this.data.active !== 'orders') {
        wx.redirectTo({ url: '/pages/orders/orders' });
      }
    },
  },
});
