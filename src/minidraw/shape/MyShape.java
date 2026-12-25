package minidraw.shape;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/**
 * 所有图形对象的抽象基类。
 *
 * <p>基类负责与具体形状无关的公共能力：</p>
 * <ul>
 *   <li>保存工具类型与不可变样式 {@link ShapeStyle}（颜色、线宽、线型、填充、字号）；</li>
 *   <li>提供 {@link #applyStyle(Graphics2D)} 与 {@link #applyFill(Graphics2D)}，
 *       统一设置抗锯齿、画笔、虚线样式和半透明填充色；</li>
 *   <li>提供包围盒、平移、命中测试等编辑功能所需的公共协议。</li>
 * </ul>
 *
 * <p>子类实现 {@link #draw(Graphics2D)} 画出自己、{@link #extendTo(int, int)}
 * 在拖动过程中更新几何、{@link #translate(int, int)} 支持移动工具。
 * 画布只依赖 {@code MyShape} 这个抽象类型遍历绘制，这就是多态的体现。</p>
 */
public abstract class MyShape {

    /** 填充色的透明度（0-255），半透明可以同时看到覆盖关系。 */
    private static final int FILL_ALPHA = 70;

    private final ToolType toolType;
    private ShapeStyle style;
    private boolean visible = true;
    public boolean isVisible() { return visible; }
    public void setVisible(boolean value) { visible = value; }
    public void setStyle(ShapeStyle value) { style = java.util.Objects.requireNonNull(value); }

    protected MyShape(ToolType toolType, ShapeStyle style) {
        if (toolType == null) {
            throw new IllegalArgumentException("工具类型不能为空");
        }
        if (style == null) {
            throw new IllegalArgumentException("图形样式不能为空");
        }
        this.toolType = toolType;
        this.style = style;
    }

    /** 兼容旧代码与测试的构造方式：颜色 + 线宽，其余样式取默认值。 */
    protected MyShape(ToolType toolType, Color color, int strokeWidth) {
        this(toolType, ShapeStyle.of(color, strokeWidth));
    }

    /** 创建该图形时使用的工具类型。 */
    public final ToolType getToolType() {
        return toolType;
    }

    /** 图形的完整样式。 */
    public final ShapeStyle getStyle() {
        return style;
    }

    /** 图形颜色。 */
    public final Color getColor() {
        return style.getColor();
    }

    /** 线条粗细（像素），最小为 1。 */
    public final int getStrokeWidth() {
        return style.getStrokeWidth();
    }

    /** 线型（实线/虚线/点线）。 */
    public final LineStyle getLineStyle() {
        return style.getLineStyle();
    }

    /** 是否为填充图形。 */
    public final boolean isFilled() {
        return style.isFilled();
    }

    /** 文字字号（非文字图形不使用该值）。 */
    public final int getFontSize() {
        return style.getFontSize();
    }

    /** 画出自己。由具体子类实现，是绘制过程的多态入口。 */
    public abstract void draw(Graphics2D g);

    /**
     * 鼠标拖动时更新图形几何信息。
     *
     * @param x 当前鼠标 x 坐标（画布坐标系）
     * @param y 当前鼠标 y 坐标（画布坐标系）
     */
    public abstract void extendTo(int x, int y);

    /** 返回图形的包围盒（用于选中高亮、命中测试与移动判定）。 */
    public abstract Rectangle getBounds();

    /**
     * 平移图形，用于选择/移动工具。
     *
     * @param dx 水平位移
     * @param dy 垂直位移
     */
    public abstract void translate(int dx, int dy);

    /**
     * 命中测试：判断点是否落在图形附近。
     *
     * <p>默认实现使用包围盒，并向外扩张 {@code tolerance} 像素，
     * 细线类图形由子类覆盖为「点到线段距离」以获得更准确的手感。</p>
     */
    public boolean hitTest(int x, int y, int tolerance) {
        Rectangle bounds = getBounds();
        if (bounds == null) {
            return false;
        }
        int expand = Math.max(0, tolerance);
        Rectangle area = new Rectangle(bounds.x - expand, bounds.y - expand,
                bounds.width + expand * 2, bounds.height + expand * 2);
        return area.contains(x, y);
    }

    /**
     * 统一设置抗锯齿、颜色与画笔样式；子类在 {@code draw} 开头调用一次。
     * 虚线与点线通过 {@link BasicStroke} 的虚线数组实现。
     */
    protected final void applyStyle(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(style.getColor());
        float width = Math.max(1f, style.getStrokeWidth());
        float[] dash = style.getLineStyle().getDashPattern();
        if (dash == null || dash.length == 0) {
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        } else {
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                    10f, dash, 0f));
        }
    }

    /** 设置半透明填充色；文字等不填充的图形不会调用。 */
    protected final void applyFill(Graphics2D g) {
        Color color = style.getColor();
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), FILL_ALPHA));
    }
}
