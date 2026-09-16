/**
 * 数据层（C 端会员小程序）
 * - 登录走后端 /api/auth/wxlogin，拿到 JWT 与 openid
 * - 次卡状态、优惠券均来自后端；后端不可达时回退本地卡
 */

const K = {
  USER: 'nc_user',
  SHOP: 'nc_shop',
  MYCARD: 'nc_mycard',
  RECORDS: 'nc_records',
  COUPONS: 'nc_coupons',
  TOKEN: 'nc_token',
  SEED: 'nc_c_seeded_v4'
};

/* 默认门店信息：作为兜底，无论 localStorage 是否有数据，getShop() 都能返回完整对象。
 * 修改默认值时也同步修改 saveShop / ensureSeed 中使用 DEFAULT_SHOP 的地方。 */
const DEFAULT_SHOP = {
  name: '示例钓场（请替换为你的门店名）',
  address: '请替换为你的门店地址（填好后由腾讯地图自动解析坐标）',
  phone: '13800000000',   // 联系电话（示例值）
  wx: 'your_wechat_id',       // 微信号（示例值）
  hours: '06:30-22:00',
  status: '营业中',
  banner: '/assets/banner.jpg',
  lat: 31.2304,            // 占位坐标，配置腾讯地图 key 后按 address 自动解析
  lng: 121.4737
};

/* ============================================================
 * 后端配置（Spring Boot 后台地址）
 *
 * 三种环境：
 *   - 本地开发       ：USE_CLOUD=false → 走 wx.request + 本地 BASE_URL
 *   - 体验版/正式版  ：USE_CLOUD=true  → 走 wx.cloud.callContainer 内网通道
 *                                          （**不需要配 request 合法域名、不需要备案域名**）
 *
 * USE_CLOUD=true 的前提：
 *   1) 小程序 AppID 与「微信云托管服务」归属同一个微信账号（必须）
 *   2) 开发者工具基础库 ≥ 2.23.0（当前 libVersion 3.17.1 ✓）
 *   3) CLOUD_ENV 填云托管服务所在「环境 ID」（去 云托管控制台 → 服务 → 顶部环境 ID）
 * ============================================================ */
const PROD = {
  // 仅在 USE_CLOUD=false 本地模式用到；线上走 callContainer 不需要域名
  BASE_URL: 'https://REPLACE_WITH_YOUR_BACKEND_DOMAIN',
  DEMO_OPENID: null,            // 生产环境关闭 demo，走真实微信登录
  TENCENT_MAP_KEY: 'REPLACE_WITH_YOUR_TENCENT_MAP_KEY'
};

// ⚡️ 体验版/正式包：true = 走云托管内网（不必再配 request 合法域名）；false = 走 wx.request 本地
const USE_CLOUD = true;
const CLOUD_ENV = 'REPLACE_WITH_YOUR_CLOUD_ENV_ID';   // 云托管服务所在环境 ID
// 【必填】云托管服务名称——callContainer 的 X-WX-SERVICE 头必须传这个值，否则报 Invalid path
// 在 云托管控制台 → 服务列表 里复制名称
const CLOUD_SERVICE_NAME = 'REPLACE_WITH_YOUR_CLOUD_SERVICE_NAME';

const API = {
  // 始终保留真实的 HTTPS base URL：callContainer 不读它（走云托管内网），但 wx.uploadFile/wx.request 仍可走它
  BASE_URL: PROD.BASE_URL,
  USE_BACKEND: true,
  USE_CLOUD: USE_CLOUD,
  CLOUD_ENV: CLOUD_ENV,
  CLOUD_SERVICE_NAME: CLOUD_SERVICE_NAME,
  // 本地演示：用种子账号 oX001(示例用户A/有卡) 直接登录，方便看到「有次卡」banner。
  // 真实多用户场景请设为 null，此时用 wx.login 的 code 作为 openid。
  DEMO_OPENID: USE_CLOUD ? PROD.DEMO_OPENID : 'oX001',
  // 腾讯位置服务 WebService 密钥（https://lbs.qq.com 申请），用于「我的」页门店地址解析。
  TENCENT_MAP_KEY: PROD.TENCENT_MAP_KEY
};

