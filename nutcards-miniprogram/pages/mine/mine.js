const store = require('../../utils/store.js');
const recharge = require('../../utils/recharge.js');
const mapUtil = require('../../utils/map.js');

Page({
  data: {
    shop: {},
    user: {},
    cardStatus: null, // 后端次卡状态
    couponCount: 0,
    coupons: [],
    claimableCoupons: [],
    showCoupons: false,
    // 充值记录
    rechargeOrders: [],
    showRechargeList: false,
    recordListTitle: '充值记录',
    // 卡片详情
    showCardDetail: false,
    // 卡券兑换
    showExchange: false,
    exchangeCode: '',
    // 充值面板（与首页共用逻辑，UI 单独渲染）
    showRecharge: false,
    packs: [], // 次卡套餐从后端 /api/card-products 动态加载
    selIndex: 0,
    selTimes: 0,
    selPrice: 0,
    selProductId: null,
    selDiscount: 0,     // 套餐自带优惠（元），有优惠且不可叠加时锁定优惠券
    selStackable: false, // 套餐优惠是否允许叠加优惠券
    couponLocked: false,
    // 优惠券抵扣
    usableCoupons: [],
    selCouponIndex: -1,
    selCouponCode: '',
    savingPrice: 0,
    payPrice: 0,
    menu: [
      { icon: '📋', name: '消费记录', url: '', action: 'consume' },
      { icon: '💰', name: '充值记录', url: '', action: 'recharge' },
      { icon: '🎫', name: '卡片管理', url: '', action: 'card' },
      { icon: '🎁', name: '卡券兑换', url: '', action: 'exchange' }
    ],
    phoneInput: '',
    isDemo: !!store.API.DEMO_OPENID,
    // 编辑资料弹层（wx.getUserProfile 已废弃，引导用户主动选头像+输入昵称）
    showProfile: false,
    profileDraft: { avatar: '', nickname: '' },
    profileSaving: false
  },
  onShow() {
    const user = store.getUser();
    this.setData({
      shop: store.getShop(),
      user: user,
      couponCount: store.getCouponCount()
    });
    if (user.loggedIn && user.openid) {
      // 拉优惠券
      store.fetchCoupons().then((data) => {
        const mine = (data.mine || []).map(fmtCoupon);
        const claimable = (data.claimable || []).map(fmtCoupon);
        this.setData({
          coupons: mine,
          claimableCoupons: claimable,
          couponCount: mine.length
        });
      });
      // 拉次卡状态（仅登录用户，未登录保持 null，banner 不渲染任何信息）
      store.fetchCardStatus(user.openid).then((vo) => {
        this.setData({ cardStatus: vo || null });
      });
      // 拉充值套餐（次卡 banner 充值面板用）
      recharge.loadProducts(this);
    } else {
      this.setData({ cardStatus: null });
    }
  },
  /* 头像区点击：未登录时一键自动登录（demo 模式直接用种子 openid），已登录无操作 */
  goLogin() {
    if (this.data.user.loggedIn) return;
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

  /* 已登录用户：打开编辑资料弹层（选择头像 + 输入昵称） */
  openProfile() {
    const user = this.data.user || {};
    this.setData({
      showProfile: true,
      profileDraft: {
        avatar: user.avatar || '',
        nickname: user.name || ''
      }
    });
  },
  closeProfile() {
    if (this.data.profileSaving) return;
    this.setData({ showProfile: false });
  },

  /* 微信 chooseAvatar：暂存临时路径，等用户点保存时再上传（避免中途关闭导致服务器残留文件） */
  onChooseAvatar(e) {
    const tempPath = e.detail && e.detail.avatarUrl;
    if (!tempPath) return;
    this.setData({ 'profileDraft.avatar': tempPath, 'profileDraft.avatarLocal': true });
  },

  onNicknameInput(e) {
    this.setData({ 'profileDraft.nickname': e.detail.value || '' });
  },

  saveProfile() {
    const draft = this.data.profileDraft || {};
    if (!draft.nickname && !draft.avatar) {
      wx.showToast({ title: '请选择头像或输入昵称', icon: 'none' });
      return;
    }
    this.setData({ profileSaving: true });

    const doUpdate = (avatarUrl) => {
      store.updateProfile(draft.nickname || '', avatarUrl || '')
        .then((updated) => {
          const cur = store.getUser() || {};
          const next = Object.assign({}, cur, {
            name: updated.nickname || draft.nickname || cur.name,
            avatar: updated.avatar || avatarUrl || cur.avatar
          });
          store.saveUser(next);
          this.setData({ user: next, showProfile: false, profileSaving: false, 'profileDraft.avatarLocal': false });
          wx.showToast({ title: '保存成功', icon: 'success' });
        })
        .catch((err) => {
          this.setData({ profileSaving: false });
          wx.showToast({ title: (err && err.message) || '保存失败', icon: 'none' });
        });
    };

    // 头像为本地临时路径 → 先上传再保存
    if (draft.avatarLocal && draft.avatar) {
      store.uploadAvatar(draft.avatar).then(doUpdate).catch((err) => {
        this.setData({ profileSaving: false });
        wx.showToast({ title: (err && err.message) || '上传失败', icon: 'none' });
      });
    } else {
      doUpdate(draft.avatar || '');
    }
  },
  onPhoneInput(e) {
    this.setData({ phoneInput: e.detail.value });
  },
  /* 真实模式：getPhoneNumber 授权 → code 交后端换号 */
  onGetPhone(e) {
    const code = e.detail && e.detail.code;
    if (!code) { wx.showToast({ title: '已取消授权', icon: 'none' }); return; }
    wx.showLoading({ title: '绑定中...' });
    store.bindPhone({ code })
      .then((user) => {
        wx.hideLoading();
        wx.showToast({ title: '绑定成功', icon: 'success' });
        this.setData({ user, phoneInput: '' });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '绑定失败', icon: 'none' });
      });
  },
  /* demo 模式：直接输入手机号绑定（仅本地联调） */
  savePhoneDemo() {
    const phone = (this.data.phoneInput || '').trim();
    if (!/^1\d{10}$/.test(phone)) { wx.showToast({ title: '手机号格式不正确', icon: 'none' }); return; }
    wx.showLoading({ title: '绑定中...' });
    store.bindPhone({ phone })
      .then((user) => {
        wx.hideLoading();
        wx.showToast({ title: '绑定成功', icon: 'success' });
        this.setData({ user, phoneInput: '' });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '绑定失败', icon: 'none' });
      });
  },
  /* 次卡 banner 充值：就地打开充值面板（与首页共用 utils/recharge.js） */
  openRecharge() { recharge.openRecharge(this); },
  closeRecharge() { recharge.closeRecharge(this); },
  selectPack(e) { recharge.selectPack(this, e); },
  selectCoupon(e) { recharge.selectCoupon(this, e); },
  clearCoupon() { recharge.clearCoupon(this); },
  confirmPay() { recharge.confirmPay(this); },
  /* 优惠券弹层 */
  openCoupons() {
    this.setData({ showCoupons: true });
  },
  closeCoupons() {
    this.setData({ showCoupons: false });
  },
  claimCoupon(e) {
    const code = e.currentTarget.dataset.code;
    wx.showLoading({ title: '领取中...' });
    store.claimCoupon(code)
      .then(() => {
        wx.hideLoading();
        wx.showToast({ title: '领取成功', icon: 'success' });
        store.fetchCoupons().then((data) => {
          this.setData({
            coupons: (data.mine || []).map(fmtCoupon),
            claimableCoupons: (data.claimable || []).map(fmtCoupon),
            couponCount: (data.mine || []).length
          });
        });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '领取失败', icon: 'none' });
      });
  },
  /* 充值记录弹层：只显示次卡的成功充值/兑换记录（后端已过滤） */
  openRechargeList(title) {
    if (!this.data.user.loggedIn) { wx.showToast({ title: '请先登录', icon: 'none' }); return; }
    if (title) this.setData({ recordListTitle: title });
    wx.showLoading({ title: '加载中...' });
    store.fetchRechargeOrders()
      .then((list) => {
        wx.hideLoading();
        const items = (list || []).map((o) => ({
          id: o.id,
          title: (o.cardName || '次卡') + ' × ' + o.times + '次',
          sub: '订单号 ' + o.orderNo,
          sub2: o.paidAt || o.createdAt || '',
          amountText: o.amount > 0 ? '¥' + (o.amount / 100).toFixed(2) : '兑换券',
          statusText: '已支付',
          ok: true
        }));
        this.setData({ rechargeOrders: items, showRechargeList: true });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '加载失败', icon: 'none' });
      });
  },
  /* 消费记录弹层：所有次卡核销使用 + 现场消费记录 */
  openConsumeList() {
    if (!this.data.user.loggedIn) { wx.showToast({ title: '请先登录', icon: 'none' }); return; }
    this.setData({ recordListTitle: '消费记录' });
    wx.showLoading({ title: '加载中...' });
    store.fetchConsumeRecords()
      .then((list) => {
        wx.hideLoading();
        const items = (list || []).map((r) => {
          if (r.type === 'SPOT') {
            return {
              id: r.id,
              title: '现场消费',
              sub: '¥' + ((r.amount || 0) / 100).toFixed(2),
              sub2: r.createdAt || '',
              amountText: '',
              statusText: '',
              ok: true
            };
          }
          return {
            id: r.id,
            title: r.service || '次卡核销',
            sub: '核销 ' + (r.usedTimes || 0) + ' 次 · 剩余 ' + (r.remainTimes || 0) + ' 次',
            sub2: r.createdAt || '',
            amountText: '',
            statusText: '',
            ok: true
          };
        });
        this.setData({ rechargeOrders: items, showRechargeList: true });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '加载失败', icon: 'none' });
      });
  },
  closeRechargeList() {
    this.setData({ showRechargeList: false });
  },
  /* 卡片管理 */
  openCardDetail() {
    if (!this.data.user.loggedIn) { wx.showToast({ title: '请先登录', icon: 'none' }); return; }
    this.setData({ showCardDetail: true });
  },
  closeCardDetail() {
    this.setData({ showCardDetail: false });
  },
  /* 卡券兑换 */
  openExchange() {
    if (!this.data.user.loggedIn) { wx.showToast({ title: '请先登录', icon: 'none' }); return; }
    this.setData({ showExchange: true, exchangeCode: '' });
  },
  closeExchange() {
    this.setData({ showExchange: false });
  },
  onExchangeInput(e) {
    this.setData({ exchangeCode: e.detail.value });
  },
  doExchange() {
    const code = (this.data.exchangeCode || '').trim();
    if (!code) { wx.showToast({ title: '请输入兑换码', icon: 'none' }); return; }
    wx.showLoading({ title: '兑换中...' });
    store.exchange(code)
      .then((res) => {
        wx.hideLoading();
        const msg = res.type === 'COUPON'
          ? '优惠券「' + res.name + '」兑换成功，可在「我的-优惠券」查看'
          : '次卡「' + res.name + '」已发放 ' + res.times + ' 次，可在「卡片管理」查看';
        this.setData({ showExchange: false, exchangeCode: '' });
        wx.showModal({ title: '兑换成功', content: msg, showCancel: false, success: () => this.onShow() });
      })
      .catch((err) => {
        wx.hideLoading();
        wx.showToast({ title: (err && err.message) || '兑换失败', icon: 'none' });
      });
  },
  /* 功能菜单：url 跳转 / action 弹层 / 提示 */
  nav(e) {
    const { url, action } = e.currentTarget.dataset;
    if (url) { wx.switchTab({ url }); return; }
    if (action === 'recharge') { this.openRechargeList(); return; }
    if (action === 'consume') { this.openConsumeList(); return; }
    if (action === 'card') { this.openCardDetail(); return; }
    if (action === 'exchange') { this.openExchange(); return; }
    wx.showToast({ title: '功能开发中', icon: 'none' });
  },
  call() {
    wx.makePhoneCall({ phoneNumber: this.data.shop.phone });
  },
  /* 复制微信号 */
  copyWx() {
    const wxNo = this.data.shop.wx || 'your_wechat_id';
    wx.setClipboardData({
      data: wxNo,
      success: () => wx.showToast({ title: '微信号已复制', icon: 'success' })
    });
  },
  goMap() {
    mapUtil.openStoreMap(this.data.shop);
  }
});

