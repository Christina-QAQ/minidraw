package minidraw.plugin;

import minidraw.controller.DrawingController;
import minidraw.shape.LineStyle;
import minidraw.shape.MyShape;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ShapeStyle;
import minidraw.shape.ToolType;

import java.awt.Color;
import java.util.Random;

/**
 * 内置示例插件：一次生成一组随机图形，演示插件如何调用绘图控制器。
 *
 * <p>插件只依赖 {@link MiniDrawContext} 与绘图核心，不依赖主窗口类型。</p>
 */
public class RandomShapesPlugin implements MiniDrawPlugin {

    private static final ToolType[] TOOLS = {
            ToolType.RECTANGLE, ToolType.ELLIPSE, ToolType.ROUNDED_RECTANGLE,
            ToolType.TRIANGLE, ToolType.DIAMOND, ToolType.STAR, ToolType.ARROW
    };

    private static final Color[] COLORS = {
            new Color(0x1976D2), new Color(0xD32F2F), new Color(0x388E3C),
            new Color(0xF57C00), new Color(0x8E24AA), new Color(0x00838F)
    };

    private final Random random = new Random();

    @Override
    public String getName() {
        return "随机图形";
    }

    @Override
    public void install(final MiniDrawContext context) {
        context.addMenuAction("随机生成图形", new Runnable() {
            @Override
            public void run() {
                generate(context);
            }
        });
    }

    private void generate(MiniDrawContext context) {
        DrawingController controller = context.getController();
        int width = Math.max(240, context.getCanvasPanel().getCanvasWidth());
        int height = Math.max(180, context.getCanvasPanel().getCanvasHeight());
        int count = 0;
        for (ToolType tool : TOOLS) {
            int x1 = 30 + random.nextInt(Math.max(1, width - 180));
            int y1 = 30 + random.nextInt(Math.max(1, height - 160));
            int x2 = Math.min(width - 30, x1 + 60 + random.nextInt(90));
            int y2 = Math.min(height - 30, y1 + 45 + random.nextInt(80));
            ShapeStyle style = new ShapeStyle(COLORS[count % COLORS.length],
                    2 + random.nextInt(4), LineStyle.SOLID, random.nextBoolean(), 24);
            MyShape shape = ShapeFactory.create(tool, x1, y1, style);
            shape.extendTo(x2, y2);
            controller.commitShape(shape);
            count++;
        }
        context.showStatus("插件已生成 " + count + " 个随机图形（按 Ctrl+Z 可逐个撤销）");
    }
}
