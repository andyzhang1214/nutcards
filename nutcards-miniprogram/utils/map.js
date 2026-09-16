/**
 * 腾讯地图：门店地址 -> 坐标 -> 打开地图（接入腾讯位置服务 WebService）
 * 使用前需在 https://lbs.qq.com 申请「WebService API」密钥，填入 store.js 的 API.TENCENT_MAP_KEY。
 * 地址解析失败时回退门店配置的演示坐标 lat/lng。
 */
const store = require('./store.js');

/** 地址转坐标（腾讯位置服务 geocoder/v1） */
function geocode(address) {
  return new Promise((resolve) => {
    const key = (store.API && store.API.TENCENT_MAP_KEY) || '';
    if (!key || !address) { resolve(null); return; }
    wx.request({
      url: 'https://apis.map.qq.com/ws/geocoder/v1/',
      data: { address: address, key: key },
      success: (res) => {
        const d = res.data || {};
        if (d.status === 0 && d.result && d.result.location) {
          resolve({ latitude: d.result.location.lat, longitude: d.result.location.lng });
        } else {
          resolve(null);
        }
      },
      fail: () => resolve(null)
    });
  });
}

/** 打开门店地图：优先 API 解析坐标；失败回退门店配置坐标；都没有则提示 */
function openStoreMap(shop) {
  const s = shop || {};
  return geocode(s.address).then((loc) => {
    const lat = (loc && loc.latitude) || s.lat;
    const lng = (loc && loc.longitude) || s.lng;
    if (!lat || !lng) {
      wx.showToast({ title: '暂无法定位门店，请配置腾讯地图 key', icon: 'none' });
      return;
    }
    wx.openLocation({
      latitude: Number(lat),
      longitude: Number(lng),
      name: s.name || '门店',
      address: s.address || '',
      scale: 16
    });
  });
}

module.exports = { openStoreMap, geocode };