/* 格式化优惠券：状态中文、类型描述、券码只显示后四位 */
function fmtCoupon(c) {
  const statusMap = { UNCLAIMED: '已分享', AVAILABLE: '可用', USED: '已使用', EXPIRED: '已过期' };
  const isCard = c.type === 'CARD' || c.grantTimes > 0;
  let typeText = '';
  if (isCard) {
    typeText = '次卡券 · 赠送 ' + Math.max(c.grantTimes || 0, 1) + ' 次';
  } else if (c.type === 'DISCOUNT') {
    typeText = '折扣券 · ' + (c.discountValue / 10) + '折';
  } else if (c.type === 'CASH') {
    typeText = '立减券 · 减 ' + (c.discountValue / 100) + ' 元';
  } else {
    typeText = (c.threshold > 0 ? '满减券 · 满' + (c.threshold / 100) + '元减' + (c.discountValue / 100) + '元' : '满减券 · 减' + (c.discountValue / 100) + '元');
  }
  // 使用范围文案：仅限次卡充值 / 仅限普通消费
  if (c.scope === 'RECHARGE') {
    typeText += ' · 仅次卡充值';
  } else if (c.scope === 'SPOT') {
    typeText += ' · 仅普通消费';
  }
  const code = c.code || '';
  const codeMasked = code.length > 4 ? (code.slice(0, code.length - 4).replace(/./g, '*') + code.slice(-4)) : code;
  return Object.assign({}, c, {
    statusText: statusMap[c.status] || c.status,
    typeText,
    codeMasked
  });
}