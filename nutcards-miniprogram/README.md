# 示例品牌会员小程序

按品牌「示例品牌」改造的 C 端会员小程序，与 `nutcards-backend`（Spring Boot + MySQL）联调。
登录、次卡状态、充值支付、优惠券全部走后端；后端不可达时回退本地存储演示。

## 三 Tab 结构
- **首页**：banner（全屏 aspectFill、顶部留白无文字）+ 用户头像/优惠券 + 会员卡 + 消费区（**次卡消费/现场消费**各占一半）+ 底部「本周鱼讯」banner
- **订单**：消费记录列表（会员充值 / 用户扫描）
- **我的**：个人信息、卡片、优惠券（领取/列表）、充值记录/卡片管理弹层、门店信息

## 消费
- **次卡消费**：点击确认后调后端核销（openid→userId → `PUT /api/cards/{userId}` op=reduce），成功后刷新 banner 剩余次数
- **现场消费**：底部弹层输入金额 → `POST /api/pay/spot` 按金额支付（演示模式自动 simulate），支付成功**不计次卡次数**，后台记 SPOT 流水

## 本周鱼讯
- 首页最下方蓝色渐变 banner（与会员卡同色），**仅显示「本周鱼讯」四个字**
- 点击打开详情弹层，完整长文本（支持 emoji 与换行，`white-space: pre-wrap`）
- 详情底部「历史鱼讯」按钮 → 历史弹层，`scroll-view` 上滑到底（`bindscrolltolower`）自动分页加载更早内容（`GET /api/fish-notices?page=&size=10`，倒序，每次 10 条）
- 管理端在后台「本周鱼讯」区块推送（标题 + 长文本，仅管理员）

