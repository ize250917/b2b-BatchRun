function saveAuth(data) {
  wx.setStorageSync('token', data.token);
  wx.setStorageSync('user', {
    userId: data.userId,
    role: data.role,
    displayName: data.displayName,
  });
}

function getUser() {
  return wx.getStorageSync('user') || null;
}

function logout() {
  // 清掉当前用户的客服本地会话记录，避免换账号后看到上一个人的聊天
  const user = getUser() || {};
  wx.removeStorageSync('agent_session_' + (user.userId || 'anon'));
  wx.removeStorageSync('token');
  wx.removeStorageSync('user');
}

function ensureLogin() {
  if (!wx.getStorageSync('token')) {
    wx.reLaunch({ url: '/pages/login/login' });
    return false;
  }
  return true;
}

module.exports = { saveAuth, getUser, logout, ensureLogin };
