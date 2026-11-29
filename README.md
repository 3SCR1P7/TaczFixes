# TaCZ Fixes

[Timeless and Classics Zero](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero) 的附属模组。
- 在 TaCZ 1.2.0 的基础上添加机制，并加入大量面向枪包作者的数据驱动功能；也有不少功能开箱即用。

## 版本

| 分支 | Minecraft | 加载器 | 模组版本 | 对应 TaCZ |
| --- | --- | --- | --- | --- |
| `taczfixes` | 1.20.1 | Forge 47.4+ | 3.1.1+ | tacz-forge 1.20.1 1.2.0 |
| `taczfixes-1.21.1` | 1.21.1 | NeoForge 21.1+ | 3.1.1+ | tacz-neoforge 1.21.1 1.2.0 |

客户端与服务端需要安装相同版本的 TaCZ Fixes（网络协议版本 `3`），单机/客户端安装即可使用全部功能。

## 依赖

必需：

- Timeless and Classics Zero 1.2.0

可选（缺失时对应功能自动降级，不会崩溃）：

- **Cloth Config** 11.x —— 提供游戏内配置界面
- **ApricityUI** 1.3.1 —— 枪包自定义 HTML HUD

## 功能

### 改装与配件

- 自定义配件槽位：数据驱动，枪包可自由定义槽位、黑白名单、适配器
- 虚拟配件：不占背包、不消耗物品的配件安装方式
- 改装点数系统：安装消耗点数、剩余点数显示、超支拒绝
- 改装方案：保存、加载、导入和导出改装码
- 改装配色、改装界面搜索与分页、视野缩放、槽位尺寸、位置微调
- 更多配件属性：弹匣容量、有效射程、摩擦力、重力、拉栓时间等

### 枪械机制

- 四肢伤害倍率、爬行碰撞箱修复
- 后坐力倍率、散布倍率与连射散布惩罚、跳跃散布
- 跳弹、子弹穿透玻璃、动态结构子弹碰撞
- 枪械耐久、铁砧附魔兼容、枪械等级与击杀经验
- 自定义开火模式、连射惩罚
- 开火阻挡、水下阻止射击
- 工程台自动合成
- 枪械附魔系统

### 视觉与镜头

- PBR 反射、泛光、自发光、附魔光效
- 开火动态光照
- 瞄具无级变倍、开镜景深、开镜打断疾跑、屏息
- 压制效果：受弹时模糊、暗角、色散
- 动态准星、枪械移动滚转与旋转惯性、枪口余烟

### 音效

- 开火噪音：长时间听到开火声音导致听力受损
- 听力受损的滤波、耳鸣效果
- 声音隔绝机制：降低受到噪音的音效，也降低音量

### 双持

- 双持手枪：副手独立开火、装填、切换开火模式、近战、举盾
- 单臂瞄准、第三人称持枪动画
- 副手弹药 HUD、热量条

### 耐力与爬行

- 瞄准耐力与体力系统：屏息、开镜呼吸摇晃
- ParCool 联动：滑铲、爬行消耗与 HUD 整合
- 爬行姿势兼容：Parcool 爬行能被 tacz 状态机识别

### 配件动画

- 配件独立 Lua 动画状态机（`example/grip_emx_bipod` 为两脚架完整示例）

### HUD

- 枪包自定义 HTML HUD（ApricityUI）
- HTML HUD 可读取枪械 Lua 逻辑机脚本发布的自定义参数
- 副手枪械 HUD、耐力条、瞄准耐力条

### 枪包管理

- 枪包列表管理、排序、版本校验与不兼容提示
- CurseForge 内搜索、下载、更新枪包，启动时自动检查更新并显示红点
- 旧格式枪包自动转换、补全 `gunpack.meta.json`
- 手持枪械、配件数据编辑

### 联动

- Create
- Accelerated Rendering
- LesRaisins Tactical Equipements
- Iron's Spellbooks
- ProjectE
- ParCool
- TouhouLittleMaid
- YesSteveModel
- Embeddium
- TaCZ: Arcana
- Gunsmith Lib

## 按键

| 默认按键 | 功能 |
| --- | --- |
| `Alt + S` | 打开配置界面（需 Cloth Config） |
| `Alt + G` | 枪包管理 |
| `Alt + D` | 编辑手持枪械/配件数据 |
| `B` | 切换瞄具 |
| `Left Ctrl` | 屏息 |
| `X` | 双持单臂瞄准（开镜时只举当前手） |
| `Y` | 切换副手开火模式 |

## 指令

| 指令 | 权限等级 | 说明 |
| --- | --- | --- |
| `/taczfixes compat` | 0 | 列出与 TaCZ Fixes 有联动的模组是否安装及其版本 |

## 配置

配置位于 `config/taczfixes/*.toml`，按模块分为 21 个文件。
配置文件中有中文注释，修改后重新加载资源或重启生效；服务端配置会同步到客户端。
按 Alt+S 也可以打开游戏内配置文件。

## 数据目录

- `taczfixes_cache/`：枪械/配件 data 覆写、改装方案、CurseForge 搜索缓存与安装记录
- `apricity/taczfixes/<namespace>/hud/*.html`：由模组从枪包自动同步，**请勿手动修改**
- `tacz/`：枪包放置目录（zip 或文件夹）

## 枪包作者

详见 [example/readme.md](example/readme.md)。

## 构建

需要 JDK 17；依赖需要放在 `repo/` 下，此处不提供。可在build.gradle下看到模组名。

```bash
./gradlew build --offline
```

产物位于 `build/libs/taczfixes-<version>.jar`。

## 许可

MIT License · 作者 Ssscript