/* ---------------- token（callApi / authHeader 依赖） ---------------- */
function getToken() {
  return get(K.TOKEN) || '';
}
function setToken(t) {
  set(K.TOKEN, t);
}

/* 暴露给 utils/pay.js：返回带 Authorization 与 content-type 的 header 对象 */
function authHeader(extra) {
  const h = Object.assign({ 'content-type': 'application/json' }, extra || {});
  const t = getToken();
  if (t) h['Authorization'] = 'Bearer ' + t;
  return h;
}

/* ============================================================
 * 统一请求 callApi()
 * 内部按 API.USE_CLOUD 选择 wx.cloud.callContainer（云托管内网）或 wx.request（公网本地）
 * 成功：返回 res.data.data（即后端 wrap 的业务数据），调用方拿到直接 resolve
 * 失败：reject 一个 Error，message 为后端 message 或 HTTP 状态说明
 * opts:
 *   path     路径（不要含 scheme://host），例如 '/api/cards/status/...'
 *   method   'GET' | 'POST' | 'PUT' | 'DELETE'，默认 GET
 *   data     请求体，JSON 可序列化
 *   header   自定义 header（额外，例如 X-Trace-Id）
 *   timeout  超时毫秒
 *   needAuth true 时自动加 'Authorization: Bearer <token>'（默认 true）
 * ============================================================ */
function callApi(opts) {
  const method = (opts.method || 'GET').toUpperCase();
  const path = opts.path;
  const data = opts.data;
  const timeout = opts.timeout;
  const needAuth = opts.needAuth !== false;
  const h = Object.assign({ 'content-type': 'application/json' }, opts.header || {});
  if (needAuth) {
    const t = getToken();
    if (t) h['Authorization'] = 'Bearer ' + t;
  }
  return new Promise((resolve, reject) => {
    const onOk = (res) => {
      const body = res && res.data;
      if (body && body.code === 0) resolve(body.data);
      else reject(new Error((body && body.message) || ('HTTP ' + (res && res.statusCode))));
    };
    const onFail = (err) => reject(new Error(((err && err.errMsg) || (err && err.message) || '请求失败')));

    if (API.USE_CLOUD) {
      // 微信内网通道：免配 request 合法域名、免备案
      // ⚠️ X-WX-SERVICE 是必填头（值为云托管服务名），不传或写错 → 真机体验版报 Invalid path
      const cloudHeader = Object.assign({ 'X-WX-SERVICE': API.CLOUD_SERVICE_NAME }, h);
      wx.cloud.callContainer({
        config: { env: API.CLOUD_ENV },   // 保险：即使全局 init 过也显式传 env
        path: path,                        // 只写路由，以 / 开头，不含域名
        method: method,
        data: data,
        header: cloudHeader,
        timeout: timeout,
        success: onOk,
        fail: onFail
      });
    } else {
      // 本地调试：wx.request + BASE_URL
      wx.request({
        url: API.BASE_URL + path,
        method: method,
        data: data,
        header: h,
        timeout: timeout,
        success: onOk,
        fail: onFail
      });
    }
  });
}

/* ============================================================
 * 公共数据缓存（本地，read-through）
 * 原则：先读本地缓存，命中且未过期直接返回（零网络请求）；
 *       未命中/过期才请求后端（查数据库）；请求失败回退旧缓存；
 *       数据被修改（核销/兑换/登录）后 cacheClear 使缓存失效，下次自动拉新。
 * ============================================================ */
const CACHE_TTL = {
  cardStatus:   5 * 60 * 1000,   // 次卡状态：5 分钟
  cardProducts: 30 * 60 * 1000,  // 次卡套餐：30 分钟
  spotProducts: 30 * 60 * 1000,  // 现场消费商品：30 分钟
  fishLatest:   5 * 60 * 1000,   // 最新鱼讯：5 分钟
  fishPage:     5 * 60 * 1000,   // 鱼讯历史分页：5 分钟
  bountyTasks:  30 * 60 * 1000,  // 赏金任务：30 分钟
  leaderboard:  5 * 60 * 1000    // 赏金排行榜：5 分钟
};

