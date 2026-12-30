### 动态迷彩

动态迷彩完全由枪包提供：**data 声明，assets 编写 GLSL 片段**。

目录结构：

```
tacz/<枪包>/
├── data/<namespace>/camo/<name>.json     # 声明：名称 / 着色器位置 / 强度 / 自发光 / 参数
└── assets/<namespace>/camo/<name>.glsl   # 着色器片段（默认位置）
```

声明示例 `data/mypack/camo/violet.json`：

```json
{
  "name": "mypack.camo.violet",
  "shader": "mypack:camo/styles",
  "strength": 0.92,
  "emissive": 0.30,
  "params": [
    [0.95, 1.0, 0.0, 0.0]
  ]
}
```

| 字段 | 可选 | 说明 |
| --- | --- | --- |
| `name` | 是 | 显示名：语言键（放在枪包 `assets/<namespace>/lang/` 下）或纯文本；缺省为 `<namespace>:<name>` |
| `shader` | 是 | 片段位置，推荐写 `"<namespace>:camo/<name>"`（相对 assets 的路径，`.glsl` 可省略）；纯相对路径则相对 `assets/<namespace>/camo/`；缺省 = 与 data 同名的 `.glsl` |
| `strength` | 是 | 混色强度 0~1，默认 1 |
| `emissive` | 是 | 自发光强度 0~1，默认 0；只有迷彩的亮带会发光 |
| `rarity` | 是 | `normal` 白色（默认）、`rare` 蓝色、`epic` 紫色、`legend` 金色。调色列表按稀有度从高到低排列 |
| `projection` | 是 | `uv` 沿用贴图坐标（默认），`model` 使用枪械静止姿态的连续投影 |
| `metallic` | 是 | 金属度，0 为非金属，1 为金属。省略时沿用原材质 |
| `roughness` | 是 | 粗糙度，0 最光滑，1 最粗糙。省略时沿用原材质 |
| `params` | 是 | 最多 3 个 `vec4`，作为 `p0`/`p1`/`p2` 传给片段，不足补 0 |

着色器片段必须定义这个函数：

```glsl
vec4 taczfixesCamo(vec2 uv, float time, vec4 p0, vec4 p1, vec4 p2) {
    // uv    : 默认是贴图坐标，model 模式下是带正负号的模型像素坐标
    // time  : 游戏时间，单位为秒
    // p0..p2: 上面 params 的三个 vec4
    // 返回  : rgb = 迷彩色；a = 混合权重（0 不动，1 完全替换色相；明暗结构仍取原贴图亮度，
    //         蚀刻/凹槽/棱线会保留）
    return vec4(1.0, 0.4, 0.1, 0.8);
}
```

- 片段里**不要**写 `#version`、`main`、`uniform`/`sampler`；需要外部数据用 `params`。
- **顶层函数名必须全局唯一**：所有枪包的迷彩片段会被拼进同一个 `gun_pbr` 程序，
  请给自己定义的辅助函数加上独特前缀（本示例用 `dgs`）；重名会让整个动态迷彩程序编译失败并回退到原版渲染。
- **同一个着色器文件可以被多条声明复用**：模组按片段内容去重、只编译一份，每条声明用自己的 `params` 区分。
  本示例就是用一个 `styles.glsl` 提供六档风格，参数约定为：
  `p0 = (速度倍率, 风格编号, 相位偏移秒, 未用)`。

六档风格速查（风格编号 = `p0.y`）：

| 编号 | 名称 | 速度倍率 | 强度 | 自发光 |
| --- | --- | --- | --- | --- |
| 1 | 流动暗紫 | 0.95 | 0.92 | 0.30 |
| 2 | 流动彩虹 | 0.90 | 0.95 | 0.18 |
| 3 | 流动冰霜 | 0.85 | 0.90 | 0.27 |
| 4 | 暗物质 | 0.90 | 0.97 | 0.33 |
| 5 | 星云 | 1.00 | 0.96 | 0.33 |
| 6 | 星座尽头 | 1.25 | 0.97 | 0.32 |

### 连续投影、材质和动作联动

把本示例枪包放入游戏实例的 `tacz` 目录，加载后在调色列表中选择金色的「鎏金星轨」。对应文件为 [涂装声明](data/taczfixes_camo_demo/camo/orrery.json) 和 [GLSL 片段](assets/taczfixes_camo_demo/camo/orrery.glsl)。

`"projection": "model"` 让同一枪械模型的各个部件共享静止姿态的坐标。图案可以跨过机匣、弹匣等部件的 UV 接缝，换弹时弹匣上的图案会随弹匣移动。`uv.x` 沿枪身纵向，`uv.y` 沿高度方向，单位是模型像素（16 像素为一格）。侧向坐标也会少量投影到两个轴上，给顶面和端面保留细节。独立的配件模型等缺少投影数据时沿用贴图 UV。

JSON 中的 `metallic` 和 `roughness` 分别给两个 GLSL 变量设置初值。可在 `taczfixesCamo` 中按像素改写其中任意一个。值域为 0～1，负值表示继承原材质。两项均按返回值的 alpha 乘 `strength` 与原材质混合，影响本模组的 PBR 光照和 SSR。

```glsl
// 大部分区域保留原来的金属度，让发光线条更光滑。
if (line > 0.5) taczfixesMetallic = 0.95;
taczfixesRoughness = mix(0.58, 0.12, line);
```

片段可直接读取 `taczfixesEvents`。下表中的脉冲均为 `float`，触发时从 1 线性衰减到 0，再次触发时重新从 1 开始。时间按每秒 20 刻计算。

| 字段 | 含义 | 「鎏金星轨」的表现 |
| --- | --- | --- |
| `taczfixesEvents.kill` | 击杀脉冲，32 刻 | 向外扩散的金环 |
| `taczfixesEvents.streak` | 同一把枪的连杀数，首杀为 1，相邻击杀间隔最多 80 刻，超时归零 | 每次击杀点亮一颗星，最多五颗 |
| `taczfixesEvents.fire` | 开火脉冲，6 刻 | 星核闪亮 |
| `taczfixesEvents.reload` | 换弹脉冲，42 刻，取消换弹时清零 | 光带沿枪身扫过 |
| `taczfixesEvents.inspect` | 检视脉冲，70 刻 | 刻度盘旋转并掠过高光 |

主副手分别记录动作。击杀与连杀记录随枪械同步，稀有度只控制列表排序和显示颜色。

### 渲染说明

- `styles.glsl` 中的六款迷彩使用默认 `uv` 模式，图案按单个方块面定标。
- 迷彩选择保存在物品数据中，随枪械同步。
- 开启加速渲染（AR）时，带迷彩的枪自动走原版渲染路径，不参与加速合批；瞄具的镜筒/分划渲染阶段不参与迷彩上色（开镜时镜内保持干净）。