## 运行方式
1. 安装 [微信开发者工具](https://developers.weixin.qq.com/miniprogram/dev/devtools/download.html)
2. 导入项目 → 选择本目录 `nutcards-miniprogram`（AppID 选「测试号」）
3. 先启动后端：`cd nutcards-backend && java -jar target/nutcards-admin-1.0.0.jar --server.port=8080`
4. 开发者工具 → 详情 → 本地设置 → 勾选「**不校验合法域名**」，编译预览

## 后端对接配置（utils/store.js 顶部）
```js
const API = {
  BASE_URL: 'http://localhost:8080',  // Spring Boot 后台地址
  USE_BACKEND: true,
  DEMO_OPENID: 'oX001'                // 演示：固定登录种子用户(示例用户A/有卡)；真实多用户置 null
};
```
- `DEMO_OPENID` 非空时登录直接以该 openid 调 `/api/auth/wxlogin`，方便演示有卡/无卡两种 banner；
  置 `null` 后走 `wx.login` 的真实 code（后端 demo 模式下 code 即 openid）。

## 首页布局
- 顶部 banner 图片**无品牌文字**（不显示「示例品牌」/地址），图片整体**下移、上方留白**，保持全屏宽
- 首页不放置登录按钮：未登录时资料卡/会员卡仅提示「去「我的」登录」，点击跳转「我的」页
- 登录入口收敛到「我的」页顶部头像区

## 登录（微信一键登录，入口在「我的」页）
- 「我的」页顶部头像区点击即触发登录（demo 模式自动用种子 openid，无需输入）；未登录显示「未登录/点击登录」，登录后显示头像+昵称+等级徽章
- 登录后调 `POST /api/auth/wxlogin`（code + 昵称 + 头像），后端自动注册/登录并返回 **JWT**，前端存本地，后续请求带 `Authorization: Bearer <token>`
- 登录弹层已从「我的」页移除（仅保留头像区入口）

## 次卡 banner（对后端）
登录后调 `GET /api/cards/status/openid/{openid}`：
- 有次卡 → 「卡名 + 剩余 N 次 + 充值」
- 无次卡 → 「暂无次卡 + 点击购买次卡」
- 后端不可达 → 回退本地卡（`utils/store.js` 的 `myCard`）

## 充值面板（次卡套餐来自后端）
- 首页/我的页充值面板的次数包（5/10/20/30 次等）由后台「次卡套餐」配置，小程序拉取 `GET /api/card-products?status=ACTIVE`（无需登录）实时展示；后端不可达时回退本地默认 packs
- 选择套餐后调支付，下单携带 `cardProductId`（对应后台套餐 id）
- **套餐自带优惠**：后台可为套餐配置优惠金额（默认 10 次减 2 元、20 次减 4 元），套餐卡片显示「-¥优惠」，实付=原价-优惠；**有优惠的套餐不可叠加优惠券**（前端锁定券选择并提示，后端兜底拒绝）
- **优惠券抵扣**：打开充值面板自动加载我的可用券（立减/满减/折扣，仅「无限制/仅限次卡充值」范围的券，自动过滤已过期与不满足门槛的券），选中后显示「划线原价 + 实付价 + 已优惠」；下单携带 `couponCode`。券金额 ≥ 订单金额时后台免单（`free=true`）直接发卡并核销券，前端提示「优惠券全额抵扣」
- **优惠券使用范围**：后台发放/编辑券时可设范围——无限制 / 仅限次卡充值 / 仅限普通消费；次卡充值只能用「无限制/仅限次卡充值」的券，现场消费只能用「无限制/仅限普通消费」的券
- **现场消费用券**：首页「现场消费」弹层输入金额后可选择「无限制/仅限普通消费」的券抵扣，显示实付与已优惠，免单时提示「优惠券全额抵扣」

## 「我的」页功能菜单
- 消费记录：跳转 `pages/order/order`（本地 wx.records 记录）
- 充值记录：弹层显示，调后端 `GET /api/recharge-orders/mine`（按创建时间倒序，含订单号/卡名/次数/金额/状态）
- 卡片管理：弹层显示从后端拉取的次卡状态（`/api/cards/status/openid/{openid}`）：卡名 + 大字剩余次数 + 已用/总数 + 有效期 + 状态
- **卡券兑换**：输入管理端推送的券码/兑换码，调 `POST /api/exchange`——匹配优惠券券码则领取优惠券；匹配次卡套餐兑换码则兑换发卡
- 「投诉建议」已移除

## 微信支付（充值）
`utils/pay.js` 对接后台：
1. `POST /api/pay/unifiedorder`（带 JWT，`{times, amount(分), cardName, cardProductId?, couponCode?}`）→ 返回 `{orderNo, demo, payment?, discountAmount?, payAmount?, free?}`；`free=true` 表示券全额抵扣免单（无需支付）
2. **演示模式**（`demo=true`，后台未配置商户号时）：模拟支付成功后调 `POST /api/pay/simulate` 通知后台落库（订单置 PAID + 发卡 + 写流水），首页刷新 banner 次数
3. **真实模式**（后台配置 `WX_MCH_ID/WX_MCH_KEY/WX_NOTIFY_URL` 且 `WX_DEMO=false`）：返回微信支付 5 参数，`wx.requestPayment` 调起收银台，支付结果由微信异步通知后台 `/api/pay/notify`（幂等）

## 优惠券
「我的」页优惠券行点击打开弹层：
- 我的券（AVAILABLE/USED）
- 可领取通用券（UNCLAIMED），点「领取」调 `POST /api/coupons/claim`

## 目录结构
```
nutcards-miniprogram/
├── app.js / app.json / app.wxss      全局逻辑、3 Tab 注册、蓝色主题(#005BE6)
├── utils/store.js                    数据层（登录/JWT/次卡状态/优惠券/本地回退）
├── utils/pay.js                      支付封装（统一下单 + 模拟支付）
├── assets/banner.jpg                 示例品牌 Logo
└── pages/index|order|mine            首页 / 订单 / 我的
```

> 说明：`server/wxpay-server.js` 为早期零依赖 Node 支付示例，现已由 Spring Boot 的 `/api/pay/*` 取代，可忽略。
