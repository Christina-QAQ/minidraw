package minidraw.ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;
import javax.swing.JComponent;

/** Small orientation reference that remains visible outside the view box. */
final class CameraAxes extends JComponent {
    private final double[] x=new double[3],y=new double[3],depth=new double[3];
    private final Color[] colors={new Color(0xc34143),new Color(0x128368),new Color(0x2d70b3)};
    private static final int CENTER=52,RADIUS=37;
    private int highlight=-1;
    private final int[] order={0,1,2};
    CameraAxes(IntConsumer snap){
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("单击坐标轴切换视角");
        MouseAdapter pointer=new MouseAdapter(){
            @Override public void mouseMoved(MouseEvent e){highlight=pick(e.getX(),e.getY());repaint();}
            @Override public void mouseExited(MouseEvent e){highlight=-1;repaint();}
            @Override public void mousePressed(MouseEvent e){
                int axis=pick(e.getX(),e.getY());
                if(axis>=0)snap.accept(axis);
            }
        };
        addMouseListener(pointer);addMouseMotionListener(pointer);
    }
    void orient(GraphBook b){
        double yaw=Math.toRadians(b.yaw),pitch=Math.toRadians(b.pitch);
        double s=Math.sin(yaw),c=Math.cos(yaw),u=Math.sin(pitch),v=Math.cos(pitch);
        x[0]=c;y[0]=s*u;depth[0]=-s*v;
        x[1]=s;y[1]=-c*u;depth[1]=c*v;
        x[2]=0;y[2]=-v;depth[2]=-u;
        for(int i=0;i<3;i++){
            x[i]=CENTER+RADIUS*x[i];y[i]=CENTER+RADIUS*y[i];
            for(int j=i;j>0&&depth[order[j]]>depth[order[j-1]];j--){
                int temp=order[j-1];order[j-1]=order[j];order[j]=temp;
            }
        }
        // In an edge-on view two directions can project to the same point.
        for(int i=0;i<3;i++)for(int j=i+1;j<3;j++){
            double dx=x[j]-x[i],dy=y[j]-y[i],distance=Math.hypot(dx,dy);
            if(distance>=22)continue;
            if(distance<1e-6){dx=0;dy=1;distance=1;}
            double t=(22-distance)*.5/distance;
            x[i]-=dx*t;y[i]-=dy*t;x[j]+=dx*t;y[j]+=dy*t;
        }
    }
    private int pick(int px,int py){
        int nearest=-1;
        double best=144;
        for(int i:order){
            double dx=px-x[i],dy=py-y[i],dist=dx*dx+dy*dy;
            if(dist<=best){nearest=i;best=dist;}
        }
        return nearest;
    }
    @Override public boolean contains(int x,int y){return isEnabled()&&pick(x,y)>=0;}
    @Override protected void paintComponent(Graphics graphics){
        Graphics2D g=(Graphics2D)graphics.create();
        try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(255,255,255,222));g.fillOval(1,1,102,102);
            g.setColor(new Color(0xdde4ec));g.drawOval(1,1,102,102);
            g.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            for(int i:order){
                g.setColor(colors[i]);g.drawLine(CENTER,CENTER,(int)Math.round(x[i]),(int)Math.round(y[i]));
            }
            g.setColor(new Color(0x526579));g.fillOval(CENTER-3,CENTER-3,6,6);
            g.setFont(new Font("SansSerif",Font.BOLD,12));
            for(int i:order){
                int a=(int)Math.round(x[i]),b=(int)Math.round(y[i]),r=highlight==i?12:10;
                g.setColor(Color.WHITE);g.fillOval(a-r-1,b-r-1,r*2+2,r*2+2);
                g.setColor(colors[i]);g.fillOval(a-r,b-r,r*2,r*2);
                g.setColor(Color.WHITE);String label="XYZ".substring(i,i+1);
                g.drawString(label,a-g.getFontMetrics().stringWidth(label)/2,b+4);
            }
        }finally{g.dispose();}
    }
}
