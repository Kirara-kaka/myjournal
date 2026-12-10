# 进度 · 0.1.0 调试试用

- 已实现：首页按月分组与单标签筛选；新建、补写日期、本机草稿、多标签、只读详情和编辑；标签重命名／移除；二级月历；固定浅深色和可选系统取色；保留每篇原日期的阅读用 Markdown 导出。
- 已验证：JDK 21、Gradle 9.4.1、AGP 9.2.0、Android SDK 37.1／Build Tools 36.0.0、Material 3 1.5.0、Compose UI 1.13.0。AGP 发出 37.1 超出验证上限的警告，但本次构建通过，保留警告，不绕过依赖元数据检查。
- `assembleDebug` 通过，调试 APK 经 apksigner 核验。 `testDebugUnitTest` 通过 5 项：保存后重新读取、多标签、修改草稿不覆盖原文、导出保留日期、损坏文件不当空库处理。
- `updateDebugScreenshotTest` 在 Linux 主机通过，使用实际 Compose 源码生成 4 张 Layoutlib 截图（浅色手机首页、深色宽屏首页、浅色编辑、深色回顾），截图基线一并纳入版本控制；另跑 validateDebugScreenshotTest，4 项通过。没有运行 Android 模拟器。
- 真机待验：安装启动、键盘弹出/返回、保存后强停重开、日记和修改草稿继续编辑、系统动态取色、文件选择器与 Markdown 落盘。不要将目前的调试包当作唯一日记存储。
- 无账号、云同步、导入、搜索或对外网络请求。工作分支 work/v1；GitHub 授权已验证；main 仅初始化开发约束，首版项目从 work/v1 审阅，不合并到 main。
