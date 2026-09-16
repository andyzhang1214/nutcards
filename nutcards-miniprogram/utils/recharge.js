/**
 * 充值面板公共逻辑（首页 + 我的页共用）
 * 调用页面需在 data 中维护：
 *   showRecharge, packs, selIndex, selTimes, selPrice, selProductId,
 *   selDiscount（元，套餐自带优惠）, selStackable（是否允许叠加券）, couponLocked
 * 优惠券抵扣相关（本模块 setData 写入）：
 *   usableCoupons, selCouponIndex, selCouponCode, payPrice, savingPrice
 * 并在 wxml 中渲染对应的充值 sheet（包含 pack-grid / 优惠券选择 / sheet-amount / 支付按钮）
 */
const store = require('./store.js');
const pay = require('./pay.js');

/** 后端不可达时的默认套餐（次/元，优惠为分）：10次优惠200分、20次优惠400分（不允许叠加券，与后端默认一致） */
const DEFAULT_PACKS = [
  { times: 5,  price: 400, discount: 0, stackable: false },
  { times: 10, price: 800, discount: 200, stackable: false },
  { times: 20, price: 1500, discount: 400, stackable: false },
  { times: 30, price: 2100, discount: 0, stackable: false }
];

/** 加载套餐（写入 page.data.packs / selProductId，并默认选中第一项） */
function loadProducts(page) {
  store.fetchCardProducts().then((list) => {
    if (list && list.length) {
      const packs = list.map((p) => ({
        id: p.id,
        name: '+' + p.times + '次',
        times: p.times,
        price: p.price / 100,
        discount: (p.discount || 0) / 100,
        stackable: !!p.stackable
      }));
      const first = packs[0];
      const discount = first.discount || 0;
      const stackable = first.stackable;
      page.setData({
        packs,
        selIndex: 0,
        selTimes: first.times,
        selPrice: first.price,
        selDiscount: discount,
        selStackable: stackable,
        payPrice: first.price - discount,
        selProductId: first.id,
        selCouponIndex: -1,
        selCouponCode: '',
        savingPrice: discount,
        couponLocked: discount > 0 && !stackable
      });
    }
  });
}

/** 券的优惠金额（元）：CASH/FULL_REDUCTION 立减（最高抵到 0），DISCOUNT 折扣 */
function couponDiscount(c, originYuan) {
  if (c.type === 'DISCOUNT') {
    const pay = originYuan * (c.discountValue / 100);
    return Math.max(0, originYuan - pay);
  }
  return Math.min((c.discountValue || 0) / 100, originYuan);
}

/** 券是否满足门槛（元）：满减门槛与有效期 */
function couponUsable(c, originYuan) {
  if (c.type === 'FULL_REDUCTION' && c.threshold > 0 && originYuan * 100 < c.threshold) return false;
  if (c.expireAt && c.expireAt < todayStr()) return false;
  return true;
}

function todayStr() {
  const d = new Date();
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
}

function discountText(c) {
  if (c.type === 'DISCOUNT') return (c.discountValue / 10) + '折';
  if (c.type === 'CASH') return '立减 ' + (c.discountValue / 100) + ' 元';
  return (c.threshold > 0 ? '满' + (c.threshold / 100) + '元' : '无门槛') + '减 ' + (c.discountValue / 100) + ' 元';
}

/** 拉取当前用户的可用优惠券：仅「无限制 / 仅限次卡充值」且 AVAILABLE、未过期、满足门槛；
 *  套餐自带优惠且不允许叠加券（selDiscount>0 && !selStackable）时锁定不可选。 */
function loadUsableCoupons(page) {
  const user = page.data && page.data.user;
  const selDiscount = page.data.selDiscount || 0;
  const selStackable = !!page.data.selStackable;
  if (!user || !user.loggedIn) {
    page.setData({ usableCoupons: [], couponLocked: false });
    return;
  }
  if (selDiscount > 0 && !selStackable) {
    page.setData({
      usableCoupons: [],
      couponLocked: true,
      selCouponIndex: -1,
      selCouponCode: '',
      savingPrice: selDiscount,
      payPrice: (page.data.selPrice || 0) - selDiscount
    });
    return;
  }
  store.fetchCoupons().then((data) => {
    const mine = (data && data.mine) || [];
    const usable = mine
      .filter((c) => c.status === 'AVAILABLE' && c.type !== 'CARD' && c.scope !== 'SPOT'
        && couponUsable(c, page.data.selPrice))
      .map((c) => ({
        id: c.id,
        code: c.code,
        name: c.name,
        type: c.type,
        threshold: c.threshold,
        discountValue: c.discountValue,
        expireAt: c.expireAt,
        discountText: discountText(c)
      }));
    page.setData({ usableCoupons: usable, couponLocked: false });
  }).catch(() => page.setData({ usableCoupons: [], couponLocked: false }));
}