/* 读缓存：allowStale=true 时忽略过期时间（网络失败时兜底） */
function cacheRead(tag, allowStale, ttl) {
  const c = get('nc_cache_' + tag);
  if (!c || !c.t) return undefined;
  if (!allowStale && (Date.now() - c.t) > ttl) return undefined;
  return c.data;
}

/* 失效缓存（数据被修改后调用，下次读取自动拉新） */
function cacheClear(tag) {
  wx.removeStorageSync('nc_cache_' + tag);
}

/* 通用带缓存请求：
 * type     缓存类型（决定 TTL，见 CACHE_TTL）
 * tag      缓存存储 key（可含参数，如 cardStatus_oX001）
 * force    是否强制刷新（跳过缓存直连后端）
 * fetcher  真正请求后端的函数，返回 Promise<业务数据>
 * fallback 请求失败且无旧缓存时的兜底值 */
function cachedFetch(type, tag, force, fetcher, fallback) {
  const ttl = CACHE_TTL[type];
  if (!force) {
    const c = cacheRead(tag, false, ttl);
    if (c !== undefined) return Promise.resolve(c);
  }
  return fetcher().then(
    (data) => {
      set('nc_cache_' + tag, { t: Date.now(), data: data });
      return data;
    },
    () => {
      const stale = cacheRead(tag, true, ttl);
      return Promise.resolve(stale !== undefined ? stale : fallback);
    }
  );
}

/* ---------------- 后端登录 ---------------- */
function login(profile) {
  return new Promise((resolve, reject) => {
    // 真正向后端发起登录请求
    const doLogin = (code, profileData) => {
      const p = profileData || {};
      callApi({
        path: '/api/auth/wxlogin',
        method: 'POST',
        needAuth: false,   // 登录接口本身不带 token
        data: {
          code: code,
          nickname: p.nickname,
          avatar: p.avatar
        }
      }).then((d) => {
        const u = d.user || {};
        const user = {
          id: 'u_' + (u.id || Date.now()),
          openid: d.openid,
          token: d.token,
          name: p.nickname || u.nickname || '微信用户',
          avatar: p.avatar || u.avatar || '',
          phone: u.phone || '',
          level: u.level || '普通会员',
          loggedIn: true
        };
        saveUser(user);
        // 登录成功后旧次卡缓存可能已过期，直接失效下次拉新
        cacheClear('cardStatus_' + d.openid);
        resolve(user);
      }).catch(reject);
    };

    // Demo 模式：直接用 DEMO_OPENID，不上报微信资料
    if (API.DEMO_OPENID) {
      doLogin(API.DEMO_OPENID, profile || {});
      return;
    }

    // 真实微信环境：先尝试取用户资料，再换 code
    const runWithProfile = (profileData) => {
      wx.login({ success: (r) => doLogin(r.code, profileData), fail: reject });
    };

    if (profile && profile.nickname) {
      // 调用方已经传了昵称头像（比如页面手动填写），直接登录
      runWithProfile(profile);
      return;
    }

    // wx.getUserProfile 已废弃（2022.11 起），不再调用，直接以默认信息登录。
    // 用户可在"我的"→"编辑资料"中主动设置昵称和头像。
    runWithProfile({});
  });
}

/* 绑定手机号：真实模式传 {code}（后端换号），demo 模式传 {phone} 直接绑定 */
function bindPhone(payload) {
  return callApi({
    path: '/api/auth/bind-phone',
    method: 'POST',
    data: payload
  }).then((u) => {
    const cur = getUser() || {};
    const user = Object.assign({}, cur, {
      phone: u.phone || cur.phone || '',
      name: cur.name || u.nickname || '微信用户'
    });
    saveUser(user);
    return user;
  });
}

/* 拉取次卡状态（供首页 banner 显示），失败返回 null 由调用方回退本地卡。
 * 缓存 5 分钟；opts.force=true 强制刷新；核销/兑换后自动失效。 */
