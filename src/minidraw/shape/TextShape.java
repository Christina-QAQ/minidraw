package minidraw.shape;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;

/**
 * 文字图形：在点击位置写入一段文字，字号来自 {@link ShapeStyle#getFontSize()}。
 *
 * <p>(x, y) 是文字左上角。包围盒用 {@link Font#getStringBounds}
 * 配合 {@link FontRenderContext} 估算，不需要真实屏幕即可在 headless 测试中使用。</p>
 */
public class TextShape extends MyShape {

    private static final String FONT_FAMILY = Font.SANS_SERIF;
    private static final int TEXT_PADDING = 2;

    private int x;
    private int y;
    private final String text;

    /** 兼容旧代码：颜色 + 线宽（文字不使用线宽，仅颜色有效）。 */
    public TextShape(int x, int y, String text, Color color, int strokeWidth) {
        this(x, y, text, ShapeStyle.of(color, strokeWidth));
    }

    public TextShape(int x, int y, String text, ShapeStyle style) {
        super(ToolType.TEXT, style);
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("文字内容不能为空");
        }
        this.x = x;
        this.y = y;
        this.text = text;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public String getText() {
        return text;
    }

    private Font buildFont() {
        return new Font(FONT_FAMILY, Font.PLAIN, getFontSize());
    }

    @Override
    public void draw(Graphics2D g) {
        Font font = buildFont();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(getColor());
        g.setFont(font);
        FontMetrics metrics = g.getFontMetrics(font);
        g.drawString(text, x, y + metrics.getAscent());
    }

    @Override
    public void extendTo(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public Rectangle getBounds() {
        Font font = buildFont();
        FontRenderContext context = new FontRenderContext(null, true, true);
        Rectangle2D textBounds = font.getStringBounds(text, context);
        int width = (int) Math.ceil(textBounds.getWidth()) + TEXT_PADDING * 2;
        int height = (int) Math.ceil(textBounds.getHeight()) + TEXT_PADDING * 2;
        return new Rectangle(x - TEXT_PADDING, y - TEXT_PADDING,
                Math.max(1, width), Math.max(1, height));
    }

    @Override
    public void translate(int dx, int dy) {
        this.x += dx;
        this.y += dy;
    }
}