/** 打开充值面板：未登录提示请先登录；登录后刷新套餐与可用券 */
function openRecharge(page) {
  const user = page.data && page.data.user;
  if (!user || !user.loggedIn) {
    wx.showToast({ title: '请先登录', icon: 'none' });
    return;
  }
  page.setData({ showRecharge: true });
  loadUsableCoupons(page);
}

function closeRecharge(page) {
  page.setData({ showRecharge: false });
}

/** 选择套餐：切换后重新按套餐优惠计算实付；优惠套餐若不允许叠加则锁定券（不可叠加） */
function selectPack(page, e) {
  const i = Number(e.currentTarget.dataset.i);
  const p = page.data.packs[i];
  const discount = p.discount || 0;
  const stackable = !!p.stackable;
  page.setData({
    selIndex: i,
    selTimes: p.times,
    selPrice: p.price,
    selDiscount: discount,
    selStackable: stackable,
    selProductId: p.id || null,
    selCouponIndex: -1,
    selCouponCode: '',
    savingPrice: discount,
    payPrice: p.price - discount,
    couponLocked: discount > 0 && !stackable
  });
  loadUsableCoupons(page);
}

/** 选择/取消优惠券（不可叠加的优惠套餐禁用）；允许叠加时套餐优惠 + 券优惠合并 */
function selectCoupon(page, e) {
  const selDiscount = page.data.selDiscount || 0;
  if (selDiscount > 0 && !page.data.selStackable) return;
  const i = Number(e.currentTarget.dataset.i);
  const c = page.data.usableCoupons[i];
  if (!c) return;
  const couponSave = couponDiscount(c, page.data.selPrice);
  const saving = selDiscount + couponSave;
  const pay = Math.max(0, page.data.selPrice - saving);
  page.setData({
    selCouponIndex: i,
    selCouponCode: c.code,
    savingPrice: saving,
    payPrice: pay
  });
}

function clearCoupon(page) {
  const discount = page.data.selDiscount || 0;
  page.setData({
    selCouponIndex: -1,
    selCouponCode: '',
    savingPrice: discount,
    payPrice: page.data.selPrice - discount
  });
}

/** 确认支付（调 pay.recharge，成功后调 page.refreshCardStatus 刷新 banner） */
function confirmPay(page) {
  const user = page.data && page.data.user;
  if (!user || !user.loggedIn) { wx.showToast({ title: '请先登录', icon: 'none' }); return; }
  const amount = page.data.selPrice;
  const times = page.data.selTimes;
  wx.showLoading({ title: '调起支付...' });
  pay.recharge(amount, times, page.data.selProductId, page.data.selCouponCode || '')
    .then((data) => {
      wx.hideLoading();
      if (data && data.free) {
        wx.showToast({ title: '优惠券全额抵扣', icon: 'success' });
      } else {
        wx.showToast({ title: '充值成功', icon: 'success' });
      }
      const discount = page.data.selDiscount || 0;
      page.setData({ showRecharge: false, selCouponIndex: -1, selCouponCode: '', savingPrice: discount, payPrice: page.data.selPrice - discount });
      if (typeof page.refreshCardStatus === 'function') {
        page.refreshCardStatus(user);
      }
      if (typeof page.onShow === 'function') {
        page.onShow(); // 刷新优惠券与次卡数据
      }
    })
    .catch((err) => {
      wx.hideLoading();
      const msg = (err && err.errMsg) ? err.errMsg : (err && err.message ? err.message : '');
      if (msg.indexOf('cancel') > -1 || msg === 'cancel') {
        wx.showToast({ title: '已取消支付', icon: 'none' });
      } else {
        wx.showToast({ title: msg || '支付失败', icon: 'none' });
      }
    });
}

module.exports = {
  DEFAULT_PACKS,
  loadProducts,
  openRecharge,
  closeRecharge,
  selectPack,
  selectCoupon,
  clearCoupon,
  confirmPay,
  couponDiscount,
  discountText,
  couponUsable
};