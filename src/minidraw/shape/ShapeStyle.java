package minidraw.shape;

import java.awt.Color;

/**
 * 图形的不可变样式对象：颜色、线宽、线型、是否填充、文字大小。
 *
 * <p>把多个样式字段收进一个值对象后，图形构造方法只需要接收一个参数，
 * 以后增加新样式（例如透明度、端点样式）也不用修改所有子类的构造方法。
 * 每个 {@code withXxx} 方法都返回新对象，原对象保持不变，便于界面安全复用。</p>
 */
public final class ShapeStyle {

    /** 文字字号下限（像素）。 */
    public static final int MIN_FONT_SIZE = 8;

    /** 文字字号上限（像素）。 */
    public static final int MAX_FONT_SIZE = 120;

    private final Color color;
    private final int strokeWidth;
    private final LineStyle lineStyle;
    private final boolean filled;
    private final int fontSize;

    /**
     * 创建样式对象。
     *
     * @param color       颜色，不能为空
     * @param strokeWidth 线宽，小于 1 时按 1 处理
     * @param lineStyle   线型，不能为空
     * @param filled      是否使用半透明填充
     * @param fontSize    文字字号，超出 8-120 时自动收敛
     */
    public ShapeStyle(Color color, int strokeWidth, LineStyle lineStyle, boolean filled, int fontSize) {
        if (color == null) {
            throw new IllegalArgumentException("颜色不能为空");
        }
        if (lineStyle == null) {
            throw new IllegalArgumentException("线型不能为空");
        }
        this.color = color;
        this.strokeWidth = Math.max(1, strokeWidth);
        this.lineStyle = lineStyle;
        this.filled = filled;
        this.fontSize = Math.max(MIN_FONT_SIZE, Math.min(MAX_FONT_SIZE, fontSize));
    }

    /** 常用默认样式：指定颜色和线宽，实线、不填充、字号 24。 */
    public static ShapeStyle of(Color color, int strokeWidth) {
        return new ShapeStyle(color, strokeWidth, LineStyle.SOLID, false, 24);
    }

    public Color getColor() {
        return color;
    }

    public int getStrokeWidth() {
        return strokeWidth;
    }

    public LineStyle getLineStyle() {
        return lineStyle;
    }

    public boolean isFilled() {
        return filled;
    }

    public int getFontSize() {
        return fontSize;
    }

    public ShapeStyle withColor(Color newColor) {
        return new ShapeStyle(newColor, strokeWidth, lineStyle, filled, fontSize);
    }

    public ShapeStyle withStrokeWidth(int newStrokeWidth) {
        return new ShapeStyle(color, newStrokeWidth, lineStyle, filled, fontSize);
    }

    public ShapeStyle withLineStyle(LineStyle newLineStyle) {
        return new ShapeStyle(color, strokeWidth, newLineStyle, filled, fontSize);
    }

    public ShapeStyle withFilled(boolean newFilled) {
        return new ShapeStyle(color, strokeWidth, lineStyle, newFilled, fontSize);
    }

    public ShapeStyle withFontSize(int newFontSize) {
        return new ShapeStyle(color, strokeWidth, lineStyle, filled, newFontSize);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ShapeStyle)) {
            return false;
        }
        ShapeStyle that = (ShapeStyle) other;
        return strokeWidth == that.strokeWidth
                && filled == that.filled
                && fontSize == that.fontSize
                && color.equals(that.color)
                && lineStyle == that.lineStyle;
    }

    @Override
    public int hashCode() {
        int result = color.hashCode();
        result = 31 * result + strokeWidth;
        result = 31 * result + lineStyle.hashCode();
        result = 31 * result + (filled ? 1 : 0);
        result = 31 * result + fontSize;
        return result;
    }

    @Override
    public String toString() {
        return "ShapeStyle[color=" + color + ", width=" + strokeWidth
                + ", line=" + lineStyle.getDisplayName()
                + ", filled=" + filled + ", fontSize=" + fontSize + "]";
    }
}
