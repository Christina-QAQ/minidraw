package minidraw.shape;

import java.awt.Color;

/**
 * 图形工厂：把「工具类型 + 起点 + 样式」翻译成具体图形对象。
 *
 * <p>界面层只认识 {@link ToolType} 与 {@link ShapeStyle}，具体实例化哪个子类
 * 由工厂决定。以后新增图形时，只需要在 {@code switch} 里补一个分支，
 * 绘图代码（只依赖 {@link MyShape}）完全不用改，这就是简单工厂 + 多态的好处。</p>
 */
public final class ShapeFactory {

    private ShapeFactory() {
        // 工具类不允许实例化
    }

    /**
     * 根据工具类型创建对应图形（起点与终点重合）。
     *
     * @param tool  工具类型
     * @param x     起点 x
     * @param y     起点 y
     * @param style 图形样式
     * @return 对应的图形对象
     * @throws IllegalArgumentException 工具为空、样式为空或该工具不直接创建图形时抛出
     */
    public static MyShape create(ToolType tool, int x, int y, ShapeStyle style) {
        if (tool == null) {
            throw new IllegalArgumentException("绘图工具不能为空");
        }
        if (style == null) {
            throw new IllegalArgumentException("图形样式不能为空");
        }
        switch (tool) {
            case FREEHAND:
                return new FreehandShape(x, y, style);
            case LINE:
                return new LineShape(x, y, style);
            case ARROW:
                return new ArrowShape(x, y, style);
            case RECTANGLE:
                return new RectangleShape(x, y, style);
            case ROUNDED_RECTANGLE:
                return new RoundedRectangleShape(x, y, style);
            case ELLIPSE:
                return new EllipseShape(x, y, style);
            case TRIANGLE:
                return new TriangleShape(x, y, style);
            case DIAMOND:
                return new DiamondShape(x, y, style);
            case STAR:
                return new StarShape(x, y, style);
            case FUNCTION_2D:
                return new Function2DShape(x, y, style);
            case FUNCTION_3D:
                return new Function3DShape(x, y, style);
            case ERASER:
                return new EraserShape(x, y, style.withColor(Color.WHITE));
            default:
                throw new IllegalArgumentException("该工具不创建图形：" + tool.getDisplayName());
        }
    }

    /** 使用指定的二维函数配置创建二维函数图形。 */
    public static Function2DShape createFunction2D(int x, int y, ShapeStyle style,
                                                   Function2DConfig config) {
        return new Function2DShape(x, y, style, config);
    }

    /** 使用指定的三维曲面配置创建三维函数图形。 */
    public static Function3DShape createFunction3D(int x, int y, ShapeStyle style,
                                                   Function3DConfig config) {
        return new Function3DShape(x, y, style, config);
    }

    /** 兼容旧代码与测试：用颜色 + 线宽构造默认样式。 */
    public static MyShape create(ToolType tool, int x, int y, Color color, int strokeWidth) {
        if (tool == null) {
            throw new IllegalArgumentException("绘图工具不能为空");
        }
        return create(tool, x, y, ShapeStyle.of(color, strokeWidth));
    }

    /** 创建文字图形；文字内容为空时由 {@link TextShape} 抛出异常。 */
    public static TextShape createText(int x, int y, String text, ShapeStyle style) {
        return new TextShape(x, y, text, style);
    }
}
