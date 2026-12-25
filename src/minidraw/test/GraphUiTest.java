package minidraw.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.List;
import java.io.File;

/** Runs on a graphics-capable desktop using an off-screen window. */
public final class GraphUiTest {
    static <T> List<T> find(Container root,Class<T> type) {
        List<T> list=new ArrayList<>();
        for(Component c:root.getComponents()){
            if(type.isInstance(c))list.add(type.cast(c));
            if(c instanceof Container)list.addAll(find((Container)c,type));
        }
        return list;
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void preview(MainFrame f,String name) {
        f.validate();
        JRootPane root=f.getRootPane();
        BufferedImage img=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        try{root.paint(g);ImageIO.write(img,"png",new File("docs/"+name+".png"));}
        catch(Exception ex){throw new AssertionError(ex);}
        finally{g.dispose();}
    }
    public static void main(String[] args)throws Exception {
        SwingUtilities.invokeAndWait(()->{
            Studio.theme(false);
            MainFrame f=new MainFrame();
            try{
                f.setSize(940,650);f.addNotify();f.validate();
                GraphPanel p=f.graph;
                check(f.isGraphMode()&&p.plane.getWidth()>440);
                List<FormulaField> fields=find(p,FormulaField.class);
                check(fields.size()==3);
                fields.get(0).setText("f(x)=a*x");
                check(p.book.rows.get(0).y(4)==8);
                find(p,JSlider.class).get(2).setValue(800);
                check(p.book.rows.get(0).y(4)==12);
                fields.get(2).postActionEvent();
                check(p.book.rows.size()==4);
                p.load(GraphBook.of("x^2+y^2≤16","y=x/2+1","(2,2)"));
                p.select(1);
                preview(f,"graph-circle");
                f.graphMode(false);f.showDemo();check(f.getController().getShapeCount()==2);
                f.graphMode(true);check(p.book.rows.size()==3);
                p.load(GraphBook.of("y=sin(x)","y=cos(x)"));
                p.book.piX=true;p.book.stepX=Math.PI/2;p.book.sx=p.book.sy=94;
                p.select(0);f.setSize(1300,760);
                preview(f,"graph-pi");
                f.setSize(1440,910);
                p.load(GraphBook.of(""));
                FormulaField paste=find(p,FormulaField.class).get(0);
                String input="x^2+y^2+z^2<=16\r\nz>=0\r\n(1,2,3)";
                check(paste.getTransferHandler().importData(paste,new java.awt.datatransfer.StringSelection(input)));
                check(p.book.rows.size()==3&&p.book.space&&p.book.rows.get(0).region!=null);
                check(Boolean.TRUE.equals(p.book.inRegion(1,2,3)));
                check(Boolean.FALSE.equals(p.book.inRegion(1,2,-3)));
                JComboBox op=find(p,JComboBox.class).stream().filter(c->c.getSelectedItem()==GraphBook.Combine.INTERSECTION).findFirst().get();
                op.setSelectedItem(GraphBook.Combine.UNION);
                check(Boolean.TRUE.equals(p.book.inRegion(1,2,-3)));
                JComboBox section=find(p,JComboBox.class).stream().filter(c->"不剖切".equals(c.getSelectedItem())).findFirst().get();
                section.setSelectedIndex(3);
                JSlider location=find(p,JSlider.class).stream().filter(s->s.getMaximum()==200).findFirst().get();
                location.setValueIsAdjusting(true);location.setValue(69);location.setValue(120);location.setValueIsAdjusting(false);
                check(p.book.cutPosition==.6&&p.book.cutAxis==3);
                check(p.plane.image(2).getWidth()==p.plane.getWidth()*2);
                for(int i=0;i<4;i++)p.getActionMap().get("control Z").actionPerformed(null);
                check(p.book.rows.size()==1&&p.book.rows.get(0).text.isEmpty());
                FormulaField typed=find(p,FormulaField.class).get(0);
                for(char c:"x^2+y^2+z^2<=16".toCharArray())
                    typed.processKeyEvent(new java.awt.event.KeyEvent(typed,java.awt.event.KeyEvent.KEY_TYPED,1,0,0,c));
                check(p.book.space&&p.book.rows.get(0).region.contains(0,4,0));
                for(int i=0;i<5;i++){
                    p.load(GraphBook.solidExample(i));
                    preview(f,"space-solid"+i);
                }
                p.load(GraphBook.solidExample(2));
                double originalLeft=p.book.left;
                p.plane.zoomAt(1.65,1.65,p.plane.getWidth()/2,p.plane.getHeight()/2);
                check(p.book.zoom3==1.65&&p.book.left==originalLeft);
                p.book.orthographic=true;
                for(int id:new int[]{java.awt.event.MouseEvent.MOUSE_PRESSED,java.awt.event.MouseEvent.MOUSE_DRAGGED,
                        java.awt.event.MouseEvent.MOUSE_RELEASED}){
                    int dx=id==java.awt.event.MouseEvent.MOUSE_PRESSED?0:63;
                    p.plane.dispatchEvent(new java.awt.event.MouseEvent(p.plane,id,2,java.awt.event.InputEvent.SHIFT_DOWN_MASK,
                            300+dx,260,1,false,java.awt.event.MouseEvent.BUTTON1));
                }
                check(p.book.panX>.04&&p.book.yaw==30);
                preview(f,"space-detail");
                check(p.plane.image(1).getWidth()==p.plane.getWidth());
                CameraAxes triad=find(p,CameraAxes.class).get(0);
                check(triad.isVisible()&&triad.contains(52,18));
                triad.dispatchEvent(new java.awt.event.MouseEvent(triad,
                        java.awt.event.MouseEvent.MOUSE_PRESSED,2,0,52,18,1,false,java.awt.event.MouseEvent.BUTTON1));
                check(p.book.pitch==90&&p.book.yaw==0);
                preview(f,"space-top");
                JButton play=find(p.plane,JButton.class).stream().filter(m->"▶".equals(m.getText())).findFirst().get();
                play.doClick();check("Ⅱ".equals(play.getText()));
                play.doClick();check("▶".equals(play.getText()));
                p.plane.home();
                check(p.book.panX==0&&p.book.panY==0&&p.book.zoom3==1&&p.book.left==originalLeft);
                p.plane.dispatchEvent(new java.awt.event.MouseWheelEvent(p.plane,java.awt.event.MouseEvent.MOUSE_WHEEL,
                        4,java.awt.event.InputEvent.CTRL_DOWN_MASK,180,100,0,false,
                        java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL,1,-1));
                check(p.book.left>originalLeft&&p.book.zoom3==1);
                p.load(GraphBook.layers());
                preview(f,"space-layers");
                JSlider opacity=find(p,JSlider.class).stream().filter(s->s.getMaximum()==100).findFirst().get();
                opacity.setValueIsAdjusting(true);opacity.setValue(30);opacity.setValue(41);opacity.setValueIsAdjusting(false);
                check(p.book.rows.get(0).opacity==41&&p.book.rows.get(1).opacity==45);
                p.getActionMap().get("control Z").actionPerformed(null);
                check(p.book.rows.get(0).opacity==88);
                p.getActionMap().get("control Y").actionPerformed(null);
                check(p.book.rows.get(0).opacity==41);
                int rgb=p.book.rows.get(1).rgb;
                find(p.surfaceOptions(0),JButton.class).get(3).doClick();
                check(p.book.rows.get(0).rgb==0x6042a6&&p.book.rows.get(1).rgb==rgb);
                find(p.surfaceOptions(1),JRadioButtonMenuItem.class).get(2).doClick();
                check(p.book.rows.get(1).surfaceStyle==GraphBook.SurfaceStyle.WIRE);
                find(p.surfaceOptions(1),JMenuItem.class).stream().filter(m->"仅显示此项".equals(m.getText())).findFirst().get().doClick();
                check(p.book.rows.stream().filter(GraphBook.Entry::visible3D).count()==1);
                find(p,JButton.class).stream().filter(m->"全部显示".equals(m.getText())).findFirst().get().doClick();
                check(p.book.rows.stream().filter(GraphBook.Entry::visible3D).count()==3);
                p.load(GraphBook.sphere());
                preview(f,"space-sphere");
                p.plane.dispatchEvent(new java.awt.event.MouseEvent(p.plane,
                        java.awt.event.MouseEvent.MOUSE_RELEASED,2,java.awt.event.InputEvent.SHIFT_DOWN_MASK,
                        p.plane.getWidth()/2,p.plane.getHeight()/2,1,false,java.awt.event.MouseEvent.BUTTON1));
                preview(f,"space-depth");
                check(p.plane.image(2).getWidth()==p.plane.getWidth()*2);
                p.load(GraphBook.of("(3cos(t),3sin(t),t/3)","(3,0,0)","z=2{x^2+y^2<=16}"));
                p.book.left=p.book.bottom=-5;p.book.right=p.book.top=5;
                p.book.rows.get(0).start=0.;p.book.rows.get(0).end=6*Math.PI;p.book.rows.get(0).width=4;
                p.book.rows.get(2).opacity=44;
                p.select(0);
                preview(f,"space-helix");
                GraphBook wave=GraphBook.of("z=sinc(sqrt(x^2+y^2))");
                wave.rows.get(0).surfaceStyle=GraphBook.SurfaceStyle.SPECTRUM;wave.rows.get(0).opacity=100;
                p.load(wave);p.select(0);
                preview(f,"space");
                check(p.plane.image(2).getWidth()==p.plane.getWidth()*2);
                java.awt.event.MouseEvent move=new java.awt.event.MouseEvent(p.plane,
                    java.awt.event.MouseEvent.MOUSE_MOVED,1,0,p.plane.getWidth()/2,p.plane.getHeight()/2,0,false);
                p.plane.dispatchEvent(move);
                check(p.plane.getCursor().getType()==Cursor.CROSSHAIR_CURSOR);
                preview(f,"space-probe");
                p.load(GraphBook.of("z=(x^2-y^2)/(4)"));
                p.book.yaw=137;p.book.pitch=26;p.select(0);
                preview(f,"space-saddle");
                p.load(GraphBook.of("f(x)=(a_1*x)/(sqrt(1+x^2))","g(x)=(x^2-1)/(x^2+1)","a_1=3","y=sqrt(9-x^2)"));
                p.select(0);
                preview(f,"formulas");
                p.load(GraphBook.of(""));
                FormulaField editor=find(p,FormulaField.class).get(0);
                p.select(0);
                for(char c:"z=(x^2-y^2)/4".toCharArray())
                    editor.processKeyEvent(new java.awt.event.KeyEvent(editor,java.awt.event.KeyEvent.KEY_TYPED,1,0,0,c));
                check(p.book.space&&p.book.surfaceEntry()!=null);
                check(p.book.surfaceEntry().eval(5,3,0)==4);
                check(editor.getHeight()>=0&&editor.rowHeight()>49);
                System.out.println("GraphUiTest OK");
            }finally{f.dispose();}
        });
    }
}
