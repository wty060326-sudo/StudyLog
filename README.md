# 学迹 · StudyLog

一款基于 **Kotlin + Jetpack Compose + Material 3** 开发的纯本地原生 Android 学习时间记录应用，专注于精准计时、多维统计复盘与高度自定义的美学体验。

## 核心特性

- **横版画作科目卡片**：首页采用上下排列的宽幅画作科目卡片，内置 8 张精选高清封面（二次元、莫奈/梵高油画、浮世绘、山川风景），同时支持从相册上传自定义封面，支持自由新建、编辑、归档与彻底删除科目。
- **双模式精准防漂移计时**：点击任意科目卡片即可选择 **正向计时**、**番茄钟专注**（自定义专注/短休/长休/轮次/自动休息）或 **手动补录**；采用 `SystemClock.elapsedRealtime()` 单调时钟 + Android 前台服务（Foreground Service）+ DataStore 断点恢复，锁屏与切后台均不漂移，通知栏原生跳秒并内嵌暂停/结束快捷控制；计时界面内置精选小众中英文诗词与名言（英文附中文译文，采用开源 **朱雀仿宋** 字体排版，轻触可切换）。
- **多维数据统计与热力图**：支持 **日 / 周 / 月 / 自定义起始日期** 四个统计维度（自动记住用户选定的自定义起始日），包含 2×2 核心指标卡、带每日目标参考线的交互式柱状图、带牵引线直接标注科目名称与时长的环形图、连续打卡天数（Streak）以及近 52 周 GitHub 风格年度学习热力图。
- **每日学习总结长图导出**：在「记录」页支持将任意日期的完成明细一键生成 1080px 精致排版总结图（包含当日累计专注、目标达成圆环、直标科目占比饼状图、每条专注时段与备注及朱雀仿宋诗词页脚），支持预览、免权限保存至系统相册（`Pictures/StudyLog`）及一键分享。
- **壁纸与主题工坊（Theme Studio）**：内置 5 套精选配色主题（星紫幻梦、暗夜极光、暖纸手账、森林清氧、系统动态）与 4 套渐变微光壁纸，支持 **自定义上传相册壁纸**、实时调节壁纸遮罩/模糊度与卡片磨砂通透度、HSV/HEX 自定义主色调，以及 3 种计时表盘样式（环形光晕、极简数字、翻页卡片）。
- **桌面小组件与每日提醒**：内置 Jetpack Glance 桌面小组件实时展示今日进度与连续打卡；支持每日定时学习提醒（含开机恢复与今日达标自动免打扰）。
- **纯本地离线 + 备份导出**：基于 Room (SQLite) + Preferences DataStore 纯本地存储，支持通过系统文件选择器一键导出/导入 JSON 完整备份（支持合并去重或覆盖恢复）及导出 Excel 友好的 UTF-8 BOM CSV 明细表。

## 技术栈

- **语言与界面**：Kotlin 2.1 · Jetpack Compose (Material 3) · Canvas 自绘图表与表盘
- **架构与持久化**：MVVM + UDF · Room 2.7 (KSP) · Preferences DataStore · Coroutines & Flow
- **系统集成**：Foreground Service (`specialUse`) · Jetpack Glance 1.1 AppWidget · AlarmManager
- **兼容范围**：Android 8.0+（`minSdk 26` / `targetSdk 35`）

## 本地构建与测试

```bash
# 运行核心领域单元测试
./gradlew testDebugUnitTest

# 构建可安装的 Debug APK（输出至 app/build/outputs/apk/debug/app-debug.apk）
./gradlew assembleDebug
```

> 也可以直接前往本仓库的 **Releases** 页面下载最新编译好的 APK，覆盖安装升级时会自动保留本地学习记录与设置。