function fetchCardStatus(openid, opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND || !openid) { resolve(null); return; }
    cachedFetch('cardStatus', 'cardStatus_' + openid, force,
      () => callApi({
        path: '/api/cards/status/openid/' + encodeURIComponent(openid),
        method: 'GET',
        timeout: 4000
      }).then((data) => data || null),
      null
    ).then(resolve);
  });
}

/* 拉取次卡套餐列表（充值面板用，失败返回空数组由调用方回退本地 packs）。
 * 缓存 30 分钟；opts.force=true 强制刷新。 */
function fetchCardProducts(opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve([]); return; }
    cachedFetch('cardProducts', 'cardProducts', force,
      () => callApi({
        path: '/api/card-products?status=ACTIVE',
        method: 'GET',
        timeout: 4000
      }).then((data) => data || []),
      []
    ).then(resolve);
  });
}

/* 拉取我的优惠券 + 可领取券 */
function fetchCoupons() {
  return new Promise((resolve) => {
    if (!getToken()) { resolve({ mine: [], claimable: [] }); return; }
    callApi({
      path: '/api/coupons/mine',
      method: 'GET'
    }).then((data) => resolve(data || { mine: [], claimable: [] }))
      .catch(() => resolve({ mine: [], claimable: [] }));
  });
}

/* 领取优惠券 */
function claimCoupon(code) {
  return new Promise((resolve, reject) => {
    if (!getToken()) { reject(new Error('未登录')); return; }
    callApi({
      path: '/api/coupons/claim',
      method: 'POST',
      data: { code: code }
    }).then(resolve).catch(reject);
  });
}

/* 拉取我的充值记录 */
function fetchRechargeOrders() {
  return new Promise((resolve, reject) => {
    if (!getToken()) { reject(new Error('未登录')); return; }
    callApi({ path: '/api/recharge-orders/mine', method: 'GET' }).then(resolve).catch(reject);
  });
}

/* 拉取我的消费记录（次卡核销 + 现场消费） */
function fetchConsumeRecords() {
  return new Promise((resolve, reject) => {
    if (!getToken()) { reject(new Error('未登录')); return; }
    callApi({ path: '/api/consume-records/mine', method: 'GET' }).then(resolve).catch(reject);
  });
}

/* 现场消费物品列表（公开；只取启用 ACTIVE）。缓存 30 分钟；opts.force=true 强制刷新。 */
function fetchSpotProducts(opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve([]); return; }
    cachedFetch('spotProducts', 'spotProducts', force,
      () => callApi({
        path: '/api/spot-products',
        method: 'GET',
        timeout: 4000
      }).then((list) => (list || []).filter(p => p.status === 'ACTIVE')),
      []
    ).then(resolve);
  });
}

/* 最新一条鱼讯（首页 banner，公开）。缓存 5 分钟；opts.force=true 强制刷新。 */
function fetchFishNoticeLatest(opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve(null); return; }
    cachedFetch('fishLatest', 'fishLatest', force,
      () => callApi({
        path: '/api/fish-notices/latest',
        method: 'GET',
        timeout: 4000
      }).then((data) => data || null),
      null
    ).then(resolve);
  });
}

/* 历史鱼讯分页（公开，倒序；上滑加载更多）。每页独立缓存 5 分钟；opts.force=true 强制刷新。 */
function fetchFishNotices(page, size, opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve([]); return; }
    const p = page || 0;
    const s = size || 10;
    cachedFetch('fishPage', 'fishPage_' + p + '_' + s, force,
      () => callApi({
        path: '/api/fish-notices?page=' + p + '&size=' + s,
        method: 'GET',
        timeout: 4000
      }).then((data) => (data && data.content) || []),
      []
    ).then(resolve);
  });
}

/* 卡券兑换：优惠券券码 / 次卡套餐兑换码（成功后失效当前用户次卡缓存） */
function exchange(code) {
  return new Promise((resolve, reject) => {
    if (!getToken()) { reject(new Error('未登录')); return; }
    callApi({
      path: '/api/exchange',
      method: 'POST',
      data: { code: code }
    }).then((data) => {
      const cur = getUser();
      if (cur && cur.openid) cacheClear('cardStatus_' + cur.openid);
      resolve(data);
    }).catch(reject);
  });
}

