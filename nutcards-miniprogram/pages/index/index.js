const store = require('../../utils/store.js');
const pay = require('../../utils/pay.js');
const recharge = require('../../utils/recharge.js');

Page({
  data: {
    shop: {},
    user: {},
    card: null,
    cardStatus: null, // 次卡状态（后端返回 / 本地回退）
    couponCount: 0,
    showRecharge: false,
    packs: [], // 次卡套餐从后端 /api/card-products 动态加载
    selIndex: 0,
    selTimes: 0,
    selPrice: 0,
    selProductId: null, // 后端次卡套餐 id
    selDiscount: 0,     // 套餐自带优惠（元），有优惠且不可叠加时锁定优惠券
    selStackable: false, // 套餐优惠是否允许叠加优惠券
    couponLocked: false,
    // 优惠券抵扣
    usableCoupons: [],
    selCouponIndex: -1,
    selCouponCode: '',
    savingPrice: 0,
    payPrice: 0,
    // 现场消费（支持优惠券：仅限普通消费/无限制；可选择后台配置的物品自动带出金额）
    showSpot: false,
    spotAmount: '',
    spotProducts: [],       // 后台现场消费物品（ACTIVE）
    selSpotProductIndex: -1, // 选中的物品，-1 表示手动输入
    spotUsableCoupons: [],
    spotSelCouponIndex: -1,
    spotSelCouponCode: '',
    spotSavingPrice: 0,
    spotPayPrice: 0,
    // 本周鱼讯
    fishNotice: null,        // 最新一条
    showFishNotice: false,   // 鱼讯详情弹层
    fishHistory: [],         // 历史鱼讯
    historyPage: 0,
    historyHasMore: true,
    historyLoading: false,
    showFishHistory: false   // 历史鱼讯弹层
  },
  onShow() {
    const user = store.getUser();
    this.setData({
      shop: store.getShop(),
      user: user,
      card: store.getMyCard(),
      couponCount: store.getCouponCount()
    });
    this.refreshCardStatus(user);
    recharge.loadProducts(this);
    this.loadFishNotice();
  },
  /* 下拉刷新：强制刷新鱼讯/次卡/现场商品缓存 */
  onPullDownRefresh() {
    const user = store.getUser();
    if (user && user.loggedIn && user.openid) {
      store.fetchCardStatus(user.openid, { force: true }).then((vo) => {
        this.setData({ cardStatus: vo || null });
      });
    }
    this.loadFishNotice(true);
    store.fetchSpotProducts({ force: true }).then(() => {});
    wx.stopPullDownRefresh();
  },
  /* 拉取最新鱼讯（首页 banner）；force=true 时跳过缓存直连后端 */
  loadFishNotice(force) {
    store.fetchFishNoticeLatest(force ? { force: true } : undefined).then((n) => {
      this.setData({ fishNotice: n || null });
    });
  },
  /* 打开鱼讯详情 */
  openFishNotice() {
    if (!this.data.fishNotice) return;
    this.setData({ showFishNotice: true });
  },
  closeFishNotice() {
    this.setData({ showFishNotice: false });
  },
  /* 打开历史鱼讯（重置分页，加载第一页） */
  openFishHistory() {
    this.setData({
      fishHistory: [],
      historyPage: 0,
      historyHasMore: true,
      showFishHistory: true,
      historyLoading: false
    });
    this.loadHistory();
  },
  closeFishHistory() {
    this.setData({ showFishHistory: false });
  },
  /* 上滑到底部加载更早的历史鱼讯 */
  loadHistory() {
    if (this.data.historyLoading || !this.data.historyHasMore) return;
    this.setData({ historyLoading: true });
    const page = this.data.historyPage;
    store.fetchFishNotices(page, 10).then((list) => {
      const hasMore = list.length >= 10;
      this.setData({
        fishHistory: this.data.fishHistory.concat(list),
        historyPage: page + 1,
        historyHasMore: hasMore,
        historyLoading: false
      });
    });
  },
  /* 次卡状态：必须真正登录（有 token+openid）才拉取后端；否则清空，不显示任何次卡信息 */
  refreshCardStatus(user) {
    const token = store.getToken();
    const openid = user && user.openid;
    if (!user || !user.loggedIn || !token || !openid) {
      this.setData({ cardStatus: null });
      return;
    }
    store.fetchCardStatus(openid).then((vo) => {
      // 后端可达即使用真实数据；不可达则清空（不再回退本地，避免假数据）
      this.setData({ cardStatus: vo || null });
    });
  },
  /* 次卡消费：后端核销 1 次 */
  goPay() {
    const user = this.data.user;
    if (!user.loggedIn) {
      wx.showToast({ title: '请先登录', icon: 'none' });
      return;
    }
    wx.showModal({
      title: '次卡消费',
      content: '核销 1 次路亚垂钓？',
      success: (res) => {
        if (!res.confirm) return;
        wx.showLoading({ title: '核销中...' });
        store.consumeTimesByBackend(user.openid, 1)
          .then(() => {
            wx.hideLoading();
            wx.showToast({ title: '核销成功', icon: 'success' });
            this.refreshCardStatus(user);
          })
          .catch((err) => {
            wx.hideLoading();
            wx.showToast({ title: (err && err.message) || '核销失败', icon: 'none' });
          });
      }
    });
  },
  /* 现场消费：未登录也能打开（先弹窗，登录可选）；支持优惠券（仅限普通消费/无限制） */
  openSpotPay() {
    this.setData({
      showSpot: true,
      spotAmount: '',
      spotProducts: [],
      selSpotProductIndex: -1,
      spotUsableCoupons: [],
      spotSelCouponIndex: -1,
      spotSelCouponCode: '',
      spotSavingPrice: 0,
      spotPayPrice: 0
    });
    this.loadSpotProducts();
    const user = this.data.user;
    if (user.loggedIn) {
      this.loadSpotCoupons();
    }
  },
  /* 拉取后台现场消费物品（仅 ACTIVE），价格转元展示 */
  loadSpotProducts() {
    store.fetchSpotProducts().then((list) => {
      const items = (list || []).map((p) => ({
        id: p.id,
        name: p.name,
        price: p.price,                       // 分
        priceText: fmtYuan(p.price)           // 元
      }));
      this.setData({ spotProducts: items });
    }).catch(() => this.setData({ spotProducts: [] }));
  },
  /* 拉取现场消费可用券（AVAILABLE 且非次卡券、非仅限次卡充值） */
  loadSpotCoupons() {
    const self = this;
    store.fetchCoupons().then((data) => {
      const mine = (data && data.mine) || [];
      const usable = mine
        .filter((c) => c.status === 'AVAILABLE' && c.type !== 'CARD' && c.scope !== 'RECHARGE')
        .map((c) => ({
          id: c.id,
          code: c.code,
          name: c.name,
          type: c.type,
          threshold: c.threshold,
          discountValue: c.discountValue,
          expireAt: c.expireAt,
          discountText: recharge.discountText(c)
        }));
      self.setData({ spotUsableCoupons: usable });
    }).catch(() => self.setData({ spotUsableCoupons: [] }));
  },
  closeSpotPay() {
    this.setData({ showSpot: false, selSpotProductIndex: -1 });
  },
  /* 选择物品：自动带出金额；再次点击取消选中回到手动输入 */
  selectSpotProduct(e) {
    const i = Number(e.currentTarget.dataset.i);
    if (this.data.selSpotProductIndex === i) {
      this.setData({ selSpotProductIndex: -1 });
      return;
    }
    const p = this.data.spotProducts[i];
    if (!p) return;
    const amount = p.price / 100; // 元
    const patch = { selSpotProductIndex: i, spotAmount: String(amount) };
    const idx = this.data.spotSelCouponIndex;
    if (idx > -1) {
      const c = this.data.spotUsableCoupons[idx];
      if (c && recharge.couponUsable(c, amount)) {
        const saving = recharge.couponDiscount(c, amount);
        patch.spotSavingPrice = saving;
        patch.spotPayPrice = Math.max(0, amount - saving);
      } else {
        patch.spotSelCouponIndex = -1;
        patch.spotSelCouponCode = '';
        patch.spotSavingPrice = 0;
        patch.spotPayPrice = amount;
      }
    } else {
      patch.spotSavingPrice = 0;
      patch.spotPayPrice = amount;
    }
    this.setData(patch);
  },
  onSpotInput(e) {
    const amount = Number(e.detail.value) || 0;
    const patch = { spotAmount: e.detail.value };
    // 手动修改金额时取消物品选中（回到手动输入模式）
    if (this.data.selSpotProductIndex > -1) patch.selSpotProductIndex = -1;
    const idx = this.data.spotSelCouponIndex;
    if (idx > -1) {
      const c = this.data.spotUsableCoupons[idx];
      if (c && recharge.couponUsable(c, amount)) {
        const saving = recharge.couponDiscount(c, amount);
        patch.spotSavingPrice = saving;
        patch.spotPayPrice = Math.max(0, amount - saving);
      } else {
        // 门槛不足或金额变化后券失效 → 清除券
        patch.spotSelCouponIndex = -1;
        patch.spotSelCouponCode = '';
        patch.spotSavingPrice = 0;
        patch.spotPayPrice = amount;
      }
    } else {
      patch.spotSavingPrice = 0;
      patch.spotPayPrice = amount;
    }
    this.setData(patch);
  },
  selectSpotCoupon(e) {
    const i = Number(e.currentTarget.dataset.i);
    const c = this.data.spotUsableCoupons[i];
    if (!c) return;
    const amount = Number(this.data.spotAmount) || 0;
    if (amount <= 0) { wx.showToast({ title: '请先输入消费金额', icon: 'none' }); return; }
    const saving = recharge.couponDiscount(c, amount);
    this.setData({
      spotSelCouponIndex: i,
      spotSelCouponCode: c.code,
      spotSavingPrice: saving,
      spotPayPrice: Math.max(0, amount - saving)
    });
  },
  clearSpotCoupon() {
    const amount = Number(this.data.spotAmount) || 0;
    this.setData({
      spotSelCouponIndex: -1,
      spotSelCouponCode: '',
      spotSavingPrice: 0,
      spotPayPrice: amount
    });
  },
  confirmSpotPay() {
    const user = this.data.user;
    // 未登录则先自动登录
    if (!user.loggedIn) {
      wx.showLoading({ title: '登录中...' });
      store.login({})
        .then((u) => {
          wx.hideLoading();
          this.setData({ user: u });
          this.onShow();
          this.confirmSpotPay(); // 重试支付
        })
        .catch((err) => {
          wx.hideLoading();
          wx.showToast({ title: (err && err.message) || '登录失败', icon: 'none' });
        });
      return;
    }
    const amount = Number(this.data.spotAmount);
    if (!(amount > 0)) {
      wx.showToast({ title: '请输入消费金额', icon: 'none' });
      return;
    }
    wx.showLoading({ title: '调起支付...' });
    pay.spotPay(amount, this.data.spotSelCouponCode || '')
      .then((data) => {
        wx.hideLoading();
        wx.showToast({ title: (data && data.free) ? '优惠券全额抵扣' : '支付成功', icon: 'success' });
        this.setData({
          showSpot: false,
          selSpotProductIndex: -1,
          spotSelCouponIndex: -1,
          spotSelCouponCode: '',
          spotSavingPrice: 0,
          spotPayPrice: 0
        });
      })
      .catch((err) => {
        wx.hideLoading();
        const msg = (err && err.errMsg) ? err.errMsg : (err && err.message ? err.message : '');
        if (msg.indexOf('cancel') > -1 || msg === 'cancel') {
          wx.showToast({ title: '已取消支付', icon: 'none' });
        } else {
          wx.showToast({ title: '支付失败', icon: 'none' });
        }
      });
  },
  goCoupons() {
    wx.switchTab({ url: '/pages/mine/mine' });
  },
  /* 登录入口已收敛到「我的」页顶部头像区，首页仅做跳转引导 */
  goMine() {
    wx.switchTab({ url: '/pages/mine/mine' });
  },
  /* 首页直接微信快捷登录（不再跳转「我的」页） */
  goLogin() {
    wx.showLoading({ title: '登录中...' });
    store.login({})
      .then((user) => {
        wx.hideLoading();
        wx.showToast({ title: '登录成功', icon: 'success' });
        this.setData({ user });
        this.onShow();
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '登录失败', icon: 'none' });
      });
  },
  /* 用本地卡同步 banner 次卡状态（充值/核销后） */
  syncCardStatus() {
    const c = store.getMyCard();
    this.setData({
      cardStatus: c
        ? { hasCard: true, cardName: c.name, remainTimes: c.remain, totalTimes: c.total, usedTimes: c.used, service: c.service, status: 'ACTIVE' }
        : { hasCard: false }
    });
  },
  /* 充值面板（首页/我的页共用，逻辑在 utils/recharge.js） */
  openRecharge() { recharge.openRecharge(this); },
  closeRecharge() { recharge.closeRecharge(this); },
  selectPack(e) { recharge.selectPack(this, e); },
  selectCoupon(e) { recharge.selectCoupon(this, e); },
  clearCoupon() { recharge.clearCoupon(this); },
  confirmPay() { recharge.confirmPay(this); }
});

/* 分 -> 元：整数显示整数，否则保留两位（现场消费物品价格展示） */
function fmtYuan(fen) {
  const y = (fen || 0) / 100;
  return y % 1 === 0 ? String(y) : y.toFixed(2);
}
