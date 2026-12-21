<p align="center">
  <img src="docs/logo.png" width="96" height="96" alt="MoneyDing Logo" />
</p>

<h1 align="center">MoneyDing</h1>

<p align="center">
  <strong>纯离线、零联网权限的 Android 自动记账与反冲动预算工具</strong><br/>
  自动监听银行与电子钱包通知 · 动态每日可用额度 · 反冲动省钱罐
</p>

<p align="center">
  <em>本项目采用 AI Vibe Coding 方式开发（人工提出需求、设计与实机测试 + AI 辅助编写代码）</em>
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="#核心功能">核心功能</a> ·
  <a href="#隐私承诺">隐私承诺</a> ·
  <a href="#手机首次安装配置">安装指南</a> ·
  <a href="PRIVACY.md">隐私政策</a> ·
  <a href="#从源码编译">源码编译</a>
</p>

---

## 核心功能

- **自动通知记账（无 App 数量与次数限制）**
  - 原生适配马来西亚 **Touch 'n Go eWallet (TNG)** 与 **Maybank (MAE / M2U)**，并支持按需开启 CIMB、Public Bank、GXBank、Grab。
  - 自动过滤 OTP / TAC / Secure2u / 营销广告通知；3 分钟内重复推送自动去重。
  - **充值防重复统计**：识别 Maybank 给 TNG 充值或钱包内部互转为「转账/充值」，不计入真实消费。
- **自学习分类与历史回溯**
  - 内置 12 项中文分类及 120+ 马来西亚高频商户词库。
  - 改过一次商户分类并勾选记忆后，自动同步更新**过去全部同名历史账单**并作用于未来新消费。
- **动态「今日可用额度」与桌面小组件**
  - 设定月度总预算后自动折算今天还能花多少，默认先扣除本月待付房租/固定月费。
  - 自适应深浅色 Android 桌面小组件，支持桌面直看日额度、周/月支出与一键快捷记账。
- **想买清单与反冲动省钱罐**
  - 记录想买商品的优先级、牌子、参考价、实际价、用处与意义。
  - 忍住不买时一键点击「不买了」，参考价自动存入省钱罐余额，下次买真正值得的物品时可抵扣。
- **固定月/年费提醒与周/月消费报告**
  - 支持房租、网费、车险、路税等按月/按年到期前推送提醒，支持一键标记已付入账。
  - 每周自动推送本周消费总结与上周对比、每月 1 号推送上月总结；月预算达 80% / 100% 实时预警。
- **表格迁移与外观定制**
  - 原生支持直接导入 `.xlsx` 与 `.csv` 表格（自动识别多行表头），以及 `.json` 完整本地备份恢复。
  - 支持浅色 / 深色 / 跟随系统，内置 4 套主题（翡翠金融、暖纸焦糖、极简纯黑 OLED、动态取色）。
- **三语切换与后台保活直达**
  - 支持 **English（默认）**、**简体中文**、**Bahasa Melayu**，应用内即时切换。
  - 内置「通知使用权」「电池无限制」与各品牌「自启动」设置一键直达（Xiaomi/HyperOS、Huawei、OPPO、Vivo、Asus）。

## 隐私承诺

本项目在 `AndroidManifest.xml` 中**不申请 `INTERNET` 权限**。所有银行通知解析、账单记录与规则学习均 100% 在手机本地离线完成。详见 [PRIVACY.md](PRIVACY.md)。

## 手机首次安装配置

从 [Releases](https://github.com/stig4534/MoneyDing/releases) 下载最新 `MoneyDing-v*.apk`。

> **马来西亚用户 Play 保护机制提示：**  
> 因系统增强防诈骗保护会拦截侧载的「读取通知」应用（即使无 `INTERNET` 权限）：  
> - **方式 1（手机最快）**：打开 **Google Play 商店 → 右上角头像 → Play 保护机制 → 设置 ⚙️ → 临时关闭扫描** → 装好 MoneyDing 后**立刻重新打开**。  
> - **方式 2（不关扫描）**：电脑运行 `adb install MoneyDing-v*.apk`。

1. 首次打开按应用内引导页操作：选语言（**English / 中文 / Melayu**）→ 开启「通知使用权」（Android 13+ 先在 `应用信息 → 右上角 ⋮ → 允许受限设置` 解锁）→ 将电池策略设为「无限制」。
2. 小米/HyperOS、OPPO、Vivo、华为机型在引导页点 **Autostart / 自启动** 并打开 MoneyDing，同时建议在多任务界面长按锁定卡片。
3. **老版本升级提醒**：`v1.2.0` 起包名已统一为 `com.moneyding.app`；旧版（`< v1.2.0`）请先在 `Settings → Backup` 导出 `.json`，装新版后 `Restore` 恢复，再卸载旧版。

## 从源码编译

```bash
# 运行单元测试并构建 Debug APK
./gradlew testDebugUnitTest assembleDebug

# 使用环境变量签名构建 Release APK
export KEYSTORE_PATH=/path/to/release.jks
export KEYSTORE_PASSWORD=你的密码
export KEY_ALIAS=你的别名
export KEY_PASSWORD=你的密钥密码
./gradlew assembleRelease
```

## 附带工具：TNG PDF 账单转 CSV

```bash
pip install pymupdf
python tools/convert_tng_pdf.py --pdf tng.pdf --out tng_import.csv --owner "你的账户姓名"
```

## 免责与开发说明

- **AI Vibe Coding 声明**：本项目通过 AI 辅助编程（Vibe Coding）完成，最初为个人日常自用，现按原样（AS-IS）开源分享，使用前请自行核对。
- **非官方应用**：MoneyDing 与 Touch 'n Go Digital (TNG)、Maybank 或任何银行/支付机构无任何关联或授权关系。
- **账目核对提醒**：银行或电子钱包更新推送文案可能导致个别记录漏抓或分类偏差，重要金额请以官方银行 App 账单为准，作者不承担任何财务损失责任。

## 开源协议

基于 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 开源。
