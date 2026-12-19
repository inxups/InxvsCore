# InxvsCore

面向 MITE 1.6.4 的基础模组。使用 Java 17、FishModLoader 3.4.3 和 Rusted Iron Core 1.6.2。

- 运行 `./gradlew build` 构建。将 `build/libs` 中不带 `-sources` 的 JAR 与 Rusted Iron Core 一起放入游戏的 mods 目录。
- 运行 `./gradlew runClient` 启动开发客户端，在日志中查找 `InxvsCore initialized` 确认加载。
- 公共入口为 `com.inxups.inxvscore.InxvsCore`，资源目录为 `src/main/resources/assets/inxvscore/`。

## 客户端 GUI（0.2.0）

以下 API 位于 `com.inxups.inxvscore.client` 下，仅在客户端渲染线程使用。服务端入口不应引用这些类。

- 容器继承 `gui.CoreContainerGui`，构造器传入容器、宽度和高度。实现 `getGuiTitle()`，按需重写 `drawMachineBackground`（屏幕坐标）、`drawMachineForeground`（容器局部坐标）和 `drawOverlayTooltips`。槽位样式由 `getSlotStyle` 控制。
- 普通界面继承 `gui.CoreGuiScreen`，在 `drawContent` 中绘制内容。两个基类都提供 `guiFont`，重写初始化、绘制和关闭方法时保留父类调用。
- `gui.GuiTheme` 提供默认主题常量。`gui.GuiRenderer` 绘制面板、槽位、按钮和各类进度条。流体条最后两个参数是流体对象和绘制回调，回调绘制完整内框，框架按液位裁剪。
- 独立覆盖层可创建 `font.GuiFont`。打开或调整尺寸时调用 `init(mc)`，绘制前调用 `refreshScale()`，关闭时调用 `close()` 释放纹理。Inter 和思源黑体随包分发，格式化文本和缺字回退到原版字体。

## 物品指南（0.5.0）

在有指南的物品上长按 G 半秒打开全屏指南，自动定位到该物品。首次注册指南内容时才订阅事件和注册按键。快捷键使用 `key.inxvscore.guide`，自动读取旧版改键。

- 左侧按模组、分区、物品浏览。点击模组或分区展开和收起，点击“目录”收起物品列表并回到顶部。
- 滚轮作用于指针所在的一栏，两栏的滚动条均可拖动。上下键、Page Up / Page Down、Home / End 控制右侧正文。
- 按 Esc、再次按指南键或点击右上角“返回”关闭指南，底层容器保持打开。

在客户端初始化时、RIC 注册按键之前，按物品所属的 FML 命名空间注册内容。方块物品使用方块的命名空间。下面的示例使用 `com.inxups.inxvscore.client.guide` 中的两个类。

```java
ItemGuide.register("example", "Example",
    stack -> I18n.getString(stack.getItem() instanceof ItemBlock ? "example.guide.blocks" : "example.guide.items"),
    stack -> {
        GuideContent page = new GuideContent(I18n.getString("example.guide.title"));
        page.section(I18n.getString("example.guide.usage"), stack.getDisplayName());
        return page;
    });
```

每个命名空间只注册一次。第三个参数返回分区的本地化名称。同一模组内名称相同的物品分到同一区，不同模组的同名分区相互独立。旧的两参数 `register(namespace, provider)` 默认归入“物品”分区。

打开指南时从已注册模组的创造栏物品和子类型生成目录，并保留当前悬停物品的实际数据。只有选中物品时才查询正文，可以在回调中读取已注册的配方和当前语言文本。`page.list(标题, List<String>)` 按名称分隔并折行。自绘物品槽的界面可实现 `ItemGuide.Hover`，无命中时返回 `null`，继续检查容器槽位和可选的 EMI 悬停回调。

用 `page.preview(GuideContent.Preview)` 在正文中嵌入交互预览。每次创建页面时传入独立实例。实现 `draw(font, width, height, mouseX, mouseY)` 在预览局部坐标内绘制，按需实现 `click(x, y, button)` 和 `drag(dx, dy)` 响应点击和左键拖动。ICore 负责滚动、裁剪和隔离深度缓冲，具体模型由注册模组提供。

提示、按键和关闭事件使用 RIC。RIC 1.6.2 的输入回调无法取消底层容器交互，绘制回调早于容器提示和 EMI，因此客户端通过两个 Mixin 在指南打开时拦截输入、在界面绘制后叠加指南。