/* 赏金任务列表（公开，前台赏金页展示）。缓存 30 分钟；opts.force=true 强制刷新。 */
function fetchBountyTasks(opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve([]); return; }
    cachedFetch('bountyTasks', 'bountyTasks', force,
      () => callApi({
        path: '/api/bounties/tasks',
        method: 'GET',
        timeout: 4000
      }).then((data) => data || []),
      []
    ).then(resolve);
  });
}

/* 我的赏金（需登录，按当前用户返回） */
function fetchMyBounties() {
  return new Promise((resolve, reject) => {
    if (!getToken()) { reject(new Error('未登录')); return; }
    callApi({ path: '/api/user-bounties/me', method: 'GET' }).then(resolve).catch(reject);
  });
}

/* 赏金排行榜（公开，按标签分组、组内按用户累计赏金降序；period: WEEK/MONTH/YEAR/ALL，默认 ALL）。
 * 每个时间范围独立缓存 5 分钟；opts.force=true 强制刷新。 */
function fetchBountyLeaderboard(period, opts) {
  const force = !!(opts && opts.force);
  return new Promise((resolve) => {
    if (!API.USE_BACKEND) { resolve([]); return; }
    const p = period || 'ALL';
    cachedFetch('leaderboard', 'leaderboard_' + p, force,
      () => callApi({
        path: '/api/user-bounties/leaderboard?period=' + encodeURIComponent(p),
        method: 'GET',
        timeout: 4000
      }).then((data) => data || []),
      []
    ).then(resolve);
  });
}

function get(key) {
  return wx.getStorageSync(key);
}
function set(key, val) {
  wx.setStorageSync(key, val);
}
function getList(key) {
  return wx.getStorageSync(key) || [];
}
function setList(key, list) {
  wx.setStorageSync(key, list);
}
function genId() {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
}

/* ---------------- 用户 ---------------- */
function getUser() {
  return get(K.USER) || {};
}
function saveUser(user) {
  set(K.USER, user);
  if (user.token) setToken(user.token);
  return user;
}

/* ---------------- 门店 ---------------- */
function getShop() {
  // 自愈：localStorage 缺失或不完整时，返回内置默认店信息，避免首页/我的页全空白
  const s = get(K.SHOP);
  if (s && s.name && s.banner) return s;
  return Object.assign({}, DEFAULT_SHOP);
}
function saveShop(shop) {
  // 合并默认值：调用方只传部分字段时也能落库为完整对象
  set(K.SHOP, Object.assign({}, DEFAULT_SHOP, shop || {}));
  return shop;
}

/* ---------------- 我的会员卡 ---------------- */
function getMyCard() {
  return get(K.MYCARD) || null;
}
function saveMyCard(card) {
  set(K.MYCARD, card);
  return card;
}

/* ---------------- 消费记录 ---------------- */
function getRecords() {
  return getList(K.RECORDS);
}
function addRecord(r) {
  const list = getRecords();
  r.id = genId();
  list.unshift(r);
  setList(K.RECORDS, list);
  return r;
}

/* ---------------- 优惠券 ---------------- */
function getCoupons() {
  return getList(K.COUPONS);
}
function getCouponCount() {
  return getCoupons().filter((c) => c.status === 'unused').length;
}

/* ---------------- 消费一次（后端核销，成功后失效次卡缓存） ---------------- */
function consumeTimesByBackend(openid, times) {
  if (!getToken()) return Promise.reject(new Error('未登录'));
  // 1. openid -> userId
  return callApi({
    path: '/api/users/openid/' + encodeURIComponent(openid),
    method: 'GET',
    timeout: 4000
  }).then((u) => {
    const userId = u && u.id;
    if (!userId) throw new Error('用户不存在');
    // 2. 后端核销
    return callApi({
      path: '/api/cards/' + userId,
      method: 'PUT',
      data: { op: 'reduce', times: Number(times) || 1 }
    }).then((data) => {
      // 核销后余量已变，失效次卡缓存，下次读取自动拉新
      cacheClear('cardStatus_' + openid);
      return data;
    });
  });
}

