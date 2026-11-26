# 此刻天气

Android 笔试作品：搜索地点，查看当前天气，以及未来 7 天和 24 小时预报。界面是简体中文。

数据来自 [Open-Meteo](https://open-meteo.com/)，不需要 API key。温度接口始终按摄氏返回，华氏只在显示时换算，切换单位不会重新请求。

## 运行

用 Android Studio 打开本目录，或在命令行：

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew test assembleDebug
```

`minSdk` 26，`compileSdk` / `targetSdk` 36。调试包是 `app/build/outputs/apk/debug/app-debug.apk`。

Android Studio 自带的运行时是 JDK 25，Gradle 8.9 读不懂这个版本，所以工程用 Gradle 9.2 和 Android Gradle Plugin 8.13。应用代码仍编译到 JVM 17。

## 需求对应

| 要求 | 做法 |
| --- | --- |
| 搜索地点 | 输入防抖 280ms，Open-Meteo Geocoding，`language=zh` |
| 当前天气 | 温度、体感、天气现象 |
| 首页 | 当前天气，以及未来 7 天的天气状况 |
| 天气资讯 | 点中某一天，从底部拉起资讯层，展示那天的说明、降水、风、紫外线、日出日落。今天额外列出此刻的湿度、风、气压和云量。下滑、点外面或返回键收起 |
| 预报 | 未来 24 小时（含温度折线）和 7 天 |
| 加载与错误 | 首次加载骨架；失败整卡加重新尝试；刷新失败时保留上一份数据并提示 |
| 定位 | 同时申请粗略和精确位置。网络定位没有结果时改问 GPS，再用系统上次记下的位置。拒绝、超时、没有定位源都是页面上的说明，不当成接口失败 |

## 结构

```
app/src/main/java/com/takehome/weather
├── domain          纯 Kotlin：地点规则、天气代码、单位换算、折线
├── data            Retrofit、预报映射、Geocoder、SharedPreferences
├── ui              ViewModel、StateFlow、Compose 页面
├── MainActivity.kt
└── WeatherApplication.kt
```

页面只有一个 Activity。天气资讯是首页上的底部弹层，不是第二个页面。`WeatherApplication` 手动组装 OkHttp、两个 Retrofit（地理编码和预报的域名不同）和 ViewModel 工厂。没有 Hilt、Room、Navigation、Fragment，也没有 Google Play 定位服务。

## 状态

- 请求在 `WeatherApi`：地点搜索和预报各一个方法。`WeatherRepository` 调这两个方法，转成 `Place` 和 `Forecast`。
- ViewModel 是同一条路：`onAction` 先改 `WeatherUiState`，再让 Repository 请求，最后把结果写回状态。搜索会先等 280ms，新的输入取消上一轮。
- 城市、温度单位、最近 6 条记录存在 `SharedPreferences`。这三项要在进程起来时同步读出来，DataStore 的首次读取是异步的，这里用不上。
- 摄氏是唯一缓存。17.2°C 显示为 17°，换成华氏是 63°（按 17.2 换算后再取整，不是把 17 再换算）。

## 错误怎么分

| 情况 | 表现 |
| --- | --- |
| 搜索失败 | 留在搜索列表里，可以重试，不影响已经显示的城市 |
| 预报第一次失败 | 整张状态卡，可以重试 |
| 已有数据时刷新失败 | 保留画面，上面加一句「更新失败」 |
| 拒绝定位 | 「定位权限被拒绝，可以改用搜索」 |
| 协程取消 | 继续抛出，不会被记成失败 |

## 取舍

功能停在搜索、当前天气、预报和失败状态。下面每条都是少做一件事的理由。

- **Action、Repository、Api 三条直线。** 界面只发 `WeatherAction`。ViewModel 改状态并调用 `WeatherRepository`，仓库再调用 `WeatherApi`。搜索和预报都是这一条，没有单独的数据流。
- **一份界面状态。** `WeatherUiState` 用 StateFlow 推给 Compose。没有再加 UseCase：搜索、预报、逆地理各自只是一次仓库调用。
- **定位提示留在页面上。** 拒绝、超时只属于这一次点击，进程重启不用恢复，所以没有写进 `WeatherUiState`。
- **资讯是底部弹层。** 首页继续留着当前天气和未来几天。点中某一天才拉起那天的详情，收起后还是原来的首页。没有第二个 Activity。
- **Compose，而不是 XML。** 页面是一份随状态变化的文档，列表、折线和空态用声明式写更直接。弹层用 `ModalBottomSheet`，没有使用 Compose `Dialog`。
- **平台 Geocoder，而不是第二个网络逆地理服务。** 「我的位置」先拿到经纬度，再用系统 Geocoder 填城市名。失败时名称是「当前位置」，天气仍然按坐标加载。网络定位没有回调时改问 GPS，再用系统上次记下的位置。模拟器上经常没有网络定位后端，只问网络定位会一直超时。
- **台湾地名。** Open-Meteo / GeoNames 对「台北」「台中」经常没有结果，「高雄」会先命中四川。完全相符时改查英文名，失败再退回原词。台湾结果的副标题固定为「台湾」，因为行政字段有时会返回 `臺灣省 or 台灣省`。
- **「今天」按预报时区。** 用接口返回的观测日期，不用手机本地日期。
- **折线和小时列共用一次横向滚动。** 每个小时 72dp，折线两端各收半列，第一个点对准第一列的中心。
- **没有地图、账号、推送、后台刷新。** 笔试范围停在搜索、当前天气、预报和失败状态。

## 测试

`app/src/test` 覆盖地点别名与去重、预报映射、温度和风向、折线高低，以及 ViewModel（空白不搜索、选择城市、预报失败后重试、切换单位不重新请求）。仓库用假实现，主调度器换成测试调度器。

手动可以再看这些：

1. 点「台北」，应出现台湾的台北，而不是空结果。
2. 搜索「上海」，第一条是上海 / 中国。
3. 搜索「高雄」，应是高雄市 / 台湾，而不是四川。
4. 切到华氏后划掉进程，重新打开单位还在，并且不会为了换单位再打一次预报接口。
5. 飞行模式下打开已保存的城市，看到失败和重试；恢复网络后重试成功。
6. 拒绝定位权限时，出现那句拒绝说明，搜索仍可用。
