package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * 圆角矩形：以按下点和松开点为对角线，四个角使用固定半径 16 像素的圆角。
 */
public class RoundedRectangleShape extends BoundedShape {

    /** Java2D 的 arcWidth/arcHeight 表示圆角弧的直径，因此 32 对应半径 16 像素。 */
    private static final int ARC_DIAMETER = 32;

    /** 兼容旧代码：颜色 + 线宽。 */
    public RoundedRectangleShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public RoundedRectangleShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.ROUNDED_RECTANGLE, startX, startY, style);
    }

    @Override
    public void draw(Graphics2D g) {
        Rectangle bounds = getBounds();
        if (isFilled()) {
            applyFill(g);
            g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, ARC_DIAMETER, ARC_DIAMETER);
        }
        applyStyle(g);
        g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, ARC_DIAMETER, ARC_DIAMETER);
    }
}
