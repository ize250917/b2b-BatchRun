const BASE_URL = 'http://localhost:8080';

function request(options) {
  return new Promise((resolve, reject) => {
    const token = wx.getStorageSync('token');
    wx.request({
      url: BASE_URL + options.url,
      method: options.method || 'GET',
      data: options.data,
      header: Object.assign(
        { 'Content-Type': 'application/json' },
        token ? { Authorization: 'Bearer ' + token } : {},
        options.header || {}
      ),
      success(res) {
        if (res.statusCode === 401) {
          const user = wx.getStorageSync('user') || {};
          wx.removeStorageSync('agent_session_' + (user.userId || 'anon'));
          wx.removeStorageSync('token');
          wx.removeStorageSync('user');
          wx.reLaunch({ url: '/pages/login/login' });
          reject(new Error('登录已过期，请重新登录'));
          return;
        }
        const body = res.data;
        if (body && typeof body.code === 'number' && body.code !== 0) {
          reject(new Error(body.message || '请求失败'));
          return;
        }
        resolve(body ? body.data : res.data);
      },
      fail(err) {
        reject(new Error(err.errMsg || '网络请求失败，检查后端是否启动'));
      },
    });
  });
}

module.exports = { request, BASE_URL };
