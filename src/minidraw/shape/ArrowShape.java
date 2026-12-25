package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * 箭头：一条直线 + 末端两条箭头翼。
 *
 * <p>箭头长度随线宽自动变化（最小 10 像素），线越粗箭头越明显。
 * 命中测试按直线段计算距离，点击箭头附近都能选中。</p>
 */
public class ArrowShape extends BoundedShape {

    private static final double HEAD_ANGLE = Math.toRadians(24);

    /** 兼容旧代码：颜色 + 线宽。 */
    public ArrowShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public ArrowShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.ARROW, startX, startY, style);
    }

    @Override
    public void draw(Graphics2D g) {
        applyStyle(g);
        g.drawLine(startX, startY, endX, endY);

        double angle = Math.atan2(endY - (double) startY, endX - (double) startX);
        int length = (int) Math.max(10, getStrokeWidth() * 3);
        int leftX = endX - (int) Math.round(length * Math.cos(angle - HEAD_ANGLE));
        int leftY = endY - (int) Math.round(length * Math.sin(angle - HEAD_ANGLE));
        int rightX = endX - (int) Math.round(length * Math.cos(angle + HEAD_ANGLE));
        int rightY = endY - (int) Math.round(length * Math.sin(angle + HEAD_ANGLE));
        g.drawLine(endX, endY, leftX, leftY);
        g.drawLine(endX, endY, rightX, rightY);
    }

    @Override
    public boolean hitTest(int x, int y, int tolerance) {
        return hitLine(x, y, Math.max(tolerance, getStrokeWidth() + 4));
    }
}