## 图文混排与配方（0.9.0）

`GuideContent` 按调用顺序追加 `section`、`list`、`preview` 和 `recipe`。同一篇指南可有多个可交互区域。由 0.8 升级时，如果希望结构位于正文最上方，需要先调用 `preview`。每次打开页面创建独立的预览实例，避免不同物品共享翻页状态。

以下组件位于 `com.inxups.inxvscore.client.guide`，无需安装 EMI。在客户端完成注册后，从物品指南的内容回调中取得已注册的配方并按需添加。

```java
page.section(usageTitle, usageText);
page.recipe(CraftingPreview.of(recipe));             // ShapedRecipes 或 ShapelessRecipes
page.preview(new GuideStructurePreview(blueprint));
page.recipe(SmeltingPreview.of(input, output));       // 两个 ItemStack
```

- `CraftingPreview.of(recipes)` 接受非空的 `List<? extends IRecipe>`，每条配方占一页。MITE 的 `IRecipe.getComponents()` 返回一维数组，RIC 和 FML 的配方接口没有公开行宽。Core 通过 FML access widener 开放 `ShapedRecipes.recipeWidth`，按实际宽度还原空格。无序配方按原料列表排列。
- `SmeltingPreview` 通过 `TileEntityFurnace.getHeatLevelRequired` 读取游戏和 RIC 的热量等级。调用方提供实际输入和产出。动态配方、特殊消耗规则或额外工作台限制可用自定义布局和备注说明。
- `GuideItemSlot` 复制物品堆，显示图标、数量和悬停提示。通配子类型以子类型 0 为示例并在提示中标注。流体等自定义图标可传入 `new GuideItemSlot((mc, x, y) -> drawFluid(mc, x, y), List.of(name, "250 mB"))`。
- `GuideLayout` 的坐标以图标左上角为原点，输入图标建议间隔至少 18，输出间隔至少 22。箭头占 20 × 16，火焰占 16 × 16。布局自动居中，超出正文宽度时等比缩小。

自定义加工配方可以直接用构建器，示例中的材料和产物均为 `ItemStack`。

```java
page.recipe(GuideRecipePreview.builder()
    .title(machineName)
    .input(0, 0, iron)
    .input(0, 18, coal)
    .arrow(26, 9)
    .output(54, 9, steel)
    .note(processTime)
    .build());
```

若要让多种配方共用一组翻页按钮，可用 `GuideLayout.builder()...layout()`、`CraftingPreview.layout(recipe)` 或 `SmeltingPreview.layout(input, output)` 生成独立布局，再调用 `page.recipe(new GuideRecipePreview(List.of(first, second)))`。分组高度按最高一页计算。左右按钮循环切换，`page()` 返回从零开始的索引，`size()` 返回页数。

自定义 `GuideContent.Preview` 可用 `preferredHeight(font, width, available)` 按正文宽度计算高度，`tooltip(x, y)` 返回提示行。绘制、点击与提示使用相同的局部坐标，提示由指南在正文裁剪区外绘制。

## 3D 预览（0.6.0）

客户端可直接使用 `com.inxups.inxvscore.client.preview`，无需安装 MATE 或 EMI。以下代码放在上面的指南内容回调中，`page` 是当前物品的 `GuideContent`。

```java
var layout = StructureLayout.builder()
    .layer("AAA", "ACA", "AAA")
    .layer("A A", "   ", "A A")
    .block('A', Block.stone)
    .controller('C', Block.grass)
    .build();
page.preview(new GuideStructurePreview(layout));
```

从下往上添加等宽、等深的层，每行沿 +X 排列，下一行沿 +Z 排列。空格留空，其余字符都要绑定方块，可用 `block(symbol, block, metadata)` 指定元数据。控制器可省略，声明后必须恰好出现一次。已有结构数据可直接构造 `StructureLayout`，传入宽、高、深、锚点坐标和 `List<StructureCell>`。格子使用从零开始的绝对坐标，空格无需传入。每个格子指定一种方块、元数据和成型后是否仍显示。多种材料使用下文的布局列表。

要显示“成品”按钮，将上例最后一行换成以下写法。模型原点位于控制器方块的局部原点，未指定控制器时使用结构的 (0, 0, 0)。

