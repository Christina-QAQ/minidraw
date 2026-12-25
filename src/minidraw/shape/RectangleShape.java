package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * 矩形：以按下点和松开点为对角线。
 *
 * <p>当样式开启「填充」时，先用半透明颜色填充内部，再画描边，
 * 这样既能看清被覆盖的图形，又有图层叠加的绘画感。</p>
 */
public class RectangleShape extends BoundedShape {

    /** 兼容旧代码：颜色 + 线宽，其余样式取默认值。 */
    public RectangleShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public RectangleShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.RECTANGLE, startX, startY, style);
    }

    @Override
    public void draw(Graphics2D g) {
        Rectangle bounds = getBounds();
        if (isFilled()) {
            applyFill(g);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
        applyStyle(g);
        g.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }
}
