# MiniDraw 简易画图工具

![MiniDraw 界面截图](docs/screenshot.png)

> 用 Java Swing + Java2D 实现的桌面画图与数学函数可视化工具：15 种绘图工具（含**二维数学函数曲线**与**三维数学曲面**）、递归下降数学表达式编译引擎、三维画家算法与漫反射光照曲面渲染、颜色 / 线宽 / 线型 / 填充 / 字号设置、选择移动与删除、文字、橡皮擦、取色器、网格、撤销 / 重做、清空画布、导出 PNG、复制到剪贴板，以及可扩展的插件机制。纯 JDK 实现，不依赖数据库和网络，适合作为 Java 面向对象课程设计。

> 截图由 `preview.bat` 生成，画布中为示例图形；状态栏显示的颜色 / 粗细是示例最后使用的样式，与程序默认值（黑色、3 px、实线、不填充）不同。

## 功能特性

### 绘图工具（16 种）

| 工具 | 快捷键 | 说明 |
| --- | --- | --- |
| 选择/移动 | `V` | 点击图形选中，拖动移动，`Delete` / `Backspace` 删除，`Esc` 取消选择；双击函数图可编辑公式 |
| 自由画笔 | `P` | 按住左键拖动记录完整轨迹，单击留下一个与线宽一致的圆点 |
| 直线 | `L` | 从按下点画到松开点 |
| 箭头 | `A` | 直线 + 末端箭头，箭头大小随线宽变化 |
| 矩形 | `R` | 以按下点和松开点为对角线画矩形 |
| 圆角矩形 | `U` | 圆角半径固定为 16 px 的矩形 |
| 椭圆 | `O` | 以按下点和松开点为对角线外接矩形画椭圆 |
| 三角形 | `G` | 底边在下、顶点在上的等腰三角形 |
| 菱形 | `D` | 四个顶点分别位于包围盒四边中点 |
| 五角星 | `S` | 包围盒内尖朝上的标准五角星 |
| **二维函数** | `F` | 在拖动框内绘制直角坐标 $y=f(x)$、极坐标 $r=f(t)$ 或参数方程 $(x(t),y(t))$，开启填充可渲染积分面积 |
| **三维函数** | `M` | 空白处左键拖动新建 $z=f(x,y)$ 三维曲面；**在已有三维图上左键或右键拖动可 360° 自由旋转视角** |
| **三维画笔** | `B` | **在三维函数曲面上或三维空间任意视角平面上作画**，每一笔保存在三维空间并随曲面 360° 同步旋转与深度遮挡 |
| 文字 | `T` | 在点击位置弹出输入框，输入的文字以当前字号与颜色绘制 |
| 橡皮擦 | `E` | 用白色轨迹覆盖已有图形（与白色画布同色），可撤销 |
| 取色器 | `I` | 点击画布任意位置，把该处颜色设为当前颜色 |

所有拖动创建的工具都支持实时预览：按下鼠标出现预览图形，拖动时更新，松开后才真正提交。

### 二维与三维数学函数绘图系统（亮点功能）

- **纯 JDK 递归下降数学表达式编译器（`MathExpression`）**：
  - 将用户输入的字符串公式编译为抽象语法树（AST），支持变量 `x, y, t, theta`、常数 `pi (π), e`、算术与右结合幂运算 `+ - * / % ^`、**隐式乘法**（如 `2x`、`2pi`、`3sin(x)`、`(x+1)(x-1)`）；
  - 支持 24 种单变量函数（`sin, cos, tan, cot, sec, csc, asin, acos, atan, sinh, cosh, tanh, exp, ln, log, log10, log2, sqrt, cbrt, abs, sign, floor, ceil, round, sinc`）与 5 种双变量函数（`pow, atan2, hypot, min, max`）。
- **二维函数绘图（`Function2DShape`）**：
  - 支持**直角坐标显函数** $y = f(x)$、**极坐标曲线** $r = f(t)$（心形线、四叶玫瑰线、蝴蝶曲线等）、**参数方程** $x = f(t),\; y = g(t)$（爱心曲线、利萨如图形等）；
  - 自动绘制直角坐标轴、箭头、刻度数值（自动识别 $\pi$ 的倍数显示为 `-2π, π` 等）、参考网格与左上角公式角标；
  - 自动检测渐近线与间断点（如 `1/x`、`tan(x)`），分段断开不连竖线；
  - 开启工具栏**「填充」**开关时，显函数自动渲染曲线与 $X$ 轴之间的**定积分阴影面积**，闭合极坐标/参数曲线渲染内部半透明填充。
- **三维曲面函数绘图（`Function3DShape`）**：
  - 纯 Java2D 实现三维空间旋转变换（水平旋转角 `Yaw` + 俯仰角 `Pitch`）与微透视投影；
  - 采用**画家算法（Painter's Algorithm）**按相机空间深度由远及近排序三维面片，正确处理曲面遮挡关系；
  - 基于三维面片法向量的 **Lambertian 漫反射光照模型**，支持「彩虹高度渐变 + 光照」「当前画笔色 + 三维光照」「纯三维透视消隐线框」三种渲染模式；
  - **画布直接 360° 交互旋转**：在画布上的任意三维曲面图形上**按住鼠标右键拖动**，即可实时 360° 旋转三维观察视角，松开右键后记为一步可撤销操作（支持 `Ctrl+Z` 撤销视角旋转）。
