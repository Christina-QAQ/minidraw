package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * 直线：从按下点画到松开点。
 *
 * <p>命中测试用「点到线段距离」，这样细线也容易被选中，
 * 而不像矩形那样包围盒里到处都是可点击区域。</p>
 */
public class LineShape extends BoundedShape {

    /** 兼容旧代码：颜色 + 线宽，其余样式取默认值。 */
    public LineShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public LineShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.LINE, startX, startY, style);
    }

    @Override
    public void draw(Graphics2D g) {
        applyStyle(g);
        g.drawLine(startX, startY, endX, endY);
    }

    @Override
    public boolean hitTest(int x, int y, int tolerance) {
        return hitLine(x, y, Math.max(tolerance, getStrokeWidth() + 3));
    }
}
