package minidraw.io;

import com.google.gson.*;
import minidraw.shape.*;
import java.awt.Color;
import java.awt.Point;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Versioned data only. Restore shapes through their normal validating constructors. */
public final class ProjectFile {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private int version;
    private List<Item> objects;
    public double zoom, panX, panY;
    public boolean grid, ticks, coordinates;
    public minidraw.ui.GraphBook graph;
    public boolean graphMode;
    private static final long MAX_SIZE = 64L << 20;

    public ProjectFile(List<MyShape> shapes, double zoom, double x, double y,
                       boolean grid, boolean ticks, boolean coordinates) {
        version = 1;
        objects = new ArrayList<>();
        for (MyShape shape : shapes) objects.add(new Item(shape));
        this.zoom = zoom;
        panX = x;
        panY = y;
        this.grid = grid;
        this.ticks = ticks;
        this.coordinates = coordinates;
    }

    public void save(Path path) throws IOException {
        Path tmp = Files.createTempFile(path.toAbsolutePath().getParent(), ".minidraw-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                JSON.toJson(this, out);
            }
            if (Files.size(tmp) > MAX_SIZE) throw new IOException("工程超过 64 MB");
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(tmp); }
    }

    public static ProjectFile load(Path path) throws IOException {
        if (Files.size(path) > MAX_SIZE) throw new IOException("工程超过 64 MB");
        try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            ProjectFile p = JSON.fromJson(in, ProjectFile.class);
            if (p == null || p.version != 1 || p.objects == null || !(p.zoom >= .05 && p.zoom <= 8)
                    || !Double.isFinite(p.panX) || !Double.isFinite(p.panY))
                throw new IOException("无法识别工程版本或视图");
            return p;
        } catch (RuntimeException e) { throw new IOException("工程格式错误", e); }
    }

    public List<MyShape> restore() throws IOException {
        List<MyShape> shapes = new ArrayList<>();
        try {
            for (Item item : objects) shapes.add(item.restore());
        } catch (RuntimeException | StackOverflowError e) {
            throw new IOException("图形数据无效，已保留当前画布", e);
        }
        return shapes;
    }

    private static class Style {
        int rgb, width, font;
        LineStyle line;
        boolean filled;
        Style(ShapeStyle s) {
            rgb=s.getColor().getRGB(); width=s.getStrokeWidth(); font=s.getFontSize();
            line=s.getLineStyle(); filled=s.isFilled();
        }
        ShapeStyle style() { return new ShapeStyle(new Color(rgb,true),width,line,filled,font); }
    }

    private static final class Ink extends Style {
        ToolType tool;
        List<Point3D> points;
        List<List<Point3D>> paths;
        boolean snapped, closed;
        Ink(Stroke3D s) {
            super(s.getStyle());
            tool=s.getToolType(); points=s.getPoints(); paths=s.getExtraPaths();
            snapped=s.isSurfaceSnapped(); closed=s.isClosed();
        }
        Stroke3D stroke() {
            for (Point3D p : points) Objects.requireNonNull(p);
            for (List<Point3D> path : paths) for (Point3D p : path) Objects.requireNonNull(p);
            return new Stroke3D(tool,points,paths,style(),snapped,closed);
        }
    }

    private static final class Series {
        String formula;
        int rgb;
        boolean visible;
        Series(Function2DShape.Curve c) { formula=c.formula; rgb=c.color.getRGB(); visible=c.visible; }
    }

    private static final class Item extends Style {
        ToolType kind;
        boolean hidden, primaryHidden;
        int x,y,endX,endY;
        String text, expr, secondary;
        List<int[]> points;
        List<Ink> ink;
        List<Series> curves;
        Function2DConfig.Mode mode;
        Function3DConfig.ColorMode palette;
        double x1,x2,y1,y2,z1,z2,yaw,pitch;
        boolean auto,axes,ticks,label;
        int samples;

        Item(MyShape s) {
            super(s.getStyle());
            kind=s.getToolType(); hidden=!s.isVisible();
            if (s instanceof TextShape) {
                TextShape a=(TextShape)s;
                x=a.getX(); y=a.getY(); text=a.getText();
            } else if (s instanceof FreehandShape) {
                points=new ArrayList<>();
                for (Point p : ((FreehandShape)s).getPoints()) points.add(new int[]{p.x,p.y});
            } else {
                BoundedShape a=(BoundedShape)s;
                x=a.getStartX(); y=a.getStartY(); endX=a.getEndX(); endY=a.getEndY();
            }
            if (s instanceof Function2DShape) {
                Function2DShape plot=(Function2DShape)s;
                Function2DConfig c=plot.getConfig();
                expr=c.getPrimaryExpression(); secondary=c.getSecondaryExpression(); mode=c.getMode();
                x1=c.getMinVar(); x2=c.getMaxVar(); y1=c.getMinY(); y2=c.getMaxY();
                auto=c.isAutoYRange(); axes=c.isShowAxes(); label=c.isShowFormula(); samples=c.getSampleCount();
                primaryHidden=plot.isPrimaryHidden();
                curves=new ArrayList<>();
                for (Function2DShape.Curve curve : plot.getCurves()) curves.add(new Series(curve));
            } else if (s instanceof Function3DShape) {
                Function3DShape plot=(Function3DShape)s;
                Function3DConfig c=plot.getConfig();
                expr=c.getExpression(); palette=c.getColorMode(); yaw=c.getYawDegrees(); pitch=c.getPitchDegrees();
                x1=c.getMinX(); x2=c.getMaxX(); y1=c.getMinY(); y2=c.getMaxY(); z1=c.getMinZ(); z2=c.getMaxZ();
                auto=c.isAutoZRange(); axes=c.isShowAxesBox(); ticks=c.isShowTicks();
                label=c.isShowFormula(); samples=c.getGridSteps();
                ink=new ArrayList<>();
                for (Stroke3D stroke : plot.getStrokes3D()) ink.add(new Ink(stroke));
            }
        }

        MyShape restore() {
            MyShape s;
            switch (kind) {
                case TEXT: s=new TextShape(x,y,text,style()); break;
                case FREEHAND: case ERASER:
                    s=ShapeFactory.create(kind,points.get(0)[0],points.get(0)[1],style());
                    for (int i=1;i<points.size();i++) s.extendTo(points.get(i)[0],points.get(i)[1]);
                    break;
                case FUNCTION_2D:
                    Function2DShape a=new Function2DShape(x,y,style(),new Function2DConfig(mode,
                            expr,secondary,x1,x2,auto,y1,y2,samples,axes,label));
                    List<Function2DShape.Curve> list=new ArrayList<>();
                    for (Series c : curves) list.add(new Function2DShape.Curve(c.formula,new Color(c.rgb,true),c.visible));
                    a.setCurves(list);
                    a.setPrimaryHidden(primaryHidden);
                    s=a; break;
                case FUNCTION_3D:
                    Function3DShape b=new Function3DShape(x,y,style(),new Function3DConfig(expr,
                            x1,x2,y1,y2,auto,z1,z2,samples,yaw,pitch,palette,axes,ticks,label));
                    for (Ink stroke : ink) b.addStroke3D(stroke.stroke());
                    s=b; break;
                default: s=ShapeFactory.create(kind,x,y,style());
            }
            if (s instanceof BoundedShape) s.extendTo(endX,endY);
            s.setVisible(!hidden);
            return s;
        }
    }
}