- **交互式「函数工作台」对话框（`FunctionPlotDialog`）**：
  - 通过第二行工具栏**「函数工作台」**按钮、「函数绘图」菜单，或用选择工具**双击**画布上已有的函数图形打开；
  - 内置 12 种经典二维曲线预设与 8 种经典三维曲面预设，右侧提供实时交互预览（3D 预览区可直接鼠标拖动旋转），可一键插入画布或绑定到 `F` / `M` 工具在画布上任意拖拽绘制。

### 样式与画布

- **颜色**：8 个预设色块（黑、深灰、红、橙、绿、蓝、紫、棕），也可通过“颜色”按钮打开系统颜色选择器自定义；状态栏显示 `#RRGGBB`。
- **粗细**：1–30 px 可调，只影响之后绘制的图形。
- **线型**：实线 / 虚线 / 点线三种，描边和箭头都支持。
- **填充**：打开后矩形、圆角矩形、椭圆、三角形、菱形、五角星使用同色半透明填充（alpha = 70），再描边。
- **字号**：12–72，仅影响后续添加的文字。
- **网格**：视图菜单或 `Ctrl+G` 显示 20 px 网格辅助线；网格只是界面辅助，不会导出到 PNG。
- **两行工具栏**：第一行是 13 种工具，第二行是颜色、粗细、线型、填充、字号、网格和撤销 / 重做 / 清空 / 保存按钮；窗口较窄时两行工具栏各自出现横向滚动条，按钮不会被裁掉。

### 选择、移动与删除

- 使用选择/移动工具点击图形即可选中（从最上层往下做命中测试），选中后显示蓝色虚线框。
- 按住选中的图形拖动可以移动，松开后记为一步可撤销操作。
- `Delete` 或 `Backspace` 删除选中图形；删除、移动都可以撤销和重做。
- `Esc` 或点击画布空白处取消选择。

### 文字

- 选择文字工具后在画布上点击，弹出输入框；确认后文字以点击位置为左上角绘制。
- 文字内容为空或取消输入时不添加图形，状态栏给出提示。
- 文字的字号、颜色由当前样式决定，同样支持撤销 / 重做。

### 橡皮擦与取色器

- 橡皮擦本质上是用白色画笔覆盖，画布背景是白色，因此视觉上等同于擦除；擦除轨迹也会作为图形进入模型，可以撤销。
- 取色器会实时读取点击位置的画布像素，把该颜色设为当前绘制颜色。

### 撤销 / 重做与清空

- 一次绘制、一次移动、一次删除、一次清空都对应一步操作，可撤销、可重做。
- 新操作会清空重做栈，历史是一条线性时间线。
- 空画布清空不产生历史，状态栏提示“画布已经是空的了”。
- 撤销 / 重做 / 清空按钮和菜单项随历史状态自动启用或禁用。

### 导出 PNG 与剪贴板

- **导出 PNG**：菜单“文件 → 导出为 PNG...”、第二行工具栏“保存 PNG”按钮或 `Ctrl+S`。白底，尺寸等于当前画布像素尺寸（不含边框、灰色背景、空画布提示、网格和选中框）；默认文件名带时间戳，扩展名自动补齐；目标文件已存在时先确认是否覆盖，画布为空时提示结果将是纯白背景。
- **复制到剪贴板**：菜单“文件 → 复制图片到剪贴板”或 `Ctrl+Shift+C`，把当前画布渲染成图片写入系统剪贴板，可直接粘贴到其他程序。

### 状态栏

- 左侧显示：工具、颜色、粗细、线型、填充开关、图形数量。
- 中间显示操作提示：已绘制 / 已移动 / 已删除 / 已取色 / 已取消输入 / 已导出等。
- 右侧显示鼠标坐标，鼠标离开画布后显示 `x: -, y: -`。
- 画布为空时中央显示浅灰色使用提示。

### 插件机制

项目内置一套轻量 Java 插件接口（`src/minidraw/plugin/`）：

- `MiniDrawPlugin`：一个插件 = 名称 + `install(MiniDrawContext)`。
- `MiniDrawContext`：插件可用的能力，包括取控制器 / 画布、向“插件”菜单添加动作、添加画布叠加层、在状态栏显示消息。
- `PluginManager`：注册、去重、安装插件；`createDefault()` 组装内置插件。
- 内置插件：**随机图形**（一次生成 7 个随机图形，每个都可单独撤销）、**水印**（在画布右下角添加半透明文字叠加层，只影响界面显示，不进入导出图片）。

