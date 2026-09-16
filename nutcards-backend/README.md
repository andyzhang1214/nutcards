# 示例品牌 · 会员卡后台管理系统（Spring Boot 3.3 + JDK 21 + MySQL）

C 端会员小程序的完整后端：微信登录（JWT）、次卡管理、微信支付（统一下单 + 异步通知落库）、优惠券、多门店、统计报表、审计日志、Excel 导出，内置轻量后台管理页。

## 技术栈
- **JDK 21**（必须用 JDK 21 运行；JDK 25 下 Lombok 与 javac 内部 API 不兼容会报 `TypeTag.UNKNOWN`）
- Spring Boot 3.3.5 / Spring Data JPA（Hibernate 6）
- **MySQL 8+（生产）**，Flyway 管理表结构与种子数据
- H2（`dev` profile 回退，零依赖本地跑通）
- Lombok / JJWT / Apache POI / Thymeleaf

## 运行（生产 = MySQL）
### 方式一：本地 MySQL
```bash
# 1. 建库（字符集必须 utf8mb4）
mysql -u root -p -e "CREATE DATABASE nutcards CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
# 2. 用 JDK 21 编译打包
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
mvn -q package -DskipTests
# 3. 启动（默认连 localhost:3306/nutcards，账号 root/root，可用环境变量覆盖）
java -jar target/nutcards-admin-1.0.0.jar --server.port=8080
#    如需自定义连接：DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD
```
首次启动 Flyway 会自动建表（`V1__init_schema.sql`）并写入种子（`V2__seed_data.sql`）。

### 方式二：Docker 起 MySQL
```bash
docker compose up -d   # 启动 MySQL 8.4（root/root，库名 nutcards）
```

### 方式三：本地开发（无 MySQL）
```bash
java -jar target/nutcards-admin-1.0.0.jar --spring.profiles.active=dev --server.port=8080
# H2 内存库 + data.sql 种子，H2 控制台 http://localhost:8080/h2-console
```

> 端口说明：若运行环境注入 `SERVER_PORT` / `SERVER__PORT` 等环境变量，Spring 会优先采用，用命令行 `--server.port=8080` 覆盖。

## 配置文件
| 文件 | 说明 |
|------|------|
| `application.yml` | MySQL 生产配置（ddl-auto=none，Flyway 负责建表） |
| `application-dev.yml` | H2 开发回退（Hibernate 自动建表 + data.sql） |
| `db/migration/V1__init_schema.sql` | 表结构（users / store / member_card / recharge_order / consume_record / coupon / audit_log） |
| `db/migration/V2__seed_data.sql` | 种子：3 用户（Andy=oX001 有卡、小李=oX002 无卡、路亚老王）、1 门店、2 优惠券 |

## 关键业务配置（application.yml 环境变量）
```yaml
wx:
  appid: ${WX_APPID:wx_demo_appid}   # 演示模式：code 直接当 openid；配真实 appid 后走 jscode2session
  secret: ${WX_SECRET:demo_secret}
  mch-id: ${WX_MCH_ID:}              # 商户号，配置后启用真实微信支付
  mch-key: ${WX_MCH_KEY:}
  notify-url: ${WX_NOTIFY_URL:}      # 支付回调地址（公网可达）
  demo: ${WX_DEMO:true}              # true=模拟支付（前端调 /api/pay/simulate）
admin:
  username: ${ADMIN_USER:admin}
  password: ${ADMIN_PASSWORD:admin123}
  jwt-secret: ${JWT_SECRET:...}      # 生产务必改
  jwt-expiration: 86400000
```

## 数据模型
| 实体 | 说明 |
|------|------|
| User | 用户（openid、昵称、头像、手机、等级、门店） |
| MemberCard | 会员次卡（总次数/已用/剩余、价格、有效期、状态、门店） |
| RechargeOrder | 充值/售出订单（订单号唯一、微信流水号、支付状态、支付时间；含优惠券 id/名称、优惠金额、实付金额） |
| ConsumeRecord | 消费流水（充值/核销、操作后剩余、金额、门店） |
| Store | 门店（多门店支持） |
| Coupon | 优惠券（券码唯一、立减/满减/折扣、门槛、领取人、状态） |
| AuditLog | 审计日志（操作人、动作、对象、详情） |
| FishNotice | 本周鱼讯（标题 + 长文本正文，支持 emoji/换行，按创建时间倒序） |

