/**
 * 微信支付封装（会员充值）
 *
 * 对接 Spring Boot 后台：
 *   POST /api/pay/unifiedorder  -> 创建订单，演示环境返回 demo=true
 *   POST /api/pay/simulate      -> 演示环境模拟微信支付成功（真实环境由微信异步通知 /api/pay/notify 完成）
 *   POST /api/pay/notify        -> 微信异步通知（后台处理，幂等）
 *
 * 金额单位为「分」。recharge(amount, times) 中 amount 传「元」，发送给后台换算成「分」。
 */

const store = require('./store.js');

/** 统一下单：创建订单，返回 { orderNo, demo, payment? } */
function unifiedOrder(payload) {
  return store.callApi({
    path: '/api/pay/unifiedorder',
    method: 'POST',
    data: payload
  });
}

/** 演示环境：模拟微信支付成功，通知后台落库 */
function simulatePaid(orderNo) {
  return store.callApi({
    path: '/api/pay/simulate',
    method: 'POST',
    data: { orderNo: orderNo }
  });
}

/** 真实微信支付收银台 */
function requestWxPay(payment) {
  return new Promise((resolve, reject) => {
    wx.requestPayment({
      timeStamp: String(payment.timeStamp),
      nonceStr: payment.nonceStr,
      package: payment.package,
      signType: payment.signType || 'MD5',
      paySign: payment.paySign,
      success: () => resolve({ ok: true }),
      fail: (err) => reject(err)
    });
  });
}

/**
 * 发起充值
 * @param {number} amount 充值金额（元，原价）
 * @param {number} times  充值次数
 * @param {number} [productId] 次卡套餐 id（后台 /api/card-products）
 * @param {string} [couponCode] 优惠券券码（可选，支付时直接抵扣）
 * @returns {Promise<{orderNo, demo, free?, discountAmount?, payAmount?}>}
 */
function recharge(amount, times, productId, couponCode) {
  const payload = {
    amount: amount * 100,
    times: times,
    cardName: times + '次卡'
  };
  if (productId) payload.cardProductId = productId;
  if (couponCode) payload.couponCode = couponCode;
  return unifiedOrder(payload).then((data) => {
    if (data.free) {
      // 优惠券全额抵扣 → 后台已直接免单发卡并核销券
      return data;
    }
    if (data.simulated) {
      // 演示：后台已直接模拟支付成功（落库发卡），无需调微信
      return data;
    }
    if (data.demo) {
      // 演示：模拟支付成功 -> 通知后台落库
      return new Promise((resolve, reject) => {
        setTimeout(() => {
          simulatePaid(data.orderNo)
            .then(() => resolve(data))
            .catch(reject);
        }, 900);
      });
    }
    // 真实：调起微信支付，成功后由微信异步通知后台
    return requestWxPay(data.payment).then(() => data);
  });
}

/**
 * 现场消费：按金额支付（不发次卡），支持优惠券（仅限普通消费/无限制）
 * @param {number} amount 金额（元）
 * @param {string} [couponCode] 优惠券券码（可选，支付时直接抵扣）
 * @returns {Promise<{orderNo, demo, free?, discountAmount?, payAmount?}>}
 */
function spotPay(amount, couponCode) {
  const payload = { amount: Math.round(amount * 100) };
  if (couponCode) payload.couponCode = couponCode;
  return store.callApi({
    path: '/api/pay/spot',
    method: 'POST',
    data: payload
  }).then((data) => {
    if (data.free) return data;
    if (data.simulated) return data;          // 演示：后台已直接模拟支付成功（落库记账）
    if (data.demo) {
      return new Promise((resolve, reject) => {
        setTimeout(() => {
          simulatePaid(data.orderNo).then(() => resolve(data)).catch(reject);
        }, 900);
      });
    }
    return requestWxPay(data.payment).then(() => data);
  });
}

module.exports = { recharge, spotPay, unifiedOrder, simulatePaid, requestWxPay };
