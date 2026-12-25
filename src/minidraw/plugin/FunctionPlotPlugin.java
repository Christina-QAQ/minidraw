package minidraw.plugin;

import minidraw.controller.DrawingController;
import minidraw.shape.Function2DConfig;
import minidraw.shape.Function2DShape;
import minidraw.shape.Function3DConfig;
import minidraw.shape.Function3DShape;
import minidraw.shape.LineStyle;
import minidraw.shape.Point3D;
import minidraw.shape.ShapeFactory;
import minidraw.shape.ShapeStyle;
import minidraw.shape.Stroke3D;

import java.awt.Color;

/**
 * 内置函数绘图展板插件：一键在画布上生成二维显函数、二维参数爱心曲线与三维墨西哥帽曲面示例。
 *
 * <p>既便于课堂演示二维/三维函数绘图能力，也可配合撤销/重做与右键拖拽旋转视角。</p>
 */
public class FunctionPlotPlugin implements MiniDrawPlugin {

    @Override
    public String getName() {
        return "函数绘图展板";
    }

    @Override
    public void install(final MiniDrawContext context) {
        context.addMenuAction("生成二维+三维函数示例", new Runnable() {
            @Override
            public void run() {
                generateShowcase(context);
            }
        });
    }

    private void generateShowcase(MiniDrawContext context) {
        DrawingController controller = context.getController();
        int width = Math.max(640, context.getCanvasPanel().getCanvasWidth());
        int height = Math.max(420, context.getCanvasPanel().getCanvasHeight());

        // 1. 左上：二维谐波叠加积分曲线 y = sin(x) + 0.5*cos(3*x)
        Function2DConfig waveCfg = Function2DConfig.cartesian(
                "sin(x) + 0.5*cos(3*x)", -2 * Math.PI, 2 * Math.PI);
        ShapeStyle waveStyle = new ShapeStyle(new Color(0x1976D2), 3, LineStyle.SOLID, true, 24);
        Function2DShape wave2D = ShapeFactory.createFunction2D(
                (int) (width * 0.04), (int) (height * 0.06), waveStyle, waveCfg);
        wave2D.extendTo((int) (width * 0.47), (int) (height * 0.48));
        controller.commitShape(wave2D);

        // 2. 左下：二维参数方程爱心曲线
        Function2DConfig heartCfg = new Function2DConfig(
                Function2DConfig.Mode.PARAMETRIC,
                "16*sin(t)^3",
                "13*cos(t) - 5*cos(2*t) - 2*cos(3*t) - cos(4*t)",
                0.0, 2 * Math.PI, true, -18.0, 18.0, 480, true, true);
        ShapeStyle heartStyle = new ShapeStyle(new Color(0xD32F2F), 3, LineStyle.SOLID, true, 24);
        Function2DShape heart2D = ShapeFactory.createFunction2D(
                (int) (width * 0.04), (int) (height * 0.53), heartStyle, heartCfg);
        heart2D.extendTo((int) (width * 0.47), (int) (height * 0.94));
        controller.commitShape(heart2D);

        // 3. 右侧大幅：三维墨西哥帽水波纹曲面 z = sinc(sqrt(x^2 + y^2)) + 曲面上的 3D 螺旋笔迹
        Function3DConfig surfaceCfg = Function3DConfig.surface(
                "sinc(sqrt(x^2 + y^2))", -8.0, 8.0, -8.0, 8.0);
        ShapeStyle surfaceStyle = new ShapeStyle(new Color(0x1565C0), 2, LineStyle.SOLID, true, 24);
        Function3DShape surface3D = ShapeFactory.createFunction3D(
                (int) (width * 0.50), (int) (height * 0.06), surfaceStyle, surfaceCfg);
        surface3D.extendTo((int) (width * 0.96), (int) (height * 0.94));
        addSampleSpiralStrokeOnSurface(surface3D);
        controller.commitShape(surface3D);

        context.showStatus("已生成 2D/3D 函数展板（选「三维画笔 B」可在曲面上画画，右键或 M 工具拖动可 360° 旋转视角）");
    }

    /** 在三维墨西哥帽曲面上生成一条贴合曲面起伏的 3D 螺旋手绘笔迹示例。 */
    public static void addSampleSpiralStrokeOnSurface(Function3DShape surface3D) {
        ShapeStyle strokeStyle = new ShapeStyle(new Color(0xFF1744), 3, LineStyle.SOLID, false, 24);
        Stroke3D spiral = null;
        int samples = 90;
        for (int i = 0; i <= samples; i++) {
            double t = i / (double) samples;
            double angle = t * 3.2 * Math.PI;
            double radius = 0.12 + 0.78 * t;
            double nx = radius * Math.cos(angle);
            double ny = radius * Math.sin(angle);
            // 对应 x, y ∈ [-8, 8] 上的 z = sinc(sqrt(x^2+y^2))
            double rWorld = Math.hypot(nx * 8.0, ny * 8.0);
            double z = rWorld < 1e-9 ? 1.0 : Math.sin(rWorld) / rWorld;
            // 归一化到 [-0.82, 0.82]
            double zMin = -0.2172;
            double zMax = 1.0;
            double nz = -0.82 + 1.64 * ((z - zMin) / (zMax - zMin));
            Point3D pt = new Point3D(nx, ny, nz);
            if (spiral == null) {
                spiral = new Stroke3D(pt, strokeStyle, true);
            } else {
                spiral.addPoint(pt);
            }
        }
        if (spiral != null) {
            surface3D.addStroke3D(spiral);
        }
    }
}
