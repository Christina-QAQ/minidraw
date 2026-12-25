package minidraw.shape;

import minidraw.math.MathExpression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 三维曲面函数 {@code z = f(x, y)} 绘图配置（不可变值对象）。
 *
 * <p>包含二元函数表达式、{@code X/Y/Z} 定义域与值域范围（支持 Z 轴自动缩放或手动指定范围）、
 * 网格细分阶数、三维观察角（水平旋转角 Yaw、俯仰角 Pitch）、配色光照模式、
 * 坐标轴盒开关以及 X/Y/Z 轴范围刻度显示开关。</p>
 */
public final class Function3DConfig {

    /** 三维曲面着色与渲染模式。 */
    public enum ColorMode {
        SPECTRUM("青绿渐变 · 光照"),
        THEME_SHADED("当前画笔色 + 三维光照"),
        TRANSLUCENT("半透明玻璃曲面（透视3D笔迹）"),
        WIREFRAME("纯三维透视网格线框"),
        SPACE_ONLY("纯三维手绘空间（隐藏函数曲面）");

        private final String displayName;

        ColorMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /** 内置三维经典曲面预设。 */
    public static final class Preset {
        private final String name;
        private final Function3DConfig config;

        public Preset(String name, Function3DConfig config) {
            this.name = name;
            this.config = config;
        }

        public String getName() {
            return name;
        }