## REST API
统一返回：`{ "code": 0, "message": "ok", "data": ... }`；管理端接口需 `Authorization: Bearer <JWT>`。

### 鉴权 `/api/auth`（公开）
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/wxlogin` | 小程序登录 `{code, nickname?, avatar?}` → 返回 `{token, openid, user}`，自动注册 |
| POST | `/api/auth/admin/login` | 管理端登录 `{username, password}` → 返回 `{token, username}` |

### 次卡 `/api/cards`
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/cards/status/openid/{openid}` | 次卡状态（公开，供小程序 banner） |
| GET | `/api/cards/status/{userId}` | 按用户 id 查询 |
| PUT | `/api/cards/{userId}` | 增减次卡 `{op:add\|reduce, times, amount?, cardName?, storeId?}`（需登录） |

### 次卡套餐 `/api/card-products`（读公开，写需登录）
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/card-products?status=ACTIVE` | 套餐列表（小程序充值面板用，无需登录） |
| GET | `/api/card-products/{id}` | 单个套餐 |
| POST | `/api/card-products` | 新建套餐 `{name, times, price(分), validDays?}`（validDays=有效期天数，0/空=永久） |
| PUT | `/api/card-products/{id}` | 编辑名称/次数/价格/兑换码/有效期天数/状态 |
| DELETE | `/api/card-products/{id}` | 删除套餐 |

### 支付 `/api/pay`
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/pay/unifiedorder` | 统一下单（需登录）→ `{orderNo, demo?, payment?}`；可带 `couponCode` 直接抵扣：校验归属/状态/有效期后按类型计算优惠（CASH/FULL_REDUCTION 立减、DISCOUNT 折扣），返回 `{discountAmount, payAmount}`；券全额抵扣（实付 0）时返回 `free=true` 免单并发卡核销券 |
| POST | `/api/pay/spot` | 现场消费下单（需登录，`{amount(分)}`，按金额支付**不发次卡**，支付成功记 SPOT 流水） |
| POST | `/api/pay/notify` | 微信异步通知（公开，幂等，验签） |
| POST | `/api/pay/simulate` | 演示环境模拟支付成功（需登录） |

### 充值订单 `/api/recharge-orders`
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/recharge-orders/mine` | 当前登录用户的充值订单（按创建时间倒序，需登录） |

### 本周鱼讯 `/api/fish-notices`
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/fish-notices/latest` | 最新一条鱼讯（公开，首页 banner 用） |
| GET | `/api/fish-notices?page=&size=` | 历史鱼讯分页（公开，倒序，小程序上滑加载更多） |
| POST | `/api/fish-notices` | 管理端推送 `{title, content}`（长文本支持 emoji/换行，仅 ADMIN） |

### 卡券兑换 `/api/exchange`
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/exchange` | 兑换 `{code}`（需登录）：匹配优惠券券码 → 领取；匹配次卡套餐兑换码 → 兑换发卡 |

### 分享 `/api/share`（仅后台管理）
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/share/generate-image` | 生成黑金卡片 JPG 存到 `share-images/`（{type,id}），写 IMAGE 发送记录（需 ADMIN） |
| POST | `/api/share/record-link` | 记录「复制链接」分享行为，写 LINK 发送记录（需 ADMIN） |
| GET | `/api/share/records` | 发送记录列表（倒序，需登录） |
| 静态 | `/share-images/**` | 生成的卡片图片（无需登录，浏览器/微信直接访问） |

### 优惠券 `/api/coupons`
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/coupons/mine` | 我的券 + 可领取券（需登录） |
| POST | `/api/coupons/claim` | 领取 `{code}`（需登录） |
| POST | `/api/coupons` | 管理员发放 `{name, type, threshold, discountValue, validDays?, storeId?}`；type = `CASH` 立减(无门槛) / `FULL_REDUCTION` 满减 / `DISCOUNT` 折扣 |
| PUT | `/api/coupons/{id}` | 管理员编辑名称/类型/门槛/金额/有效期（validDays 留空保持当前） |
| GET | `/api/coupons` | 优惠券列表（可选 storeId） |

### 分享页（公开 H5，供「分享到微信对话」）
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/share/card/{id}` | 次卡分享卡片（手机端样式） |
| GET | `/share/coupon/{id}` | 优惠券分享卡片 |

