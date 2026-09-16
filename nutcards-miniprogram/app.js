const store = require('./utils/store.js');

App({
  onLaunch() {
    // 首次启动写入演示种子数据
    store.ensureSeed();

    // 启用云托管内网通道：callContainer 必须先 init。
    // - 小程序 AppID 与云托管服务必须归属同一微信账号 ✓（AppID 在 project.config.json 填）
    // - CLOUD_ENV 在 utils/store.js 的 PROD/CLOUD_ENV 处设置
    if (store.API.USE_CLOUD && store.API.CLOUD_ENV && store.API.CLOUD_ENV.indexOf('REPLACE_WITH_') !== 0) {
      try {
        wx.cloud.init({
          env: store.API.CLOUD_ENV,
          // 不开 traceUser，避免上报无关用户访问数据
          traceUser: false
        });
      } catch (e) {
        // 容错：callContainer 失败时会走浏览器原生 wx.request 的回调分支（兜底）
        console.error('wx.cloud.init 失败:', e);
      }
    }
  },
  globalData: {}
});