插件只依赖 `MiniDrawPlugin` / `MiniDrawContext` 接口，不需要修改主窗口代码；`MainFrame` 只是 `MiniDrawContext` 的一个实现。新增插件时实现接口并在 `PluginManager.createDefault()` 或 `MainFrame` 中注册即可。

## 运行环境

| 项目 | 要求 |
| --- | --- |
| JDK | JDK 8 及以上（需要 `javac` 和 `java`，只装 JRE 不能编译） |
| 第三方库 | 无，全部使用 JDK 自带的 Swing / Java2D / ImageIO / 剪贴板 API |
| 操作系统 | Windows、macOS、Linux（主程序需要图形桌面；自动测试可 headless 运行） |
| 源码兼容性 | 按 Java 8 语法编写，脚本用 `-source 8 -target 8` 编译 |

## 快速开始

### Windows：双击脚本

| 脚本 | 作用 |
| --- | --- |
| `build.bat` | 清理旧输出，编译源码并打包 `MiniDraw.jar` |
| `run.bat` | 运行程序；缺少 jar 时先自动构建 |
| `test.bat` | 自动构建、编译测试代码并运行 headless 自动测试 |
| `preview.bat` | 自动构建、重新生成 `docs/screenshot.png` 界面截图 |

先双击 `build.bat`，再双击 `run.bat` 即可。

### macOS / Linux / Git Bash

```bash
bash build.sh    # 编译并打包 MiniDraw.jar
bash run.sh      # 运行（缺少 jar 时会先构建）
bash test.sh     # 自动构建并运行 headless 自动测试
```

`preview.bat` 仅有 Windows 版本；其他系统可先运行 `bash test.sh` 编译测试类，再执行 `java -cp out minidraw.test.UiPreview docs/screenshot.png`（需要图形环境）。

### 手动编译运行

在项目根目录执行。Windows `cmd`（注意反斜杠）：

```bat
mkdir out
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options -sourcepath src -d out src\\minidraw\\MiniDrawApp.java
jar cfe MiniDraw.jar minidraw.MiniDrawApp -C out .
java -jar MiniDraw.jar
```

macOS / Linux / Git Bash 使用同样的命令，只需把 `\\` 改成 `/`，并把 `mkdir out` 改成 `mkdir -p out`。

只运行自动测试时不需要打包 jar，但需要先编译主程序：

```bash
javac -encoding UTF-8 -cp out -d out src/minidraw/test/SelfTest.java src/minidraw/test/UiPreview.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Djava.awt.headless=true -cp out minidraw.test.SelfTest
```

## 使用说明

### 绘制图形

1. 在第一行工具栏选择工具（也可直接按快捷键字母），例如按 `R` 选矩形。
2. 在白色画布上按住鼠标左键拖动：画笔沿轨迹画线；直线、箭头从按下点连到松开点；矩形、圆角矩形、椭圆、三角形、菱形、五角星以按下点和松开点为对角线的包围盒绘制。
3. 松开鼠标后图形固定，并记为一步可撤销操作。只响应鼠标左键；除自由画笔和橡皮擦外，拖动不足 2 像素视为误触不提交，画笔单击会留下圆点。

### 设置样式

- 第二行工具栏：颜色按钮 / 8 个色块、粗细微调框、线型下拉框、填充开关、字号微调框。
- 当前样式只影响之后绘制的图形，已画好的图形保持原样。
- 选中已有图形时也可以先改样式；样式修改不会自动应用到旧图形（项目没有“格式刷”）。

### 选择、移动与删除

1. 按 `V` 或点击选择工具，点击画布上的图形选中它，出现蓝色虚线框。
2. 按住图形拖动即可移动；松开后记为一步操作。
3. 按 `Delete` / `Backspace` 删除，或使用“编辑 → 删除选中的图形”。
4. 按 `Esc` 取消选择；点击空白处也会取消选择并提示没有命中图形。

### 文字工具

1. 按 `T` 或点击文字工具，在画布上点击。
2. 在弹出框中输入文字并确认；文字以点击位置为左上角、使用当前字号和颜色绘制。
3. 取消或输入空白内容不会添加图形，状态栏会提示“已取消输入文字”。

### 橡皮擦与取色器

- `E`：按住左键在画布上拖动，用白色覆盖；松开后作为一条白色轨迹提交，可撤销。
- `I`：点击画布任意位置，状态栏显示“已取色：#RRGGBB”，当前颜色随即更新；取色不会新增图形。

### 网格

- “视图 → 显示网格”或 `Ctrl+G` 切换 20 px 网格。
- 网格颜色很浅，仅用于辅助定位，不参与导出。

### 导出 PNG

使用菜单“文件 → 导出为 PNG...”、第二行工具栏“保存 PNG”按钮或 `Ctrl+S`。默认文件名为 `MiniDraw_yyyyMMdd_HHmmss.png`（本地时间），缺少 `.png` 后缀会自动补上，父目录不存在时自动创建。导出内容为白底，只包含已提交的图形：不包含画布边框、灰色背景、空画布提示、网格、选中虚线框、拖动预览和插件叠加层（如水印）。若目标文件已存在，会先询问是否覆盖；若画布为空，会提示导出结果将是纯白背景，可取消。

