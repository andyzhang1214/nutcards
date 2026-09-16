# NutCards · 会员次卡小程序 + 管理后台

微信小程序（C 端会员卡/优惠券/鱼讯/赏金） + Spring Boot 3.3 管理后台（B 端核销/发卡/统计）。

## 目录结构

```
nutcards/
├── nutcards-miniprogram/    微信小程序（原生，无框架依赖）
│   ├── utils/store.js       数据层：登录、次卡、优惠券、鱼讯、赏金的 API 封装
│   ├── utils/pay.js         微信支付封装（充值 / 现场消费）
│   ├── utils/map.js         腾讯位置服务：门店地址 -> 坐标 -> 打开地图
│   ├── pages/               index（首页）/ order（订单）/ mine（我的）
│   └── server/wxpay-server.js  独立的微信支付最小示例服务（可选，非主链路）
│
├── nutcards-backend/        Spring Boot 3.3.5 + JDK 21 + MySQL + Flyway
│   ├── src/main/java/com/nutcards/admin/    controller / service / repository / entity / config
│   ├── src/main/resources/db/migration/     Flyway 迁移脚本 V1~V23（自动建表）
│   ├── src/main/resources/templates/        admin.html（后台）、share.html（分享页）
│   ├── Dockerfile / docker-compose.yml      自托管部署
│   └── pom.xml
│
├── 上线配置清单.md           上线核对表（模板）
└── 腾讯云部署指南.md         云托管 / 轻量服务器两种部署方案
```

---

## ⚠️ 运行前必须提供的配置

**这份代码是脱敏后的版本，直接跑不起来。** 所有真实密钥、账号、域名都被替换成了 `REPLACE_WITH_XXX` / `YOUR_XXX` 占位符。你需要先准备下面这些东西：

### 一、微信小程序端

| 需要提供 | 用途 | 去哪里拿 | 填到哪里 |
|---|---|---|---|
| **小程序 AppID** | 小程序身份标识，登录、支付都依赖它 | 微信公众平台 → 开发管理 → 开发设置 | `nutcards-miniprogram/project.config.json` 的 `appid` |
| **小程序 AppSecret** | 后端用 code 换 openid | 同上（**只能看一次，务必保存**） | 后端环境变量 `WX_SECRET`（**不要写进代码**） |
| **后端服务域名** | 小程序请求后台 | 云托管默认域名 / 自备已备案域名 | `nutcards-miniprogram/utils/store.js` 的 `PROD.BASE_URL` |
| **云托管环境 ID** | `wx.cloud.callContainer` 内网通道 | 云托管控制台 → 服务 → 顶部环境 ID | `store.js` 的 `CLOUD_ENV` |
| **云托管服务名** | `X-WX-SERVICE` 请求头必填 | 云托管控制台 → 服务列表 | `store.js` 的 `CLOUD_SERVICE_NAME` |
| **腾讯位置服务 Key** | 门店地址解析成坐标、「我的」页打开地图 | https://lbs.qq.com 申请 WebService API | `store.js` 的 `PROD.TENCENT_MAP_KEY` |

> 小程序 AppID 必须与云托管服务**归属同一个微信账号**，否则 `callContainer` 会失败。

### 二、后端（Spring Boot）

后端全部走环境变量，见 `nutcards-backend/src/main/resources/application.yml` 中的 `${...}` 占位符。

| 环境变量 | 用途 | 必填 | 备注 |
|---|---|---|---|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL 地址 | ✅ | 默认 `localhost:3306/nutcards` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号密码 | ✅ | 默认 `root/root`，**生产必须改** |
| `JWT_SECRET` | 登录令牌签名密钥 | ✅ | 至少 32 位随机串，定好后不要改（改了会踢掉所有登录态） |
| `ADMIN_USER` / `ADMIN_PASSWORD` | 后台管理账号密码 | ✅ | 默认 `admin/admin123`，**生产必须改** |
| `WX_APPID` / `WX_SECRET` | 微信登录 | ✅ | 不填则走 demo 模式（code 直接当 openid） |
| `WX_DEMO` | 是否 demo 登录 | ⭕ | 生产必须 `false` |
| `APP_CORS_ORIGINS` | 允许跨域的后台域名 | ✅ | 不配会 403 |
| `SPRING_PROFILES_ACTIVE` | `dev` 或 `prod` | ⭕ | `dev` 用内存 H2 库，无需 MySQL |
| `WX_MCH_ID` / `WX_MCH_KEY` / `WX_NOTIFY_URL` | 微信支付 | ⭕ | 未开通时支付接口返回"开发中" |

**数据库**：只需建一个空库，表结构由 Flyway 自动迁移（V1~V23），不用手动导 SQL。

```sql
CREATE DATABASE nutcards DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

### 三、微信支付（可选）

需要**企业主体小程序 + 微信支付商户号**，并准备：商户号 `MCH_ID`、APIv2 密钥（32 位）、可公网访问的支付回调地址。
没有也能跑：支付相关接口会返回"微信支付功能开发中"。

---

## 快速开始

### 后端 · 本地开发（免装 MySQL）

`dev` profile 使用内存数据库 H2 + 种子数据，`wx.demo=true`，不需要任何配置即可启动：

```bash
cd nutcards-backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
# 或指定 JDK 21：export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

启动后：
- 后台管理页 <http://localhost:8080/admin.html>（`admin` / `admin123`）
- H2 控制台 <http://localhost:8080/h2-console>

### 后端 · Docker 自托管

```bash
cd nutcards-backend
cp docker-compose.yml docker-compose.override.yml
# 编辑 override 文件，填 DB_PASSWORD / ADMIN_PASSWORD / JWT_SECRET
docker compose up -d
```

### 小程序

1. 用微信开发者工具打开 `nutcards-miniprogram` 目录
2. 填好上文"小程序端"的 5 项配置
3. 本地调试可把 `store.js` 的 `USE_CLOUD` 改成 `false`，走 `BASE_URL` 公网请求
4. 编译 → 真机预览 → 上传 → 提交审核

详细部署步骤见 [腾讯云部署指南.md](腾讯云部署指南.md)，上线核对见 [上线配置清单.md](上线配置清单.md)。

---

## 关于脱敏

本仓库中的以下信息**已被替换为占位符**，原始值只存在于你自己的云控制台与密码管理器：

- 小程序 AppID / AppSecret
- 数据库地址、账号、密码
- JWT 签名密钥、后台管理员密码
- 云托管环境 ID、服务名、后端域名
- 腾讯位置服务 Key
- 门店名称、地址、联系电话、微信号
- 种子数据中的真实人名与上传图片

> 如果你曾经把真实密钥提交进过任何仓库，请**先在微信公众平台重置 AppSecret、在数据库改密码、轮换 JWT 密钥**，再部署。
