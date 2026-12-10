# myjournal 开发约束

- UI 与产品行为以 docs/UI-DESIGN.md 为准；已确认决策变动、功能扩大或重要体验取舍先和用户讨论，确认后更新文档。
- Kotlin、Jetpack Compose、AndroidX Material 3 Expressive，优先官方原生组件。修改 UI 前按需阅读 [M3E Skill](https://github.com/mfskys/M3E-Skills) 的 SKILL.md 与相关组件文档，再根据项目依赖版本核对 AndroidX API，不执行第三方安装脚本。
- 单 App 模块，轻量状态与本地存储；不为了假设的未来需求增加层级、模块、网络或账号。
- 不用真实日记做测试。保持纯色填充、无描边、无明显阴影；验证浅色、深色、窄屏与大屏。
- 每次交付写明构建、JVM 验证、无模拟器截图及真机未验证项目；编译通过不等于验收。不要提交 SDK、缓存、机器路径、真实数据、凭据或签名材料。
- 使用工作分支、按阶段提交，维护 docs/UI-DESIGN.md、docs/DEVELOPMENT.md 和 docs/PROGRESS.md。
