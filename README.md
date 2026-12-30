# Muse TV

让 Muse（AI 助手）通过语音指令操作安卓电视的控制 APK。装到电视上、配对、开齐权限后，用户动嘴，Muse 在本地处理：打开应用、按键、读屏、截图、装应用、放源文件到指定位置、跳设置页。

- 包名：`com.feige.musetv`，监听端口 `18099`
- 鉴权：请求头 `X-Pair-Code: <电视上显示的配对码>`，错码拒绝（403）
- 界面：苹果风格白底、大字、圆角卡，配对码和权限状态一目了然

## 接口

| 接口 | 作用 |
|---|---|
| `/ping` | 连通测试 |
| `/status` | 型号 / 安卓版本 / 无障碍状态 |
| `/perms` | 权限状态 |
| `/apps` | 已装应用列表 |
| `/launch?pkg=` | 打开应用 |
| `/key?name=back\|home\|recents` | 返回 / 主页 / 最近 |
| `/dpad?dir=up\|down\|left\|right\|center` | 方向键 |
| `/tap?x=&y=` / `/swipe?x1=&y1=&x2=&y2=&ms=` | 点击 / 滑动 |
| `/screen` | 读屏文字 |
| `/screenshot` | 截图（JPEG） |
| `/volume?dir=up\|down\|mute` | 音量 |
| `/put?path=/sdcard/Download/x.m3u` | POST 写文件到指定路径 |
| `/install-url?url=<apk地址>` | 下载 APK 并打开系统安装器（电视上确认） |
| `/settings?name=accessibility\|install\|files\|apps` | 跳设置页 |

## 权限（一次开齐）

1. 无障碍服务「Muse TV 控制」——按键 / 手势 / 截图 / 读屏
2. 允许安装应用
3. 全部文件访问

Android 限制：应用自身无法静默开启以上权限。两种开法：

- 电视上按界面提示手动开（一次即可）；
- 该电视 ADB 已配对时，用户口头授权后，Muse 跑 `grant-perms.sh <adb地址>` 直接开齐（保留原有无障碍服务，不覆盖）。这条路绕开无线调试配对的麻烦。

装应用时系统仍会弹一次确认，普通应用无法静默安装。

## 远程（不在同一局域网）

走 Tailscale（免费）：

- **经路由器**：家里路由器在尾网时，Muse 经路由器 SSH 隧道转发到电视局域网 IP:18099：
  `remote.sh router <路由器TailscaleIP> <电视局域网IP> <配对码文件> <接口>`
- **电视直连**：电视装 Tailscale App 登录同一尾网，拿到 100.x 地址：
  `remote.sh direct <电视TailscaleIP> <配对码文件> <接口>`

隧道只在发指令时临时开；配对码是唯一凭证。远程使用需要两端都有网络；同局域网本地控制不依赖外网通道。

## 构建

JDK 17 + Android SDK build-tools（aapt2 / d8 / apksigner），源码在 `src/com/feige/musetv/`，资源在 `res/`。图标 `res/drawable/ic_launcher.png` 与横幅 `banner.png` 为二进制资源，未随源码快照上传，构建时自行放入。

## 状态

已在索尼安卓电视（Android 12）实测：配对、权限、按键、读屏、截图、开应用、写源文件、远程隧道全通。欢迎一起完善：更多电视品牌兼容、安卓 6 等老系统、手机端扫描配对、本地模型离线模式。