### 复制到剪贴板

使用菜单“文件 → 复制图片到剪贴板”或 `Ctrl+Shift+C`，成功时状态栏提示图片尺寸，之后可直接粘贴到聊天工具、Word、画图等程序。复制内容与导出 PNG 一致（白底、只含已提交图形）。

### 插件

- “插件”菜单由已安装插件动态生成；内置“随机生成图形”和“添加水印”两个菜单项。
- 随机图形一次生成 7 个图形，每个图形单独进入历史，可以逐个撤销。
- 水印是画布叠加层，只显示在界面上，不会写进导出的 PNG；重复点击只提示“水印已经添加过了”。

## 快捷键

| 快捷键 | 功能 | 对应菜单项 |
| --- | --- | --- |
| `V` `P` `L` `A` `R` `U` `O` `G` `D` `S` `T` `E` `I` | 依次切换 13 种绘图工具 | 无独立菜单项 |
| `Ctrl+S` | 导出为 PNG | 文件 → 导出为 PNG... |
| `Ctrl+Shift+C` | 复制图片到剪贴板 | 文件 → 复制图片到剪贴板 |
| `Ctrl+Z` | 撤销 | 编辑 → 撤销 |
| `Ctrl+Y` | 重做 | 编辑 → 重做 |
| `Ctrl+Shift+Z` | 重做（备用） | 无独立菜单项 |
| `Delete` / `Backspace` | 删除选中的图形 | 编辑 → 删除选中的图形 |
| `Ctrl+G` | 显示 / 隐藏网格 | 视图 → 显示网格 |
| `Esc` | 取消选择 / 取消拖动中的预览 | 无独立菜单项 |

> 上表以 Windows/Linux 的 `Ctrl` 为例；macOS 上菜单快捷键由 Swing 自动映射为 `Command`（⌘），因此备用重做键为 `Command+Shift+Z`。工具字母快捷键在窗口获得焦点时生效；当粗细/字号输入框或线型下拉框获得焦点时，字母键会交给输入控件处理，不会误切换工具。

## 项目结构

```text
Java小组/
├── build.* · run.* · test.* · preview.bat   # 构建、运行、测试、截图脚本
├── README.md / .gitignore / .editorconfig
├── docs/screenshot.png           # 界面截图
├── src/minidraw/
│   ├── MiniDrawApp.java          # 程序入口，在 EDT 中创建主窗口
│   ├── controller/DrawingController.java   # 业务门面：工具/样式/历史/导出
│   ├── model/
│   │   ├── DrawingModel.java     # 画布数据模型（图形列表 + 监听器）
│   │   ├── EditAction.java       # 可撤销操作接口（命令模式）
│   │   ├── DrawAction.java       # 绘制图形命令
│   │   ├── MoveAction.java       # 移动图形命令
│   │   ├── DeleteAction.java     # 删除图形命令（撤销时按原索引插回）
│   │   ├── ClearAction.java      # 清空画布命令
│   │   └── HistoryManager.java   # 撤销/重做双栈
│   ├── shape/
│   │   ├── ToolType.java         # 13 种工具枚举：中文名、快捷键、能否拖动创建
│   │   ├── LineStyle.java        # 实线 / 虚线 / 点线
│   │   ├── ShapeStyle.java       # 不可变样式对象：颜色/粗细/线型/填充/字号
│   │   ├── MyShape.java          # 所有图形的抽象基类：draw/extendTo/getBounds/translate/hitTest
│   │   ├── BoundedShape.java     # 起点/终点决定的图形基类 + 点到线段距离
│   │   ├── FreehandShape.java    # 自由画笔轨迹
│   │   ├── EraserShape.java      # 白色画笔轨迹
│   │   ├── LineShape.java        # 直线
│   │   ├── ArrowShape.java       # 箭头
│   │   ├── RectangleShape.java   # 矩形
│   │   ├── RoundedRectangleShape.java  # 圆角矩形
│   │   ├── EllipseShape.java     # 椭圆
│   │   ├── TriangleShape.java    # 三角形
│   │   ├── DiamondShape.java     # 菱形
│   │   ├── StarShape.java        # 五角星
│   │   ├── TextShape.java        # 文字
│   │   └── ShapeFactory.java     # 按工具类型创建图形 / 创建文字
│   ├── ui/
│   │   ├── MainFrame.java        # 主窗口：菜单、布局、对话框、快捷键、插件菜单
│   │   ├── CanvasPanel.java      # 画布：鼠标交互、预览、选中、网格、叠加层
│   │   ├── ToolBarPanel.java     # 第一行工具栏：13 个工具按钮
│   │   ├── OptionsBarPanel.java  # 第二行工具栏：颜色/粗细/线型/填充/字号/网格/动作
│   │   ├── StatusBarPanel.java   # 状态栏：设置、提示、鼠标坐标
│   │   ├── IconFactory.java      # 用 Java2D 绘制工具栏图标
│   │   ├── DrawingActions.java   # 撤销/重做/清空/导出动作接口
│   │   └── CanvasOverlay.java    # 画布叠加层接口（插件使用）
│   ├── plugin/
│   │   ├── MiniDrawPlugin.java   # 插件接口
│   │   ├── MiniDrawContext.java  # 插件可用的上下文能力
│   │   ├── PluginManager.java    # 插件注册与安装
│   │   ├── RandomShapesPlugin.java  # 内置插件：随机图形
│   │   └── WatermarkPlugin.java  # 内置插件：水印
│   ├── io/ImageExporter.java     # 渲染为白底图片并写 PNG
│   ├── util/Colors.java          # 颜色转 #RRGGBB
│   └── test/
│       ├── SelfTest.java         # headless 自动测试（263 项检查）
│       └── UiPreview.java        # 生成截图，需要图形环境
├── out/                          # 编译输出（脚本生成，已忽略）
└── MiniDraw.jar                  # 可执行 jar（脚本生成，已忽略）
```

