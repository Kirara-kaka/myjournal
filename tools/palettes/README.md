# 预设色板
以官方 [Material Color Utilities](https://github.com/material-foundation/material-color-utilities) TypeScript 0.4.0 为准，使用该版本默认色彩规范，标准对比度 0，同一批种子分别生成浅色和深色。彩色用 SchemeTonalSpot，黑白灰用 SchemeMonochrome。文件 JournalPresets.kt 由生成器产出，Android 构建与运行时不需要 Node 或 NPM。

在本目录用 Node.js 24 执行：
```sh
npm ci --ignore-scripts
npm run generate
```

兼容加载器只修正 0.4.0 包内漏掉的 .js 扩展名，不改算法。生成时校验正文、摘要、标签与按钮代表性前景／背景对；不足 4.5:1 会失败。运行时的壁纸色由 Android 提供，不走此生成器。