```java
page.preview(new GuideStructurePreview(layout)
    .model("example:models/animated/reactor.bbmodel")
    .animation("run"));
```

模型由 RIC 加载。未指定动画或动画不存在时显示绑定姿态，文件缺失时回退到搭建方块。自定义模型可用 `renderer(context -> { drawReactor(context.time()); return true; })`，时间单位为秒，返回 `false` 时改画方块。回调内自行配对矩阵栈操作。

独立 GUI 或配方控件可直接使用 `StructurePreview`。给每个视图创建独立实例，布局数据可共享。

```java
// 初始化
var view = new StructurePreview(layout);
view.viewport().bounds(x, y, width, height);
// 切换层数时调用，第二个参数控制层间距
view.show(layout.height(), true);
// 每帧绘制，传 true 时优先绘制成品
view.draw(false);
StructureCell hovered = view.pick(mouseX, mouseY);
```

左键拖动调用 `view.viewport().camera().rotate(dx, dy)`，右键调用 `view.viewport().zoom(mouseX, mouseY)`。鼠标和视口须使用同一套 GUI 坐标。多尺寸指南传入 `new GuideStructurePreview(List.of(small, medium, large))`，其中每个元素都是可独立配置模型和相机的 `StructurePreview`。

普通 3D 场景也可单独创建 `PreviewViewport`，设置 `bounds` 后调用 `draw(diameter, renderer)`。直径以模型单位计，场景以原点为中心。视口负责裁剪、打光和恢复 OpenGL 状态，与外层 GUI 共用深度缓冲。

## 共享交互和世界蓝图（0.8.0）

客户端初始化期间，在 RIC 发布按键注册事件前调用 `BlueprintManager.register()`。多个模组可重复调用。仅使用 GUI 或指南时可以省略，此时不注册蓝图按键和刻监听，指南隐藏投影按钮。

指南与独立控件共用 `StructureViewer`。每个界面独立创建一个实例，默认选择当前投影的尺寸和材料，没有投影时选择中间尺寸和首种材料。独立控件示例：

```java
var viewer = new StructureViewer(List.of(new StructurePreview(blueprint)));
// 每帧按当前尺寸设置视口并绘制
viewer.preview().viewport().bounds(x, y, width, height);
viewer.draw();
```

将点击、拖动和松开分别转给 `click(x, y, button)`、`drag(dx, dy)` 和 `release()`。尺寸索引从零开始，用 `select(index)` 切换。用 `assembled(boolean)` 切换模型，`layers(count)` 显示底部指定层数，`stepLayer(delta)` 逐层切换，`toggleSpread()` 展开。调用 `nextMaterial()` 循环切换材料，`toggleProjection()` 启动或取消当前蓝图。启动投影会关闭当前界面。

蓝图使用 `com.inxups.inxvscore.client.blueprint`，复用预览的 `StructureLayout`。在指南回调中给布局指定本模组的资源 ID 和本地化标题，即可显示“投影蓝图”按钮。

```java
var blueprint = new Blueprint(new ResourceLocation("example", "reactor"),
        stack.getDisplayName(), layout);
page.preview(new GuideStructurePreview(blueprint));
```

有多个尺寸时，为每种布局分配不同 ID，并分别创建 `new StructurePreview(blueprint)`。投影使用当前尺寸和材料，点击按钮会关闭容器并返回世界。只传入 `StructureLayout` 时仍然仅显示预览。独立 GUI 可调用 `BlueprintManager.activate(blueprint, materialIndex)`，自行处理关闭界面。所有入口共享一份投影，通过 `BlueprintManager.isActive(id)` 查询，使用 `BlueprintManager.clear()` 清除。

| 默认按键 | 操作 |
| --- | --- |
| V / Shift + V | 锁定或解锁 / 清除投影 |
| H / Shift + H | 旋转 90° / 切换可替换材料 |
| [ 或 ] | 进入单层模式并逐层切换 |
| Shift + [ 或 Shift + ] | 切换全部层和自动层 |

投影跟随准星，指向锚点方块时自动对齐。锁定多层结构后自动显示首个未完成层。浅蓝色标出待放方块，金色标出锚点，红色标出错放或需要清空的位置。HUD 显示进度、缺件和准星提示。投影只读取客户端世界，离开世界或切换维度时清除。

