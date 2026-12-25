package minidraw.shape;

import java.awt.Color;
import java.awt.Rectangle;

/**
 * 由「起点 + 终点」决定的图形的公共父类，例如直线、箭头、矩形、椭圆、三角形。
 *
 * <p>鼠标可以从任意方向拖动，终点可能小于起点。
 * {@link #getBounds()} 对坐标做了规范化处理，保证返回的宽高一定非负，
 * 这样矩形和椭圆在反向拖动时也能正确绘制。</p>
 *
 * <p>本类同时提供点到线段距离的计算工具，供直线、箭头覆盖
 * {@link #hitTest(int, int, int)} 时使用。</p>
 */
public abstract class BoundedShape extends MyShape {

    protected int startX;
    protected int startY;
    protected int endX;
    protected int endY;

    protected BoundedShape(ToolType toolType, int startX, int startY, ShapeStyle style) {
        super(toolType, style);
        this.startX = startX;
        this.startY = startY;
        this.endX = startX;
        this.endY = startY;
    }

    /** 兼容旧代码与测试：颜色 + 线宽。 */
    protected BoundedShape(ToolType toolType, int startX, int startY, Color color, int strokeWidth) {
        this(toolType, startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    @Override
    public void extendTo(int x, int y) {
        this.endX = x;
        this.endY = y;
    }

    public int getStartX() {
        return startX;
    }

    public int getStartY() {
        return startY;
    }

    public int getEndX() {
        return endX;
    }

    public int getEndY() {
        return endY;
    }

    /** 返回规范化后的包围盒：宽和高一定大于等于 0。 */
    @Override
    public Rectangle getBounds() {
        int left = Math.min(startX, endX);
        int top = Math.min(startY, endY);
        return new Rectangle(left, top, Math.abs(endX - startX), Math.abs(endY - startY));
    }

    @Override
    public void translate(int dx, int dy) {
        startX += dx;
        startY += dy;
        endX += dx;
        endY += dy;
    }

    /** 点 (px, py) 到线段 (x1,y1)-(x2,y2) 的最短距离。 */
    protected static double distanceToSegment(int px, int py, int x1, int y1, int x2, int y2) {
        double dx = x2 - (double) x1;
        double dy = y2 - (double) y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) {
            return Math.hypot(px - x1, py - y1);
        }
        double t = ((px - x1) * dx + (py - y1) * dy) / lengthSquared;
        t = Math.max(0, Math.min(1, t));
        double projX = x1 + t * dx;
        double projY = y1 + t * dy;
        return Math.hypot(px - projX, py - projY);
    }

    /** 线状图形的命中测试：点击位置离线段足够近才算选中。 */
    protected final boolean hitLine(int x, int y, int tolerance) {
        double distance = distanceToSegment(x, y, startX, startY, endX, endY);
        return distance <= Math.max(1, tolerance);
    }
}