分层职责：`ui` 负责界面与交互，不保存图形数据；`controller` 统一协调模型、历史、导出和界面刷新；`model` 保存图形与撤销历史且不依赖 Swing；`shape` 封装图形数据与绘制；`plugin` 只依赖 `ui` / `controller` 的公开接口；`io`、`util` 提供导出和颜色工具；`test` 放自动测试与预览工具。当前共 43 个 Java 源文件、约 5900 行代码（其中自动测试约 1400 行）。

## 类设计与 OOP 说明

### 封装

- `ShapeStyle` 是不可变样式对象：每次调用 `withColor` / `withStrokeWidth` / `withLineStyle` / `withFilled` / `withFontSize` 都返回新对象，已画好的图形不会因为界面改样式而变化。
- `MyShape` 的工具类型、样式、坐标都是 `private` / `protected` 字段，只能通过只读 getter 获取；构造时校验空工具、空颜色、空线型，并把线宽、字号收敛到合法范围。
- `FreehandShape` 对外 `getPoints()` 返回不可修改副本；`DrawingModel.getShapes()` 返回 `Collections.unmodifiableList` 只读视图，界面只能遍历绘制，不能绕过模型增删图形。
- `HistoryManager` 的两个栈为私有字段；`CanvasPanel` 把“拖动中的预览图形”“拖动中的移动偏移”与“已提交图形”分开，预览不会进入模型和历史。

### 继承

```text
MyShape（抽象基类：工具类型、ShapeStyle、draw、extendTo、getBounds、translate、hitTest）
├── BoundedShape（抽象类：起点/终点、规范化包围盒、点到线段距离）
│   ├── LineShape、ArrowShape
│   ├── RectangleShape、RoundedRectangleShape、EllipseShape
│   └── TriangleShape、DiamondShape、StarShape
├── FreehandShape（轨迹点列表 + Path2D）
│   └── EraserShape（复用画笔轨迹，构造时强制白色）
└── TextShape（文字位置、内容、字体度量）
```

直线、箭头、矩形、椭圆、三角形、菱形、五角星都由两个端点决定，公共的起点/终点、`getBounds()`、`hitLine()` 放在 `BoundedShape`；自由画笔和文字直接继承 `MyShape`。枚举 `ToolType`、`LineStyle` 把工具名称、快捷键、显示名等常量与行为绑定在一起。

### 多态

- `CanvasPanel.paintComponent`、`ImageExporter`、`CanvasPanel.colorAt` 都只遍历 `List<MyShape>` 并调用 `shape.draw(g)` / `shape.hitTest(...)`，不判断具体子类。
- `ShapeFactory.create(...)` 按 `ToolType` 返回 `MyShape`；拖动时多态调用 `extendTo(...)`，点线图形更新终点，画笔追加轨迹点，文字更新位置。
- `ToolType.canDragCreate()` 让画布用同一种方式区分“拖动创建”和“特殊交互”两类工具，新增工具时不必改画布主流程。

### 命令模式与撤销/重做

- `EditAction` 定义 `undo()`、`redo()`、`getDescription()`；`DrawAction` 撤销时移除图形、重做时加回；`MoveAction` 撤销时反向平移；`DeleteAction` 撤销时按原索引插回，保持图层顺序；`ClearAction` 清空前保存快照、撤销时按原顺序恢复。
- `HistoryManager` 用两个栈保存动作：执行新操作时清空重做栈；撤销时弹出动作执行 `undo()` 后压入重做栈；重做过程相反。
- `DrawingController.commitShape / commitMove / deleteShape / clearCanvas` 在操作完成时同时写入模型和历史，因此一次拖拽 / 一次移动 / 一次删除都是可撤销的一步。

### 控制器门面与观察者

