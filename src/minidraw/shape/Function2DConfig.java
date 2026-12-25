package minidraw.shape;

import minidraw.math.MathExpression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 二维函数绘图配置（不可变值对象）。
 *
 * <p>支持三种二维数学曲线模式：</p>
 * <ul>
 *   <li>{@link Mode#CARTESIAN}：直角坐标显函数 {@code y = f(x)}；</li>
 *   <li>{@link Mode#POLAR}：极坐标函数 {@code r = f(t)}（其中 {@code t} 或 {@code theta} 为极角）；</li>
 *   <li>{@link Mode#PARAMETRIC}：参数方程 {@code x = f(t), y = g(t)}。</li>
 * </ul>
 */
public final class Function2DConfig {

    /** 二维函数坐标系模式。 */
    public enum Mode {
        CARTESIAN("直角坐标 y = f(x)"),
        POLAR("极坐标 r = f(t)"),
        PARAMETRIC("参数方程 x(t), y(t)");

        private final String displayName;

        Mode(String displayName) {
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

    /** 内置二维经典函数预设。 */
    public static final class Preset {
        private final String name;
        private final Function2DConfig config;

        public Preset(String name, Function2DConfig config) {
            this.name = name;
            this.config = config;
        }

        public String getName() {
            return name;
        }

        public Function2DConfig getConfig() {
            return config;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final int MIN_SAMPLES = 40;
    public static final int MAX_SAMPLES = 2000;
    public static final int DEFAULT_SAMPLES = 400;

    private final Mode mode;
    private final String primaryExpression;
    private final String secondaryExpression;
    private final MathExpression primaryCompiled;
    private final MathExpression secondaryCompiled;
    private final double minVar;
    private final double maxVar;
    private final boolean autoYRange;
    private final double minY;
    private final double maxY;
    private final int sampleCount;
    private final boolean showAxes;
    private final boolean showFormula;

    public Function2DConfig(Mode mode,
                            String primaryExpression,
                            String secondaryExpression,
                            double minVar,
                            double maxVar,
                            boolean autoYRange,
                            double minY,
                            double maxY,
                            int sampleCount,
                            boolean showAxes,
                            boolean showFormula) {
        if (mode == null) {
            throw new IllegalArgumentException("二维函数模式不能为空");
        }
        if (Double.isNaN(minVar) || Double.isNaN(maxVar)
                || Double.isInfinite(minVar) || Double.isInfinite(maxVar)
                || minVar >= maxVar) {
            throw new IllegalArgumentException("自变量区间必须满足 min < max");
        }
        if (!autoYRange && (Double.isNaN(minY) || Double.isNaN(maxY)
                || Double.isInfinite(minY) || Double.isInfinite(maxY) || minY >= maxY)) {
            throw new IllegalArgumentException("纵坐标区间必须满足 minY < maxY");
        }
        this.mode = mode;
        this.primaryCompiled = MathExpression.compile(primaryExpression);
        this.primaryExpression = this.primaryCompiled.getSource();
        if (mode == Mode.PARAMETRIC) {
            this.secondaryCompiled = MathExpression.compile(secondaryExpression);
            this.secondaryExpression = this.secondaryCompiled.getSource();
        } else {
            this.secondaryCompiled = null;
            this.secondaryExpression = secondaryExpression == null ? "" : secondaryExpression.trim();
        }
        this.minVar = minVar;
        this.maxVar = maxVar;
        this.autoYRange = autoYRange;
        this.minY = autoYRange ? -2.0 : minY;
        this.maxY = autoYRange ? 2.0 : maxY;
        this.sampleCount = Math.max(MIN_SAMPLES, Math.min(MAX_SAMPLES, sampleCount));
        this.showAxes = showAxes;
        this.showFormula = showFormula;
    }

    /** 默认二维函数配置：y = sin(x) + 0.5*cos(3*x)，x ∈ [-2π, 2π]。 */
    public static Function2DConfig defaultConfig() {
        return cartesian("sin(x) + 0.5*cos(3*x)", -2 * Math.PI, 2 * Math.PI);
    }

    /** 快捷创建直角坐标显函数 y = f(x) 配置（自动缩放 Y 轴）。 */
    public static Function2DConfig cartesian(String expr, double minX, double maxX) {
        return new Function2DConfig(Mode.CARTESIAN, expr, "",
                minX, maxX, true, -2.0, 2.0, DEFAULT_SAMPLES, true, true);
    }

    /** 快捷创建极坐标函数 r = f(t) 配置。 */
    public static Function2DConfig polar(String rExpr, double minT, double maxT) {
        return new Function2DConfig(Mode.POLAR, rExpr, "",
                minT, maxT, true, -2.0, 2.0, DEFAULT_SAMPLES, true, true);
    }

    /** 快捷创建参数方程 x = f(t), y = g(t) 配置。 */
    public static Function2DConfig parametric(String xExpr, String yExpr, double minT, double maxT) {
        return new Function2DConfig(Mode.PARAMETRIC, xExpr, yExpr,
                minT, maxT, true, -2.0, 2.0, DEFAULT_SAMPLES, true, true);
    }

    /** 返回内置的 11 种经典二维函数预设列表。 */
    public static List<Preset> presets() {
        List<Preset> list = new ArrayList<Preset>();
        list.add(new Preset("谐波叠加：y = sin(x) + 0.5*cos(3*x)",
                cartesian("sin(x) + 0.5*cos(3*x)", -2 * Math.PI, 2 * Math.PI)));
        list.add(new Preset("标准正弦波：y = sin(x)",
                cartesian("sin(x)", -2 * Math.PI, 2 * Math.PI)));
        list.add(new Preset("阻尼衰减振荡：y = exp(-0.25*x) * cos(3*x)",
                cartesian("exp(-0.25*x) * cos(3*x)", 0.0, 4 * Math.PI)));
        list.add(new Preset("抽样函数（Sinc）：y = sinc(x)",
                cartesian("sinc(x)", -4 * Math.PI, 4 * Math.PI)));
        list.add(new Preset("三次多项式：y = 0.2*x^3 - x",
                cartesian("0.2*x^3 - x", -3.2, 3.2)));
        list.add(new Preset("高斯钟形曲线：y = exp(-x^2 / 2)",
                cartesian("exp(-x^2 / 2)", -4.0, 4.0)));
        list.add(new Preset("反比例函数（自动断渐近线）：y = 1 / x",
                new Function2DConfig(Mode.CARTESIAN, "1 / x", "",
                        -5.0, 5.0, false, -5.0, 5.0, 500, true, true)));
        list.add(new Preset("极坐标 · 心形线：r = 1 - sin(t)",
                polar("1 - sin(t)", 0.0, 2 * Math.PI)));
        list.add(new Preset("极坐标 · 四叶玫瑰线：r = cos(2*t)",
                polar("cos(2*t)", 0.0, 2 * Math.PI)));
        list.add(new Preset("极坐标 · 蝴蝶曲线：r = exp(sin(t)) - 2*cos(4*t)",
                new Function2DConfig(Mode.POLAR, "exp(sin(t)) - 2*cos(4*t) + sin((2*t-pi)/24)^5", "",
                        0.0, 4 * Math.PI, true, -3.0, 3.0, 720, true, true)));
        list.add(new Preset("参数方程 · 经典爱心曲线",
                new Function2DConfig(Mode.PARAMETRIC,
                        "16*sin(t)^3",
                        "13*cos(t) - 5*cos(2*t) - 2*cos(3*t) - cos(4*t)",
                        0.0, 2 * Math.PI, true, -18.0, 18.0, 500, true, true)));
        list.add(new Preset("参数方程 · 利萨如图形：x = sin(3*t), y = sin(4*t)",
                parametric("sin(3*t)", "sin(4*t)", 0.0, 2 * Math.PI)));
        return Collections.unmodifiableList(list);
    }

    public Mode getMode() {
        return mode;
    }

    public String getPrimaryExpression() {
        return primaryExpression;
    }

    public String getSecondaryExpression() {
        return secondaryExpression;
    }

    public MathExpression getPrimaryCompiled() {
        return primaryCompiled;
    }

    public MathExpression getSecondaryCompiled() {
        return secondaryCompiled;
    }

    public double getMinVar() {
        return minVar;
    }

    public double getMaxVar() {
        return maxVar;
    }

    public boolean isAutoYRange() {
        return autoYRange;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public int getSampleCount() {
        return sampleCount;
    }

    public boolean isShowAxes() {
        return showAxes;
    }

    public boolean isShowFormula() {
        return showFormula;
    }

    /** 返回用于在画布左上角展示的公式说明文本。 */
    public String getFormulaLabel() {
        switch (mode) {
            case POLAR:
                return "r(t) = " + primaryExpression;
            case PARAMETRIC:
                return "x=" + primaryExpression + ", y=" + secondaryExpression;
            case CARTESIAN:
            default:
                return "y = " + primaryExpression;
        }
    }

    public Function2DConfig withShowAxes(boolean newShowAxes) {
        return new Function2DConfig(mode, primaryExpression, secondaryExpression,
                minVar, maxVar, autoYRange, minY, maxY, sampleCount, newShowAxes, showFormula);
    }

    public Function2DConfig withShowFormula(boolean newShowFormula) {
        return new Function2DConfig(mode, primaryExpression, secondaryExpression,
                minVar, maxVar, autoYRange, minY, maxY, sampleCount, showAxes, newShowFormula);
    }
}
