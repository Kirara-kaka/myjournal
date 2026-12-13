# MyJournal · 构建与发布

先合并本流程的 PR，设置好 GitHub 的保护，再开始做正式发版。不用新建正式签名：继续用已经为 0.5.5 签名的那把钥匙。

## 一次设置

1. 保护 `main`：走 PR 合并，要求 **Verify Android app** 通过，禁止直接推送和强推。审核 workflow、Gradle 与 `tools/ci` 的改动；有独立审核人时启用代码所有者审核。禁止移动和删除 `v*` Tag。若限制创建主体，网页发版需要允许受保护的发布工作流使用 GitHub Actions 自带令牌创建；若规则不允许，不会绕过规则。手动推 Tag 的权限只给发布负责人。可在仓库设置启用不可变 Release。
2. 设置仓库 **变量** `PRODUCTION_VERSION_FLOOR`（不是密码）。填写确认过的最高正式安装包 versionCode；已知 0.5.5 的是 17，若已有更高的正式安装包则以实际为准。以后流水线也会读取已发布 APK Release 的 versionCode，拒绝降级、复用版本及尚有其他 APK 草稿的情况。迁入历史 Release 时，先核对 APK 内容，再保留正文里的 `<!-- myjournal-version-code: N -->` 记录；不能猜。
3. **先确认本地加密备份能打开**，并核对本地钥匙、现装正式包与 `tools/ci/production-cert.sha256` 的公开证书指纹相同。在 **Settings → Environments** 创建 `production`，仅允许分支 `main`（不加任何 Tag 规则），启用必需审核人，禁用管理员绕过保护。只有一个审核人时，不要同时开启「禁止发起人审批」，否则自己发起的任务无人能批。
4. 只在 **production 环境**内添加 `PRODUCTION_KEYSTORE_BASE64` 和 `PRODUCTION_KEYSTORE_PASSWORD`。它们对应本地 PKCS#12 和密码，别贴到聊天、日志或仓库。公钥别名为 `myjournal`；给旧 APK 签名的证书指纹已固定在仓库。确认保护和新配置无误后，在仓库级 Secrets 删除旧的 `MYJOURNAL_KEYSTORE_BASE64` / `MYJOURNAL_KEYSTORE_PASSWORD`，最后仅在 production 环境设置变量 `PRODUCTION_SIGNING_READY=true`。**删除旧仓库级 Secrets 之前，不要认为正式钥匙已经隔离。**
5. 可选：为并装试用版创建一把**不同**的 PKCS#12，别名 `myjournal-preview`。在 `preview-signing` 环境仅允许本仓库受信任的 `work/*` 分支，并配置审核；填 `PREVIEW_KEYSTORE_BASE64`、`PREVIEW_KEYSTORE_PASSWORD` 和公开变量 `PREVIEW_CERT_SHA256`（64 位小写十六进制）。不要用正式钥匙。旧 `com.myjournal.preview` 若用的是临时签名，第一次不能覆盖它；不要为了安装而卸载任何存有重要草稿或日记的 App。

## 每次开发

- 工作分支和发往 main 的 PR 自动跑单测、Compose/Layoutlib 截图比对和无签名 Release 编译；合并后 main 再跑同一套验证。首页日期等测试用固定日期和虚构数据。
- 真机试用：Actions → **Android preview**，选择 `work/…` 分支并勾选上传。勾选表示同意把这次 APK 放入公开仓库的 Actions 产物；不勾则只构建验证、不签名、不上传。通过试用环境审批后下载 `MyJournal-preview-…`。试用 App 名叫「日记试用」，包名 `com.myjournal.preview`，以后用独立固定签名与独立递增 versionCode 覆盖试用；正式安装和数据不变。

## 每次正式发版

1. 在代码里更新 Gradle 的 `versionName` 和递增的 `versionCode`。先合并，等该提交在 main 的 **Android CI** 成功。打开 Actions → **Prepare Android Release** → **Run workflow**，分支选 **main**，输入版本（如 `v0.6.1`），勾选 **Create the tag from this verified main commit if missing**。审批和验签通过后，工作流才会在创建草稿前补建 Tag。同名 Tag 指向其他提交时不会移动。也支持手动推 Tag；重跑已存在的 Tag 时，取消勾选并输入它。重试整条流程，而不是只重试下游步骤。
2. 只接受 main 历史中该精确提交的成功 push 检查。正式工作流从默认分支控制；Tag 信号不提供 APK，不碰密钥。无密钥的 build 编译候选，核对 APK 真实包名、版本和已发版本代码。
3. 在 **production** 查看此次审批对应的 Tag 和提交再批准。另一个隔离的 runner 校验候选 SHA-256，用受审查的 main 签名脚本和固定证书，只打签名不执行候选分支的构建脚本。已签 APK 不上传到公开 Actions；只由受保护任务创建 Release **草稿**和 `SHA256SUMS.txt`。它不会自动点 Publish，也不会替换既有 Release。
4. 首次发布前，用旧正式包与候选包做一次覆盖安装，核对真实签名与版本、测试日记、已有标签、新建/编辑草稿、外观都还在。启用发布流程的第一次签名仍需用户同意。最终由仓库负责人检查草稿、填写更新说明并点 **Publish**，用户从 **Releases → Assets** 下载 APK。
5. 同包名 `com.myjournal`、同证书、更高 versionCode 才是这里的正常升级路径。碰到签名不符先保留旧 App，不要卸载。正式数据当前在 app 私有 `journal-v1.json`（schema 1）；本改动不迁移数据，也没有新增导入。Markdown 只供阅读，并非可恢复备份；更早不同签名的版本必须先有可核验的数据迁移方案。
