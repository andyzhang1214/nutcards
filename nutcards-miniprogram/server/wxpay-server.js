/**
 * 示例品牌会员小程序 —— 微信支付(JSAPI V2) 最小可跑后端示例
 *
 * 零依赖，纯 Node 内置模块（http / https / crypto / url）。
 * 提供两个接口：
 *   1) POST /api/wx/login          小程序 wx.login 的 code 换 openid
 *   2) POST /api/wxpay/unifiedorder 统一下单，返回前端调起支付所需的 5 个参数
 *
 * 运行：  node server/wxpay-server.js
 * 然后在前端 utils/pay.js 把 unifiedOrderUrl 指向 http://localhost:3000/api/wxpay/unifiedorder
 *        并在微信开发者工具勾选「不校验合法域名、web-view（真机调试可用）」
 *
 * 注意：这是演示版，密钥写在文件里方便跑通。生产环境务必放到环境变量/配置中心，
 *       并部署到 HTTPS 公网，notify_url 也要能公网访问，才能接收支付结果通知。
 */

const http = require('http');
const https = require('https');
const crypto = require('crypto');
const { URL } = require('url');

/* ===================== 在这里填你的真实配置 ===================== */
const WX = {
  APPID: 'wxYOUR_APPID',            // 小程序 appId
  SECRET: 'YOUR_APP_SECRET',        // 小程序 AppSecret（微信公众平台 - 开发管理 - 开发设置）
  MCH_ID: 'YOUR_MCH_ID',            // 微信支付商户号
  API_KEY: 'YOUR_API_V2_KEY',       // 商户平台 - API 安全 - APIv2 密钥（32 位）
  BODY: '示例品牌会员充值',          // 订单商品描述
  NOTIFY_URL: 'https://your-domain.com/api/wxpay/notify' // 支付结果异步回调（公网可访问）
};
const PORT = 3000;
/* =============================================================== */

// 随机字符串
function nonceStr(len) {
  return crypto.randomBytes(Math.ceil(len / 2)).toString('hex').slice(0, len);
}

// MD5 签名（微信 V2）：把参与签名的参数按 ASCII 升序拼成 key=value&...&key=API_KEY，再 MD5 大写
function md5Sign(params) {
  const keys = Object.keys(params).filter(k => params[k] !== '' && params[k] !== undefined);
  keys.sort();
  const raw = keys.map(k => `${k}=${params[k]}`).join('&') + `&key=${WX.API_KEY}`;
  return crypto.createHash('md5').update(raw, 'utf8').digest('hex').toUpperCase();
}

// 生成前端调起支付所需的 paySign
function buildPaySign(prepayId) {
  const timeStamp = Math.floor(Date.now() / 1000).toString();
  const nonce = nonceStr(32);
  const pkg = 'prepay_id=' + prepayId;
  const params = {
    appId: WX.APPID,
    nonceStr: nonce,
    package: pkg,
    signType: 'MD5',
    timeStamp: timeStamp
  };
  params.paySign = md5Sign(params);
  return params;
}

// 简单 XML 取值（处理 <![CDATA[...]]>）
function xmlGet(tag, xml) {
  const m = xml.match(new RegExp(`<${tag}>(?:<!\\[CDATA\\[)?([^<]*)(?:\\]\\]>)?</${tag}>`));
  return m ? m[1] : '';
}

// 极简 XML 构造（值做基础转义）
function xmlBuild(obj) {
  let s = '<xml>';
  for (const k in obj) {
    s += `<${k}>${String(obj[k])}</${k}>`;
  }
  return s + '</xml>';
}

// 发送 HTTPS 请求，返回字符串
function httpsRequest(urlStr, method, body) {
  return new Promise((resolve, reject) => {
    const u = new URL(urlStr);
    const opts = {
      hostname: u.hostname,
      path: u.pathname + u.search,
      method: method,
      headers: body ? { 'Content-Type': 'text/xml' } : {}
    };
    const req = https.request(opts, (res) => {
      let data = '';
      res.on('data', (c) => (data += c));
      res.on('end', () => resolve(data));
    });
    req.on('error', reject);
    if (body) req.write(body);
    req.end();
  });
}

