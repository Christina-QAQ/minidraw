package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * 椭圆：以按下点和松开点为对角线所在的外接矩形绘制。
 */
public class EllipseShape extends BoundedShape {

    /** 兼容旧代码：颜色 + 线宽，其余样式取默认值。 */
    public EllipseShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public EllipseShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.ELLIPSE, startX, startY, style);
    }

    @Override
    public void draw(Graphics2D g) {
        Rectangle bounds = getBounds();
        if (isFilled()) {
            applyFill(g);
            g.fillOval(bounds.x, bounds.y, bounds.width, bounds.height);
        }
        applyStyle(g);
        g.drawOval(bounds.x, bounds.y, bounds.width, bounds.height);
    }
}
