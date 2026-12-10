# myjournal
轻量、离线的 Android 日记。以正在确认的设计规范为基准，先做好记录、按月回看和可阅读的导出。

- [UI 与操作规范](docs/UI-DESIGN.md)
- [开发计划](docs/DEVELOPMENT.md)
- [验证与进度](docs/PROGRESS.md)
- [开发约束](AGENTS.md)

本地构建需要完整 JDK 21、Android SDK Platform 37.1 和 Build Tools 36.0.0。不需要模拟器即可运行 JVM 单测与截图任务。

```sh
./gradlew assembleDebug testDebugUnitTest
./gradlew updateDebugScreenshotTest
./gradlew validateDebugScreenshotTest
```

无模拟器截图使用固定模拟数据。APK 是开发调试包，不应当作为正式发布包，也不建议录入唯一一份真实日记。

0.2.0 在首页齿轮下集中「外观」与 Markdown 导出。固定配色为预生成色板；复现方式见 [色板生成器](tools/palettes/README.md)。安装或正常覆盖更新无需清数据。