默认逐格匹配方块 ID 和元数据。空格不参与检查。需要清空的坐标可传入 `clearance`，使用相对于锚点的偏移。实现 `Blueprint.Rules` 可定制匹配、控制器朝向、成型条件、特殊方块变换及 HUD 补充信息。默认锁定后全部方块和留空要求满足即视为完成，25 个客户端刻后关闭投影。

从 0.7 升级时需要重新编译调用方。原来的布尔替换标记改为从零开始的材料索引，`StructureCell` 移除替换方块参数。每种材料提供一份已解析的布局，尺寸与锚点必须一致。材料标签用于 HUD。不同尺寸仍使用不同的蓝图 ID。

```java
var materials = List.of(new Blueprint.Material("Stone", stoneLayout),
        new Blueprint.Material("Iron", ironLayout),
        new Blueprint.Material("Gold", goldLayout));
var plan = new Blueprint(id, title, materials, new Blueprint.Rules() {}, List.of());
```

需要额外统计时，`Rules.inspector()` 每次扫描返回一个新实例。用 `matched(cell, actual, metadata)` 收集匹配结果，`finish(markers)` 返回 HUD 状态或 null。可调用 `markers.check(offset, expected)` 显示外围标记并检查方块。偏移相对锚点，自动随蓝图旋转。外围标记不影响默认成型判断。

蓝图快捷键使用 `key.inxvscore.blueprint.*`。指南和蓝图在游戏读取设置之前导入旧版 `key.mate.*` 改键，新设置优先。RIC 1.6.2 的 `onRenderTick` 位于 GUI 覆盖层，FML 与 Glacier 也没有提供带世界深度和相机矩阵的对应回调，因此客户端使用 `BlueprintWorldRenderMixin` 在天气渲染前绘制投影。

## LWJGL 和高清显示

窗口创建和视口调整需要早于普通界面绘制执行，现有 RIC 和 FML 回调无法覆盖这些调用点。ICore 仅在客户端加载 DisplayMixin 和 ViewportMixin。窗口、鼠标使用逻辑坐标，视口、截图和裁剪使用帧缓冲像素。其他模组无需重复注入。

- 默认开启显示适配。使用 `-Dinxvscore.display=false` 整体关闭窗口、Retina 和视口调整，使用 1× 比例与原版字体。
- JVM 参数 `-Dinxvscore.hidpi=false` 关闭自动请求高清显示，`-Dinxvscore.borderless=false` 关闭无边框全屏。未设置时兼容 `mate.hidpi` 和 `mate.borderless`。
- 开发环境默认统一使用 LWJGL 2.9.3 及配套原生库，`-PinxvsLwjgl293=false` 可禁用版本覆盖。玩家使用启动器提供的 LWJGL，缺少像素比例 API 时使用 1× 视口和原版字体。
- macOS arm64 的 Retina 辅助库可在 macOS 上用 JDK 17 和 Command Line Tools 执行 `sh src/main/native/build-retina.sh` 重建。该库只负责调整显示表面，JVM 与 LWJGL 原生库仍需架构匹配。
- 从 MATE 迁入的代码遵循随包附带的 `LICENSE_MATE`。两款字体的 OFL 许可证位于 `assets/inxvscore/font/`。

## Maven 发布

- `./gradlew publishToMavenLocal` 发布到本机 Maven 仓库。依赖项目在 `repositories` 中添加 `mavenLocal()`，再声明 `implementation "com.inxups:inxvs-core:0.9.0"`。
- `./gradlew publishMavenJavaPublicationToStagingRepository` 只写入 `build/repo/`。

### GitHub Packages

在 `~/.gradle/gradle.properties` 设置 `gpr.user`（GitHub 用户名）和 `gpr.key`（具有 write:packages 权限的 classic PAT）。不要将令牌提交到项目。

将 owner/InxvsCore 换成实际仓库名后执行

```sh
./gradlew -Pgpr.repo=owner/InxvsCore publishMavenJavaPublicationToGitHubPackagesRepository
```

GitHub Actions 可使用 GITHUB_REPOSITORY、GITHUB_ACTOR 和 GITHUB_TOKEN，需将令牌显式传入环境并授予 packages: write。指定仓库后，聚合任务 `publish` 也会上传到 GitHub。

[GitHub Gradle 仓库文档](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-gradle-registry)