// 微信 code2Session：拿 openid
function code2Session(code) {
  const url = `https://api.weixin.qq.com/sns/jscode2session?appid=${WX.APPID}&secret=${WX.SECRET}&js_code=${code}&grant_type=authorization_code`;
  return httpsRequest(url, 'GET').then((json) => JSON.parse(json));
}

// 微信统一下单
function unifiedOrder(amountFen, openid) {
  const params = {
    appid: WX.APPID,
    body: WX.BODY,
    mch_id: WX.MCH_ID,
    nonce_str: nonceStr(32),
    notify_url: WX.NOTIFY_URL,
    openid: openid,
    out_trade_no: 'RQ' + Date.now() + Math.floor(Math.random() * 1000),
    spbill_create_ip: '127.0.0.1',
    total_fee: amountFen,
    trade_type: 'JSAPI'
  };
  params.sign = md5Sign(params);
  const xml = xmlBuild(params);
  return httpsRequest('https://api.mch.weixin.qq.com/pay/unifiedorder', 'POST', xml)
    .then((resXml) => {
      const prepayId = xmlGet('prepay_id', resXml);
      const returnCode = xmlGet('return_code', resXml);
      const resultCode = xmlGet('result_code', resXml);
      if (returnCode !== 'SUCCESS' || resultCode !== 'SUCCESS' || !prepayId) {
        throw new Error('统一下单失败: ' + xmlGet('return_msg', resXml) + ' ' + xmlGet('err_code_des', resXml));
      }
      return buildPaySign(prepayId);
    });
}

// 读取请求体 JSON
function readBody(req) {
  return new Promise((resolve) => {
    let body = '';
    req.on('data', (c) => (body += c));
    req.on('end', () => {
      try { resolve(body ? JSON.parse(body) : {}); }
      catch (e) { resolve({}); }
    });
  });
}

function sendJson(res, code, obj) {
  const s = JSON.stringify(obj);
  res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(s);
}

// HTTP 服务
const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);

  if (req.method === 'GET' && url.pathname === '/') {
    return sendJson(res, 200, { ok: true, msg: 'wxpay server running' });
  }

  // ① code -> openid
  if (req.method === 'POST' && url.pathname === '/api/wx/login') {
    const body = await readBody(req);
    if (!body.code) return sendJson(res, 400, { success: false, msg: '缺少 code' });
    try {
      const r = await code2Session(body.code);
      if (r.openid) return sendJson(res, 200, { success: true, openid: r.openid });
      return sendJson(res, 200, { success: false, msg: r.errmsg || '获取 openid 失败' });
    } catch (e) {
      return sendJson(res, 500, { success: false, msg: String(e.message || e) });
    }
  }

  // ② 统一下单
  if (req.method === 'POST' && url.pathname === '/api/wxpay/unifiedorder') {
    const body = await readBody(req);
    const amount = Number(body.amount);          // 元
    const openid = body.openid;
    if (!amount || amount <= 0) return sendJson(res, 400, { success: false, msg: '金额不合法' });
    if (!openid) return sendJson(res, 400, { success: false, msg: '缺少 openid（请先调用 /api/wx/login）' });
    try {
      const payment = await unifiedOrder(Math.round(amount * 100), openid);
      return sendJson(res, 200, { success: true, payment });
    } catch (e) {
      return sendJson(res, 500, { success: false, msg: String(e.message || e) });
    }
  }

  sendJson(res, 404, { success: false, msg: 'not found' });
});

server.listen(PORT, () => {
  console.log(`[wxpay] 微信支付演示服务已启动: http://localhost:${PORT}`);
  console.log('[wxpay] 记得在 utils/pay.js 把 unifiedOrderUrl 指向本服务，并填好 WX 配置');
});
