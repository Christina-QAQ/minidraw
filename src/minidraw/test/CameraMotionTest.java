package minidraw.ui;

import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import javax.swing.*;

/** Exercise the asynchronous Swing path with a displayable but hidden window.
 * The synthetic parent opts in to isShowing; no onscreen window or Robot. */
public final class CameraMotionTest {
    private MainFrame frame;
    private GraphPlane plane;
    private JButton play;
    private final BufferedImage screen=new BufferedImage(820,620,BufferedImage.TYPE_INT_RGB);
    private final Set<Integer> views=new HashSet<>();
    private double original,zoom;
    private int step;
    private void start(){
        Studio.theme(false);
        frame=new MainFrame();
        frame.graph.load(GraphBook.solidExample(2));
        JPanel parent=new JPanel(null){
            @Override public boolean isShowing(){return true;}
        };
        plane=new GraphPlane(frame.graph);
        parent.add(plane);
        frame.setContentPane(parent);
        frame.setSize(930,720);frame.addNotify();frame.validate();
        plane.setBounds(0,0,820,620);plane.doLayout();plane.refresh();
        if(!plane.isShowing())throw new AssertionError("async path not active");
        original=frame.graph.book.yaw;
        play=GraphUiTest.find(plane,JButton.class).stream().filter(b->"▶".equals(b.getText())).findFirst().get();
    }
    private void paint(){
        Graphics2D g=screen.createGraphics();
        try{plane.paint(g);}finally{g.dispose();}
    }
    private boolean canProbe(){
        plane.dispatchEvent(new MouseEvent(plane,MouseEvent.MOUSE_MOVED,1,0,410,298,410,298,0,false,0));
        return plane.getCursor().getType()==Cursor.CROSSHAIR_CURSOR;
    }
    private void tick(){
        paint();
        if(step==0){
            if(!canProbe())return;
            play.doClick(0);step++;
        }else if(step<=60){
            int hash=1;
            for(int y=150;y<450;y+=17)for(int x=230;x<590;x+=17)hash=31*hash+screen.getRGB(x,y);
            views.add(hash);
            if(step++==60){
                play.doClick(0);
                if(original==frame.graph.book.yaw||views.size()<3)throw new AssertionError("no movement");
            }
        }else if(step<=72){
            int amount=step++<=68?-1:1;
            plane.dispatchEvent(new MouseWheelEvent(plane,MouseEvent.MOUSE_WHEEL,1,0,410,298,410,298,0,false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL,1,amount,amount));
            zoom=frame.graph.book.zoom3;
        }else if(canProbe()){
            if(Math.abs(zoom-Math.pow(1.16,4))>1e-7||frame.graph.book.left!=-4)
                throw new AssertionError("lost wheel events or altered the sampling box");
            step=-1;
        }
    }
    public static void main(String[] args)throws Exception{
        CameraMotionTest test=new CameraMotionTest();
        try{
            SwingUtilities.invokeAndWait(test::start);
            long deadline=System.nanoTime()+20000000000L;
            while(test.step>=0&&System.nanoTime()<deadline){
                Thread.sleep(16);
                SwingUtilities.invokeAndWait(test::tick);
            }
            if(test.step>=0)throw new AssertionError("timed out at step "+test.step);
            System.out.println("CameraMotionTest OK  distinct rotation frames="+test.views.size()+"/60  zoom="+test.zoom);
        }finally{
            SwingUtilities.invokeAndWait(()->{if(test.frame!=null)test.frame.dispose();});
        }
    }
}