/* ---------------- 消费一次（本地回退） ---------------- */
function consumeTimes(times) {
  const card = getMyCard();
  if (!card) return null;
  const t = Number(times) || 1;
  card.used += t;
  card.remain = card.total - card.used;
  saveMyCard(card);
  addRecord({
    type: '用户扫描',
    service: card.service,
    date: formatDate(),
    used: t,
    remain: card.remain
  });
  return card;
}

/* ---------------- 充值写卡（本地回退用） ---------------- */
function rechargeCard(times, amount) {
  const card = getMyCard();
  if (!card) return null;
  card.total = (card.total || 0) + times;
  card.used = card.used || 0;
  card.remain = card.total - card.used;
  saveMyCard(card);
  addRecord({
    type: '会员充值',
    service: card.service,
    date: formatDate(),
    used: 0,
    remain: card.remain,
    amount: amount
  });
  return card;
}

function formatDate() {
  const d = new Date();
  const p = (n) => (n < 10 ? '0' + n : '' + n);
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

/* ---------------- 种子数据 ---------------- */
function ensureSeed() {
  if (get(K.SEED)) return;

  saveShop(DEFAULT_SHOP);

  // 注意：不再写入本地假次卡。未登录 / 无 token 时首页不展示任何次卡信息，避免假数据。
  // 次卡 banner 完全依赖后端 /api/cards/status/openid/{openid}。

  setList(K.RECORDS, [
    { id: genId(), type: '用户扫描', service: '路亚垂钓', date: '2026-01-04 08:27', used: 1, remain: 0 },
    { id: genId(), type: '用户扫描', service: '路亚垂钓', date: '2025-12-20 11:06', used: 1, remain: 1 },
    { id: genId(), type: '用户扫描', service: '路亚垂钓', date: '2025-11-29 07:09', used: 1, remain: 2 }
  ]);

  setList(K.COUPONS, []);

  set(K.SEED, true);
}

/* ---------------- 头像上传 / 修改昵称头像（wx.getUserProfile 已废弃，引导用户主动设置） ---------------- */

/**
 * 头像上传：wx.uploadFile 走公网 HTTPS（云托管会自动配置合法域名）。
 * 返回后端相对 URL（如 /uploads/avatar/u1/xxx.png）。
 */
function uploadAvatar(filePath) {
  return new Promise((resolve, reject) => {
    const token = getToken();
    wx.uploadFile({
      url: API.BASE_URL + '/api/upload/avatar',
      filePath: filePath,
      name: 'file',
      header: { 'Authorization': 'Bearer ' + (token || '') },
      success: (res) => {
        try {
          const body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data;
          if (body && body.code === 0) resolve(body.data);
          else reject(new Error((body && body.message) || ('HTTP ' + res.statusCode)));
        } catch (e) {
          reject(new Error('解析响应失败: ' + (e && e.message)));
        }
      },
      fail: (err) => reject(new Error((err && err.errMsg) || '上传失败'))
    });
  });
}

/**
 * 修改当前登录用户的昵称/头像：PUT /api/users/me。
 * 返回后端 User 实体；成功后同步更新本地缓存与 store 中的 user 对象。
 */
function updateProfile(nickname, avatar) {
  return callApi({
    path: '/api/users/me',
    method: 'PUT',
    data: { nickname: nickname || '', avatar: avatar || '' }
  });
}

module.exports = {
  API,
  getToken,
  setToken,
  authHeader,
  callApi,                // 暴露给 utils/pay.js 使用
  login,
  uploadAvatar,
  updateProfile,
  fetchCardStatus,
  fetchCardProducts,
  fetchCoupons,
  claimCoupon,
  fetchRechargeOrders,
  fetchConsumeRecords,
  fetchSpotProducts,
  fetchFishNoticeLatest,
  fetchFishNotices,
  fetchBountyTasks,
  fetchMyBounties,
  fetchBountyLeaderboard,
  exchange,
  getUser,
  saveUser,
  getShop,
  saveShop,
  getMyCard,
  saveMyCard,
  getRecords,
  addRecord,
  getCoupons,
  getCouponCount,
  consumeTimes,
  consumeTimesByBackend,
  rechargeCard,
  ensureSeed
};