### 用户 / 门店 / 统计 / 审计 / 导出（需登录）
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/users?keyword=&storeId=&page=&size=` | 用户分页列表 |
| GET/POST/DELETE | `/api/users` `/api/users/{id}` | 用户增删查 |
| GET/POST/PUT/DELETE | `/api/stores` `/api/stores/{id}` | 门店 CRUD |
| GET | `/api/stats/summary?storeId=` | 总览（售出订单、销售额、售出次数、核销人次） |
| GET | `/api/stats/sales?range=day\|week\|month\|year&storeId=` | 售出统计（订单数/次数/金额） |
| GET | `/api/stats/flow?range=...&storeId=` | 核销流水统计 |
| GET | `/api/audit?page=&size=` | 审计日志分页 |
| GET | `/api/export/users` | 导出会员 xlsx |
| GET | `/api/export/stats?range=month` | 导出营收统计 xlsx |

### 后台管理页
浏览器打开 `http://localhost:8080/` 即进入轻量管理台（登录后）：
- 经营概览 + ECharts 营收图
- **次卡套餐**：新建/编辑（名称、次数、价格、**兑换码**、启停）/删除/分享
- **本周鱼讯**：推送长文本公告（支持 emoji/换行）到小程序首页 banner，含历史列表
- 会员用户发卡/核销
- **优惠券**：发放/编辑（名称、金额、门槛）/分享
- 审计日志

「分享」会弹出分享面板：卡片预览 + **复制链接** + **复制文案**，复制后粘贴到微信对话即可；对方打开链接（`/share/card/{id}`、`/share/coupon/{id}`）看到精美卡片。

## 小程序联调
`nutcards-miniprogram/utils/store.js`：
```js
const API = {
  BASE_URL: 'http://localhost:8080',
  DEMO_OPENID: 'oX001'   // 演示：固定登录种子用户(有卡)；真实多用户置 null，用 wx.login 的 code
};
```
- 登录走 `/api/auth/wxlogin`（JWT 存入本地），banner 调 `/api/cards/status/openid/{openid}` 显示「剩余 N 次」或「点击购买次卡」
- 充值调 `/api/pay/unifiedorder`（演示模式自动 `/api/pay/simulate` 落库）
- 我的页展示优惠券（领取/列表）
- 微信开发者工具需勾选「详情 → 本地设置 → 不校验合法域名」

## 已实现优化清单
1. ✅ 数据库切换 MySQL + Flyway 迁移
2. ✅ 微信登录后端 + JWT 鉴权（管理接口保护，banner/套餐读取公开）
3. ✅ 支付统一下单 + 异步通知落库（幂等，交易流水号去重）
4. ✅ 优惠券模块（满减/折扣、领取、发放、**编辑**）
5. ✅ 多门店（用户/次卡/流水/统计按门店筛选）
6. ✅ 分页查询（用户列表 Pageable + Specification）
7. ✅ 审计日志（登录、发卡、核销、发券、支付、套餐操作）
8. ✅ Excel 导出（会员、营收统计）
9. ✅ 轻量后台管理页（Thymeleaf + ECharts）
10. ✅ 演示/生产双模式（H2 dev 回退，MySQL 生产）
11. ✅ 次卡套餐管理（新建/编辑/删除，小程序充值面板实时展示）
12. ✅ 优惠券编辑（名称/金额/门槛）
13. ✅ **支付抵扣**：立减/满减/折扣券下单直接抵扣（券全额抵扣免单发卡、支付成功核销券、营收按实付统计）
14. ✅ **分享图片 + 发送记录**：JDK Graphics2D 绘制黑金卡片 JPG 存本地 + share_record 表仅后台查看
13. ✅ 分享到微信对话（H5 分享卡片 + 复制链接/文案）