- `DrawingController` 是界面访问业务逻辑的唯一入口，维护工具、颜色、粗细、线型、填充、字号、网格状态，协调 `DrawingModel`、`HistoryManager` 和 `ImageExporter`。
- `DrawingModel`、`HistoryManager` 的 `Runnable` 监听器让界面自动刷新；`DrawingController` 用“批量更新”标记把一次操作中的多次模型 / 历史变化合并成一次界面刷新，避免重复重绘。
- `ToolBarPanel` / `OptionsBarPanel` 通过 `DrawingActions` 接口触发动作，实现由 `MainFrame` 提供。
- `CanvasPanel` 通过 `CommitListener`（提交图形后提示）、`StatusListener`（一次操作的消息）、`SelectionListener`（选中状态变化）、`TextInputProvider`（可注入的文字输入来源）与外部解耦，headless 测试可以替换这些回调 / 输入源。

### 插件扩展

- `MiniDrawPlugin` 只有一个 `install(MiniDrawContext)` 方法；`MiniDrawContext` 暴露“加菜单项、加叠加层、显示状态、取控制器/画布”这些受控能力，插件拿不到主窗口的私有细节。
- `PluginManager` 负责注册、去重和安装，单个插件安装失败不影响其他插件。
- `MainFrame` 实现 `MiniDrawContext`，在构造时安装 `PluginManager.createDefault()` 的插件，并把动作追加到“插件”菜单。新增插件不需要改动界面代码。

```mermaid
classDiagram
    class MyShape {
        <<abstract>>
    }
    class BoundedShape
    class FreehandShape
    class EraserShape
    class TextShape
    class LineShape
    class ArrowShape
    class RectangleShape
    class RoundedRectangleShape
    class EllipseShape
    class TriangleShape
    class DiamondShape
    class StarShape
    MyShape <|-- BoundedShape
    MyShape <|-- FreehandShape
    MyShape <|-- TextShape
    BoundedShape <|-- LineShape
    BoundedShape <|-- ArrowShape
    BoundedShape <|-- RectangleShape
    BoundedShape <|-- RoundedRectangleShape
    BoundedShape <|-- EllipseShape
    BoundedShape <|-- TriangleShape
    BoundedShape <|-- DiamondShape
    BoundedShape <|-- StarShape
    FreehandShape <|-- EraserShape
    class ShapeStyle
    MyShape o-- ShapeStyle
    class ShapeFactory
    ShapeFactory ..> MyShape
    class DrawingModel
    DrawingModel o-- MyShape
    class EditAction {
        <<interface>>
    }
    class DrawAction
    class MoveAction
    class DeleteAction
    class ClearAction
    EditAction <|.. DrawAction
    EditAction <|.. MoveAction
    EditAction <|.. DeleteAction
    EditAction <|.. ClearAction
    class HistoryManager
    HistoryManager o-- EditAction
    class DrawingController
    DrawingController --> DrawingModel
    DrawingController --> HistoryManager
    class CanvasPanel
    CanvasPanel --> DrawingController
    class MiniDrawPlugin {
        <<interface>>
    }
    class PluginManager
    PluginManager o-- MiniDrawPlugin
    PluginManager ..> MiniDrawContext
```

## 核心行为约定

| 场景 | 实际行为 |
| --- | --- |
| 一次鼠标拖拽 | 松开时提交，记为一步撤销；拖动预览不进入历史，只响应左键 |
| 点线图形拖动 < 2 px | 视为误触，不提交、不产生历史 |
| 自由画笔单击 | 留下一个与线宽一致的圆点，并记为一步操作 |
| 文字工具取消 / 空白输入 | 不新增图形，状态栏提示“已取消输入文字” |
| 选择工具点击图形 | 从最上层往下做命中测试，选中后显示蓝色虚线框，菜单“删除”项变为可用 |
| 选择工具拖动图形 | 松开时提交 `MoveAction`，移动量为一次拖拽总位移，可撤销 / 重做 |
| 删除选中图形 | `DeleteAction` 记录原索引，撤销时插回原图层位置 |
| 橡皮擦 | 生成白色 `EraserShape`，视觉上擦除，可撤销 |
| 取色器 | 读取点击处画布像素，只更新当前颜色，不新增图形 |
| 撤销后再画新图形 | 重做栈被清空，不能重做旧操作 |
| 空画布点击“清空” | 返回 `false`，不产生历史，提示画布已空 |
| 非空画布清空 | 记为一步；撤销后按原顺序恢复全部图形 |
| 修改颜色 / 粗细 / 线型 / 填充 / 字号 | 只影响之后绘制的图形；`ShapeStyle` 不可变，旧图形不受影响 |
| 撤销 / 重做 / 清空按钮 | 没有对应历史时禁用，菜单项同步禁用 |
| 导出 PNG / 复制到剪贴板 | 白底，尺寸为当前画布宽高，只含已提交图形；不含网格、选中框、预览、提示文字、叠加层 |
| 目标文件已存在 | 导出前弹出覆盖确认，选择“否”则取消 |
| 窗口失焦（如 Alt+Tab） | 取消拖动中的预览，不会误提交；重新按住左键即可继续绘制 |
| 拖动中松开鼠标右键 | 忽略该次释放，预览保留，等左键释放时才提交 |
| 窗口较窄时 | 两行工具栏各自出现横向滚动条，所有按钮仍可访问 |
| 随机图形插件 | 一次生成 7 个图形，每个图形单独记为一步历史 |
| 水印插件 | 叠加层只显示在界面上，重复点击不重复添加，不进入导出图片 |

