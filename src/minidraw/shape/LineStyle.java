package minidraw.shape;

/**
 * 线条样式：实线、虚线、点线。
 *
 * <p>每种样式同时保存「界面上显示的中文名称」和 Java2D 需要的虚线数组，
 * 绘制层和界面层都从同一个枚举取值，避免两处各写一套字符串或魔法数字。</p>
 */
public enum LineStyle {

    /** 实线：连续笔画。 */
    SOLID("实线", null),

    /** 虚线：短划线，长度约 9 像素。 */
    DASHED("虚线", new float[] {9f, 6f}),

    /** 点线：用圆头短笔画模拟圆点。 */
    DOTTED("点线", new float[] {2f, 5f});

    private final String displayName;
    private final float[] dashPattern;

    LineStyle(String displayName, float[] dashPattern) {
        this.displayName = displayName;
        this.dashPattern = dashPattern == null ? null : dashPattern.clone();
    }

    /** 界面显示名称。 */
    public String getDisplayName() {
        return displayName;
    }

    /** 是否为虚线类样式（非实线）。 */
    public boolean isDashed() {
        return dashPattern != null;
    }

    /**
     * 返回虚线数组的副本；实线返回 null。
     * 返回副本可以防止调用方修改枚举内部状态。
     */
    public float[] getDashPattern() {
        return dashPattern == null ? null : dashPattern.clone();
    }

    @Override
    public String toString() {
        return displayName;
    }
}
