package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;

/**
 * 菱形：四个顶点分别位于包围盒四条边的中点。
 */
public class DiamondShape extends BoundedShape {

    /** 兼容旧代码：颜色 + 线宽。 */
    public DiamondShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public DiamondShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.DIAMOND, startX, startY, style);
    }

    private Polygon buildPolygon() {
        Rectangle bounds = getBounds();
        int centerX = bounds.x + bounds.width / 2;
        int centerY = bounds.y + bounds.height / 2;
        int[] xs = {centerX, bounds.x + bounds.width, centerX, bounds.x};
        int[] ys = {bounds.y, centerY, bounds.y + bounds.height, centerY};
        return new Polygon(xs, ys, 4);
    }

    @Override
    public void draw(Graphics2D g) {
        Polygon polygon = buildPolygon();
        if (isFilled()) {
            applyFill(g);
            g.fillPolygon(polygon);
        }
        applyStyle(g);
        g.drawPolygon(polygon);
    }
}