## 测试说明

`src/minidraw/test/SelfTest.java` 是可在无图形界面环境运行的 headless 自检程序，包含 29 个测试方法、**296 项检查**，覆盖：

- 颜色转换、线型枚举、工具类型（15 种、快捷键唯一性、拖动创建标记）；
- `ShapeStyle` 的不可变性与数值收敛；
- 图形工厂与参数校验、15 种工具的创建 / 拒绝创建规则；
- 递归下降数学表达式编译器 `MathExpression`（四则运算、右结合幂运算、隐式乘法、三角/反三角/双曲/指数/对数/Sinc 函数、双参数函数、除零容错与语法错误提示）；
- 二维函数图形 `Function2DShape`（显函数、极坐标、参数方程、积分阴影填充、间断点断开、配置修改与撤销重做）；
- 三维曲面图形 `Function3DShape`（二元函数采样、彩虹渐变光照曲面、消隐线框、画布右键拖拽 360° 视角旋转与撤销重做）；
- 包围盒几何（含反向拖动）、自由画笔轨迹与只读点列表；
- 各图形渲染、填充渲染、单击圆点、文字包围盒与平移；
- 数据模型的增删 / 按索引插入 / 去重 / 只读视图 / 通知；
- 撤销 / 重做历史、清空快照、移动命令、删除命令与图层顺序恢复；
- 控制器状态、批量通知合并、提交 / 撤销 / 重做 / 删除；
- PNG 导出（签名 / 尺寸 / 白底 / 目录创建 / 空列表 / 空文件参数）；
- 画布鼠标交互（矩形 / 画笔 / 单击 / 短拖动 / 右键释放 / 拖回起点 / 取消绘制）；
- 选择移动删除、文字工具（去空白 / 取消输入）、取色器、橡皮擦、网格、叠加层；
- 插件框架（注册去重 / 空参数校验 / 内置函数展板、随机图形与水印的行为）。

运行 `test.bat`（Windows）或 `bash test.sh`（macOS/Linux/Git Bash），脚本会自动构建、编译并运行；修改源码后请以实际输出为准。`UiPreview` 负责生成 `docs/screenshot.png`，需要真实图形环境，不属于 headless 测试。当前代码版本输出：

```text
全部测试通过：296 项检查
MiniDraw SelfTest OK
```

## 小组分工建议（3–4 人）

| 角色 | 负责模块 | 主要文件 | 交付内容 |
| --- | --- | --- | --- |
| A 图形与样式 | 图形体系 | `shape/` 全部类 | 13 种工具图形、`ShapeStyle`、命中测试、工厂创建 |
| B 模型与命令 | 数据与撤销 | `model/` 全部类、`DrawingController` | 图形列表、移动/删除/清空命令、撤销重做双栈、控制器门面 |
| C 界面与交互 | Swing 界面 | `ui/` 全部类、`MiniDrawApp` | 两行工具栏、画布预览/选择/文字/取色、状态栏、快捷键 |
| D 导出、插件、测试与文档 | IO / 扩展 / 质量 | `io/`、`util/`、`plugin/`、`test/`、脚本、README | PNG 导出与剪贴板、插件机制与内置插件、headless 测试、截图、构建脚本与文档 |

3 人小组可把 C、D 合并，或把 `plugin/` 并入 A/C。合并建议：先确定公共接口（`ToolType`、`ShapeStyle`、`MyShape`、`EditAction`、`MiniDrawPlugin`、`DrawingController` 的公开方法）再分头实现；每人只改自己负责的文件，避免同时编辑 `MainFrame.java`、`DrawingController.java` 等枢纽文件；按“图形与模型 → 控制器 → 界面 → 导出/插件与测试”的顺序合并，每次合并后运行 `bash build.sh && bash test.sh`；统一 UTF-8 编码和 `.editorconfig` 缩进风格。

## 插件开发示例

在 `src/minidraw/plugin/` 下新增一个类，实现 `MiniDrawPlugin` 接口：

```java
package minidraw.plugin;

import minidraw.shape.ShapeFactory;
import minidraw.shape.ToolType;

/** 示例插件：在「插件」菜单里增加一个动作。 */
public class HelloPlugin implements MiniDrawPlugin {

    @Override
    public String getName() {
        return "示例插件";
    }

    @Override
    public void install(final MiniDrawContext context) {
        context.addMenuAction("画一个矩形", new Runnable() {
            @Override
            public void run() {
                context.getController().commitShape(
                        ShapeFactory.create(ToolType.RECTANGLE, 40, 40,
                                context.getController().getCurrentStyle()));
                context.showStatus("插件已画出一个矩形");
            }
        });
    }
}
```

