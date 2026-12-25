package minidraw.shape;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;

/**
 * 三角形：顶点在上、底边在下的等腰三角形，占满整个包围盒。
 */
public class TriangleShape extends BoundedShape {

    /** 兼容旧代码：颜色 + 线宽。 */
    public TriangleShape(int startX, int startY, Color color, int strokeWidth) {
        this(startX, startY, ShapeStyle.of(color, strokeWidth));
    }

    public TriangleShape(int startX, int startY, ShapeStyle style) {
        super(ToolType.TRIANGLE, startX, startY, style);
    }

    private Polygon buildPolygon() {
        Rectangle bounds = getBounds();
        int[] xs = {bounds.x + bounds.width / 2, bounds.x, bounds.x + bounds.width};
        int[] ys = {bounds.y, bounds.y + bounds.height, bounds.y + bounds.height};
        return new Polygon(xs, ys, 3);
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
