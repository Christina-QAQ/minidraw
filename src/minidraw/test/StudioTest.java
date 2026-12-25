package minidraw.test;

import minidraw.controller.DrawingController;
import minidraw.io.*;
import minidraw.shape.*;
import minidraw.ui.CanvasPanel;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;

public final class StudioTest {
    private static int checks;
    private static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        List<MyShape> shapes=new ArrayList<>();
        ShapeStyle style=ShapeStyle.of(Color.BLUE,3);
        for(ToolType t:ToolType.values()) {
            if(!t.canDragCreate() || t==ToolType.FUNCTION_2D || t==ToolType.FUNCTION_3D) continue;
            MyShape s=ShapeFactory.create(t,140,90,style);
            s.extendTo(22,34); shapes.add(s);
        }
        shapes.add(new TextShape(21,70,"三角函数 π",style));
        Function2DShape a=new Function2DShape(12,12,style,Function2DConfig.cartesian("sin(x)",-6,6));
        a.extendTo(460,220);
        a.setCurves(Arrays.asList(new Function2DShape.Curve("cos(x)",Color.RED,true),
                new Function2DShape.Curve("x^3",Color.GREEN,false)));
        a.setPrimaryHidden(true);
        shapes.add(a);
        Function3DShape b=new Function3DShape(0,250,style);
        b.extendTo(440,510);
        b.addStroke3D(Stroke3D.createGeometry3D(ToolType.ARROW,180,330,250,385,style,Brush3DMode.VIEW_PLANE,0,b));
        shapes.add(b);
        for(Function2DConfig.Preset p:Function2DConfig.presets()) {
            Function2DShape s=new Function2DShape(10,20,style,p.getConfig());
            s.extendTo(180,240); s.setVisible(false); shapes.add(s);
        }
        for(Function3DConfig.Preset p:Function3DConfig.presets()) {
            Function3DShape s=new Function3DShape(10,20,style,p.getConfig());
            s.extendTo(180,240); s.setVisible(false); shapes.add(s);
        }
        Path file=Files.createTempFile("MiniDraw-", ".minidraw");
        try {
            new ProjectFile(shapes,1.5,13,-21,true,true,false).save(file);
            ProjectFile restored=ProjectFile.load(file);
            List<MyShape> copy=restored.restore();
            check(restored.zoom==1.5 && restored.panX==13 && restored.panY==-21 && restored.grid && !restored.coordinates,"view");
            check(copy.size()==shapes.size(),"size");
            for(int i=0;i<copy.size();i++) {
                MyShape s=shapes.get(i),d=copy.get(i);
                check(s.getToolType()==d.getToolType() && s.getBounds().equals(d.getBounds())
                        && s.isVisible()==d.isVisible() && s.getStyle().equals(d.getStyle()),"object "+i);
            }
            Function3DShape c=(Function3DShape)copy.get(shapes.indexOf(b));
            check(!c.getStrokes3D().get(0).getExtraPaths().isEmpty(),"arrow paths");
            Function2DShape f=(Function2DShape)copy.get(shapes.indexOf(a));
            check(f.isPrimaryHidden(),"primary visibility");
            check(f.getCurves().size()==2 && !f.getCurves().get(1).visible,"shared graph");
            check(Arrays.equals(pixels(shapes),pixels(copy)),"render round trip");
            BufferedImage hd=ImageExporter.render(copy,new Rectangle(0,0,250,150),4);
            check(hd.getWidth()==1000 && hd.getHeight()==600,"4x");
            f.setVisible(false);
            check(Arrays.equals(pixels(Collections.singletonList(f)),pixels(Collections.emptyList())),"hidden");
            Files.write(file,"{\"version\":999}".getBytes("UTF-8"));
            try { ProjectFile.load(file); throw new AssertionError("invalid version"); }
            catch(java.io.IOException expected) { checks++; }
        } finally { Files.deleteIfExists(file); }
        SwingUtilities.invokeAndWait(()->interaction(a));
        System.out.println("StudioTest OK  "+checks);
    }

    private static int[] pixels(List<MyShape> list) {
        return ImageExporter.renderImage(list,500,530).getRGB(0,0,500,530,null,0,500);
    }

    private static void interaction(Function2DShape a) {
        DrawingController m=new DrawingController();
        m.setTool(ToolType.SELECT); m.commitShape(a);
        CanvasPanel p=new CanvasPanel(m); p.setSize(850,600);
        event(p,MouseEvent.MOUSE_PRESSED,200,80,1); event(p,MouseEvent.MOUSE_RELEASED,200,80,1);
        check(p.getSelectedShape()==a,"selection");
        event(p,MouseEvent.MOUSE_PRESSED,464,224,1);
        event(p,MouseEvent.MOUSE_DRAGGED,520,260,0);
        event(p,MouseEvent.MOUSE_RELEASED,520,260,1);
        check(a.getEndX()==520,"resize");
        m.undo(); check(a.getEndX()==460,"undo resize");
        m.redo(); check(a.getEndX()==520,"redo resize");
        p.dispatchEvent(new MouseWheelEvent(p,MouseEvent.MOUSE_WHEEL,1,0,0,0,0,false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL,1,-4));
        event(p,MouseEvent.MOUSE_PRESSED,20,20,2);
        event(p,MouseEvent.MOUSE_DRAGGED,40,40,0);
        event(p,MouseEvent.MOUSE_RELEASED,40,40,2);
        event(p,MouseEvent.MOUSE_PRESSED,710,290,1);
        event(p,MouseEvent.MOUSE_RELEASED,710,290,1);
        check(p.getSelectedShape()==a,"zoom/pan hit test");
        m.change("hidden",()->a.setVisible(false),()->a.setVisible(true));
        check(p.shapeAt(100,90)==null,"hidden hit test");
        m.undo(); check(p.shapeAt(100,90)==a,"visibility undo");
        m.replaceDocument(Collections.emptyList());
        check(m.getShapeCount()==0 && !m.canUndo() && !m.canRedo() && !p.hasSelection(),"reset");
    }

    private static void event(CanvasPanel p,int id,int x,int y,int b) {
        p.dispatchEvent(new MouseEvent(p,id,1,0,x,y,1,false,b));
    }
}