然后在 `PluginManager.createDefault()` 中 `manager.register(new HelloPlugin());`（或自行注册后传给 `MainFrame`）。插件通过 `MiniDrawContext` 可以：取控制器 / 画布、添加菜单动作、添加 `CanvasOverlay` 叠加层、在状态栏显示消息；不需要也不应该直接操作 `JFrame` 的私有组件。

## 常见问题 FAQ

**Q1：提示 `javac` 不是内部或外部命令 / 找不到 javac？**
只装了 JRE，或 JDK 的 `bin` 未加入 `PATH`。安装 JDK 8 及以上版本，配置 `JAVA_HOME` 并把 `%JAVA_HOME%\\bin` 加入 `PATH`，再用 `javac -version` 验证。

**Q2：双击 bat 窗口一闪而过？**
先在项目目录打开 `cmd`，手动执行 `build.bat` 查看完整错误。最常见原因是未安装 JDK 或环境变量未配置；如目录名导致异常，可把项目移到简单的英文路径重试。

**Q3：命令行中文输出乱码？**
批处理脚本开头已执行 `chcp 65001` 切换到 UTF-8 代码页；Git Bash 等终端如仍乱码，可改用 `cmd` 或 PowerShell。编译统一使用 `-encoding UTF-8`，源码也是 UTF-8 编码。

**Q4：导出的 PNG 图片在哪里？**
在导出对话框选择的目录中，默认文件名 `MiniDraw_年月日_时分秒.png`；缺少 `.png` 后缀会自动补上。如果目标文件已存在，会先弹出覆盖确认，选择“否”则取消导出。

**Q5：怎么改默认颜色、粗细、线型或字号？**
默认值在 `DrawingController`：`color = Color.BLACK`、`strokeWidth = 3`、`lineStyle = SOLID`、`filled = false`、`fontSize = 24`；粗细范围由 `MIN_STROKE_WIDTH`（1）和 `MAX_STROKE_WIDTH`（30）控制，字号范围由 `MIN_FONT_SIZE`（12）和 `MAX_FONT_SIZE`（72）控制。预设色块在 `OptionsBarPanel` 的 `PRESET_COLORS` 字段中维护。

**Q6：为什么撤销只能一步一步来？撤销后为什么不能重做旧操作？**
历史管理器按操作逐个记录，每按一次 `Ctrl+Z` 撤销一步，清空画布、移动、删除也只是一步；插件“随机图形”一次生成 7 个图形，但每个图形单独记一步。执行新操作时 `HistoryManager.push` 会清空重做栈，保持历史是一条线性时间线，因此无法重做旧操作。

**Q7：画不出图形怎么办？**
确认当前工具是绘图工具（不是选择 / 取色器）；选择工具只用于选中和移动，文字工具点击后弹输入框，取色器点击只取色。画线类工具需要在白色画布上按住鼠标左键拖动；除画笔 / 橡皮擦外拖动不足 2 像素会被判定为误触，右键不会开始绘制。

**Q8：为什么导出的 PNG 里没有网格、选中框或水印？**
导出和复制到剪贴板只渲染 `DrawingModel` 中已提交的图形；网格、选中虚线框、拖动预览、空画布提示、插件叠加层都属于界面辅助，不会导出。这是有意设计，避免辅助元素污染作品。

**Q9：填充是半透明的，能改透明度吗？**
填充使用同色 alpha = 70，定义在 `MyShape.FILL_ALPHA`。如需固定不透明或可调透明度，可以给 `ShapeStyle` 增加 `fillAlpha` 字段，并修改 `applyFill(Graphics2D)`。

**Q10：没有图形界面能运行吗？**
主程序需要图形桌面；自动测试 `SelfTest` 专为 headless 设计，使用 `-Djava.awt.headless=true` 运行。`UiPreview` 截图工具同样需要图形环境。

## 可扩展方向

- **更多图形与样式**：新增 `ToolType` 枚举值，实现 `MyShape`（或 `BoundedShape`）子类并在 `ShapeFactory` 增加分支；继续扩展 `ShapeStyle`（透明度、渐变、阴影、字体族、对齐方式）。
- **图层与排列**：把单一图形列表扩展为图层列表，增加“上移 / 下移 / 置顶 / 置底”命令，同样实现为 `EditAction`。
- **保存与打开工程**：新增文本或 JSON 格式，序列化图形类型、样式和坐标，再反序列化重建；可以复用 `ShapeFactory.create`。
- **缩放与平移**：在画布和 `ImageExporter` 之间引入统一的坐标变换，支持缩放、平移、画布尺寸设置。
- **图片导入 / 导出更多格式**：使用 `ImageIO` 支持 JPG、BMP 等；把 `Clipboard` 复制的图片做成可粘贴的图形。
- **更多插件**：批量随机图形、滤镜（灰度 / 反色）、水印文字、暗色画布、自动保存等，都可以只实现 `MiniDrawPlugin` 接口完成。

扩展时保持现有分层：模型层不依赖 Swing，新操作实现为 `EditAction`，新界面能力通过控制器或 `MiniDrawContext` 暴露，这样自动测试也能继续复用。