        public Function3DConfig getConfig() {
            return config;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final int MIN_GRID_STEPS = 8;
    public static final int MAX_GRID_STEPS = 60;
    public static final int DEFAULT_GRID_STEPS = 26;

    private final String expression;
    private final MathExpression compiled;
    private final double minX;
    private final double maxX;
    private final double minY;
    private final double maxY;
    private final boolean autoZRange;
    private final double minZ;
    private final double maxZ;
    private final int gridSteps;
    private final double yawDegrees;
    private final double pitchDegrees;
    private final ColorMode colorMode;
    private final boolean showAxesBox;
    private final boolean showTicks;
    private final boolean showFormula;

    /** 兼容旧调用的构造方法（默认自动缩放 Z 轴、显示 X/Y/Z 范围与刻度）。 */
    public Function3DConfig(String expression,
                            double minX,
                            double maxX,
                            double minY,
                            double maxY,
                            int gridSteps,
                            double yawDegrees,
                            double pitchDegrees,
                            ColorMode colorMode,
                            boolean showAxesBox,
                            boolean showFormula) {
        this(expression, minX, maxX, minY, maxY,
                true, -1.0, 1.0,
                gridSteps, yawDegrees, pitchDegrees,
                colorMode, showAxesBox, true, showFormula);
    }

    /** 完整构造方法（支持自定义 Z 轴范围与轴刻度开关）。 */
    public Function3DConfig(String expression,
                            double minX,
                            double maxX,
                            double minY,
                            double maxY,
                            boolean autoZRange,
                            double minZ,
                            double maxZ,
                            int gridSteps,
                            double yawDegrees,
                            double pitchDegrees,
                            ColorMode colorMode,
                            boolean showAxesBox,
                            boolean showTicks,
                            boolean showFormula) {
        this(MathExpression.compile(expression),minX,maxX,minY,maxY,autoZRange,minZ,maxZ,
                gridSteps,yawDegrees,pitchDegrees,colorMode,showAxesBox,showTicks,showFormula);
    }

    /** 图形计算器传入已按当前角度单位和自定义函数编译的表达式。 */
    public Function3DConfig(MathExpression expression,
                            double minX,
                            double maxX,
                            double minY,
                            double maxY,
                            boolean autoZRange,
                            double minZ,
                            double maxZ,
                            int gridSteps,
                            double yawDegrees,
                            double pitchDegrees,
                            ColorMode colorMode,
                            boolean showAxesBox,
                            boolean showTicks,
                            boolean showFormula) {
        if (colorMode == null) {
            throw new IllegalArgumentException("三维着色模式不能为空");
        }
        if (Double.isNaN(minX) || Double.isNaN(maxX)
                || Double.isInfinite(minX) || Double.isInfinite(maxX) || minX >= maxX) {
            throw new IllegalArgumentException("X 定义域必须满足 minX < maxX");
        }
        if (Double.isNaN(minY) || Double.isNaN(maxY)
                || Double.isInfinite(minY) || Double.isInfinite(maxY) || minY >= maxY) {
            throw new IllegalArgumentException("Y 定义域必须满足 minY < maxY");
        }
        if (!autoZRange && (Double.isNaN(minZ) || Double.isNaN(maxZ)
                || Double.isInfinite(minZ) || Double.isInfinite(maxZ) || minZ >= maxZ)) {
            throw new IllegalArgumentException("Z 轴范围必须满足 minZ < maxZ");
        }
        this.compiled = expression;
        this.expression = this.compiled.getSource();
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.autoZRange = autoZRange;
        this.minZ = autoZRange ? -1.0 : minZ;
        this.maxZ = autoZRange ? 1.0 : maxZ;
        this.gridSteps = Math.max(MIN_GRID_STEPS, Math.min(MAX_GRID_STEPS, gridSteps));
        this.yawDegrees = normalizeYaw(yawDegrees);
        this.pitchDegrees = Math.max(-85.0, Math.min(85.0, pitchDegrees));
        this.colorMode = colorMode;
        this.showAxesBox = showAxesBox;
        this.showTicks = showTicks;
        this.showFormula = showFormula;
    }

    /** 默认三维曲面配置：墨西哥帽水波纹 z = sinc(sqrt(x^2 + y^2))。 */
    public static Function3DConfig defaultConfig() {
        return surface("sinc(sqrt(x^2 + y^2))", -8.0, 8.0, -8.0, 8.0);
    }

    /** 快捷创建三维曲面配置。 */
    public static Function3DConfig surface(String expr,
                                           double minX, double maxX,
                                           double minY, double maxY) {
        return new Function3DConfig(expr, minX, maxX, minY, maxY,
                true, -1.0, 1.0,
                DEFAULT_GRID_STEPS, 38.0, 28.0, ColorMode.SPECTRUM, true, true, true);
    }

    /** 返回内置的 8 种经典三维曲面预设列表。 */
    public static List<Preset> presets() {
        List<Preset> list = new ArrayList<Preset>();
        list.add(new Preset("墨西哥帽水波纹：z = sinc(sqrt(x^2 + y^2))",
                surface("sinc(sqrt(x^2 + y^2))", -8.0, 8.0, -8.0, 8.0)));
        list.add(new Preset("正余弦波浪曲面：z = sin(x) * cos(y)",
                surface("sin(x) * cos(y)", -Math.PI, Math.PI, -Math.PI, Math.PI)));
        list.add(new Preset("双曲抛物面（马鞍面）：z = (x^2 - y^2) / 4",
                surface("(x^2 - y^2) / 4", -4.0, 4.0, -4.0, 4.0)));
        list.add(new Preset("高斯调制双峰面：z = exp(-(x^2+y^2)/5)*cos(1.5*x)*cos(1.5*y)",
                surface("exp(-(x^2 + y^2)/5) * cos(1.5*x) * cos(1.5*y)", -4.0, 4.0, -4.0, 4.0)));
        list.add(new Preset("旋转抛物面（碗状）：z = (x^2 + y^2) / 6",
                surface("(x^2 + y^2) / 6", -4.0, 4.0, -4.0, 4.0)));
        list.add(new Preset("衰减同心涟漪：z = cos(2*sqrt(x^2+y^2))*exp(-0.18*sqrt(x^2+y^2))",
                new Function3DConfig(
                        "cos(2*sqrt(x^2 + y^2)) * exp(-0.18*sqrt(x^2 + y^2))",
                        -6.0, 6.0, -6.0, 6.0, true, -1.0, 1.0,
                        30, 38.0, 30.0, ColorMode.SPECTRUM, true, true, true)));
        list.add(new Preset("猴鞍面（Monkey Saddle）：z = (x^3 - 3*x*y^2) / 10",
                surface("(x^3 - 3*x*y^2) / 10", -3.0, 3.0, -3.0, 3.0)));
        list.add(new Preset("四叶交叉起伏面：z = sin(x * y / 2)",
                surface("sin(x * y / 2)", -4.0, 4.0, -4.0, 4.0)));
        return Collections.unmodifiableList(list);
    }

    private static double normalizeYaw(double yaw) {
        if (Double.isNaN(yaw) || Double.isInfinite(yaw)) {
            return 38.0;
        }
        double r = yaw % 360.0;
        if (r > 180.0) {
            r -= 360.0;
        } else if (r < -180.0) {
            r += 360.0;
        }
        return r;
    }

    public String getExpression() {
        return expression;
    }

    public MathExpression getCompiled() {
        return compiled;
    }

    public double getMinX() {
        return minX;
    }

    public double getMaxX() {
        return maxX;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public boolean isAutoZRange() {
        return autoZRange;
    }

    public double getMinZ() {
        return minZ;
    }

    public double getMaxZ() {
        return maxZ;
    }

    public int getGridSteps() {
        return gridSteps;
    }

    public double getYawDegrees() {
        return yawDegrees;
    }

    public double getPitchDegrees() {
        return pitchDegrees;
    }

    public ColorMode getColorMode() {
        return colorMode;
    }

    public boolean isShowAxesBox() {
        return showAxesBox;
    }

    public boolean isShowTicks() {
        return showTicks;
    }

    public boolean isShowFormula() {
        return showFormula;
    }

    public String getFormulaLabel() {
        return "z = " + expression;
    }

    /** 返回调整观察角度后的新配置对象。 */
    public Function3DConfig withAngles(double newYawDegrees, double newPitchDegrees) {
        return new Function3DConfig(expression, minX, maxX, minY, maxY,
                autoZRange, minZ, maxZ,
                gridSteps, newYawDegrees, newPitchDegrees,
                colorMode, showAxesBox, showTicks, showFormula);
    }

    /** 返回切换着色模式后的新配置对象。 */
    public Function3DConfig withColorMode(ColorMode newColorMode) {
        return new Function3DConfig(expression, minX, maxX, minY, maxY,
                autoZRange, minZ, maxZ,
                gridSteps, yawDegrees, pitchDegrees,
                newColorMode, showAxesBox, showTicks, showFormula);
    }

    /** 返回切换是否显示 X/Y/Z 轴范围与刻度后的新配置对象。 */
    public Function3DConfig withShowTicks(boolean newShowTicks) {
        return new Function3DConfig(expression, minX, maxX, minY, maxY,
                autoZRange, minZ, maxZ,
                gridSteps, yawDegrees, pitchDegrees,
                colorMode, showAxesBox, newShowTicks, showFormula);
    }

    /** 返回自定义 Z 轴范围后的新配置对象。 */
    public Function3DConfig withZRange(boolean newAutoZ, double newMinZ, double newMaxZ) {
        return new Function3DConfig(expression, minX, maxX, minY, maxY,
                newAutoZ, newMinZ, newMaxZ,
                gridSteps, yawDegrees, pitchDegrees,
                colorMode, showAxesBox, showTicks, showFormula);
    }
}
