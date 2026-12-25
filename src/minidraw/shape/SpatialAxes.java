package minidraw.shape;

import java.awt.*;
import java.awt.geom.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;

/** Perspective grid. Ticks are in world units; distances, normals and labels in screen units. */
public final class SpatialAxes {
    public interface Projector { void project(double x,double y,double z,double[] out); }
    private static final Color INK=new Color(0x24303C);
    private final Graphics2D g;
    private final Rectangle bounds;
    private final Projector projector;
    private final double[] lo,hi,front;
    private final double[] spacing=new double[3];
    private final java.util.List<Rectangle> labels=new ArrayList<>();
    private final int size;
    private final boolean ticks,grid,minor;
    private final double leftX,leftY;
    private static final double[] EXTENT={1,1,.82};

    SpatialAxes(Graphics2D g,Rectangle bounds,Projector projector,Function3DConfig cfg,double z0,double z1,
                double sinYaw,double cosYaw,double sinPitch,boolean ticks,boolean grid,boolean minor){
        this(g,bounds,projector,new double[]{cfg.getMinX(),cfg.getMinY(),z0},
                new double[]{cfg.getMaxX(),cfg.getMaxY(),z1},sinYaw,cosYaw,sinPitch,ticks,grid,minor);
    }
    public SpatialAxes(Graphics2D g,Rectangle bounds,Projector projector,double[] lower,double[] upper,
                double sinYaw,double cosYaw,double sinPitch,boolean ticks,boolean grid,boolean minor){
        this.g=g;this.bounds=bounds;this.projector=projector;
        this.ticks=ticks;this.grid=grid;this.minor=minor;
        lo=lower;hi=upper;
        front=new double[]{sinYaw>=0?-1:1,cosYaw>=0?-1:1,sinPitch>0?.82:-.82};
        leftX=cosYaw>=0?-1:1;leftY=sinYaw>=0?1:-1;
        size=Math.min(16,Math.max(11,bounds.height/34));
        for(int axis=0;axis<3;axis++) {
            double length=position(axis,-1).distance(position(axis,1));
            double target=(hi[axis]-lo[axis])/Math.max(2,Math.min(10,length/(axis==2?34:50)));
            double unit=Math.pow(10,Math.floor(Math.log10(target)));
            spacing[axis]=unit*(target/unit<1.25?1:target/unit<2.5?2:target/unit<5.5?5:10);
            if(axis<2 && Math.abs((hi[axis]-lo[axis])/Math.PI-2)<1e-8)spacing[axis]=length>320?Math.PI/4:Math.PI/2;
        }
    }
    private Point2D.Double project(double x,double y,double z) {
        double[] out=new double[3];projector.project(x,y,z,out);
        return new Point2D.Double(out[0],out[1]);
    }
    private Point2D.Double position(int axis,double fraction){
        if(axis==0)return project(fraction,front[1],front[2]);
        if(axis==1)return project(front[0],fraction,front[2]);
        return project(leftX,leftY,.82*fraction);
    }
    private void segment(double[] v,int axis) {
        v[axis]=-EXTENT[axis];
        Point2D a=project(v[0],v[1],v[2]);
        v[axis]=EXTENT[axis];
        g.draw(new Line2D.Double(a,project(v[0],v[1],v[2])));
    }
    interface Tick { void draw(double value,double fraction,boolean major); }
    private void each(int axis,boolean sub,Tick tick) {
        int count=sub?4:1;
        double step=spacing[axis]/count,span=hi[axis]-lo[axis];
        if(!(step>0 && Double.isFinite(step) && span>0))return;
        double first=Math.ceil(lo[axis]/step-1e-9);
        for(int j=0;j<128;j++) {
            double value=(first+j)*step;
            double t=(value-lo[axis])/span;
            if(t>1+1e-8)break;
            tick.draw(value,2*t-1,(first+j)%count==0);
        }
    }
    public void background() {
        if(!grid)return;
        // Far walls and the floor share identical projected grid intersections.
        for(int k=0;k<3;k++){
            final int axis=k;
            each(axis,minor&&bounds.height>=240,(v,t,major)->{
                g.setColor(!major?new Color(0xE8EBEF):v==0?new Color(0x9EAAB8):new Color(0xC6CED6));
                g.setStroke(new BasicStroke(!major?.65f:v==0?1.25f:.95f));
                for(int d=0;d<3;d++)if(d!=axis){
                    double[] p={-front[0],-front[1],front[2]};
                    p[axis]=t*EXTENT[axis];
                    segment(p,d);
                }
            });
        }
        g.setStroke(new BasicStroke(1f));g.setColor(new Color(0xB8C2CC));
        for(int d=0;d<3;d++)for(int wall=0;wall<3;wall++)if(wall!=d) {
            double[] p={-front[0],-front[1],front[2]};
            segment(p,d);p[wall]*=-1;segment(p,d);
        }
    }

    private boolean label(String s,double cx,double cy,Font font,boolean axis) {
        g.setFont(font);FontMetrics fm=g.getFontMetrics();
        int width=fm.stringWidth(s),h=fm.getAscent()+fm.getDescent();
        int x=(int)Math.round(cx-width/2.),y=(int)Math.round(cy-h/2.);
        Rectangle r=new Rectangle(x-3,y-1,width+6,h+2);
        if(!bounds.contains(r))return false;
        for(Rectangle other:labels)if(other.intersects(r))return false;
        labels.add(r);
        g.setColor(new Color(255,255,255,214));g.fillRoundRect(r.x,r.y,r.width,r.height,7,7);
        g.setColor(axis?INK:new Color(0x354453));g.drawString(s,x,y+fm.getAscent());
        return true;
    }
    private static String number(double v,double step) {
        if(Math.abs(v)<step*1e-9)return "0";
        for(int d:new int[]{1,2,4}){
            double n=Math.abs(v)*d/Math.PI;
            if(n>.5&&n<100 && Math.abs(n-Math.rint(n))<1e-9)
                return (v<0?"−":"")+(Math.round(n)==1?"":Math.round(n))+"π"+(d==1?"":"/"+d);
        }
        if(Math.abs(v)>1e5||Math.abs(v)<1e-4)return String.format(Locale.ROOT,"%.3g",v);
        int digits=Math.min(10,Math.max(0,(int)Math.ceil(-Math.log10(step))));
        return BigDecimal.valueOf(v).setScale(digits,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('-','−');
    }
    public void foreground(){
        for(int pass=0;pass<2;pass++) for(int axis=0;axis<3;axis++){
            Point2D.Double a=position(axis,-1),b=position(axis,1);
            double len=a.distance(b);
            if(len<30)continue;
            double dx=(b.x-a.x)/len,dy=(b.y-a.y)/len;
            double sign=axis==2?(dy<0?-1:1):((dx<0)==(front[2]<0)?-1:1);
            double nx=-dy*sign,ny=dx*sign;
            if(pass==0){
                g.setColor(INK);g.setStroke(new BasicStroke(size*.115f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(a,b));
                boolean sharedTip=axis<2 && front[0]>0 && front[1]>0;
                if(sharedTip)b.setLocation(b.x-15*dx,b.y-15*dy);
                Path2D arrow=new Path2D.Double();
                arrow.moveTo(b.x+dx*8,b.y+dy*8);
                arrow.lineTo(b.x-dx*2+nx*3.6,b.y-dy*2+ny*3.6);
                arrow.lineTo(b.x-dx*2-nx*3.6,b.y-dy*2-ny*3.6);
                arrow.closePath();g.fill(arrow);
                Font font=new Font("Times New Roman",Font.BOLD|Font.ITALIC,size+6);
                String name="xyz".substring(axis,axis+1);
                if(sharedTip||!label(name,b.x+dx*19,b.y+dy*19,font,true))
                    label(name,b.x-dx*15+nx*13,b.y-dy*15+ny*13,font,true);
            } else if(ticks&&bounds.width>=190&&bounds.height>=155&&len>=60){
                Font font=new Font("SansSerif",Font.PLAIN,size);
                final int k=axis;
                each(axis,false,(v,t,major)->{
                    Point2D p=position(k,t);
                    g.setStroke(new BasicStroke(1.1f));g.setColor(INK);
                    g.draw(new Line2D.Double(p.getX(),p.getY(),p.getX()+nx*5,p.getY()+ny*5));
                    String text=number(v,spacing[k]);
                    double offset=9+Math.abs(nx)*g.getFontMetrics(font).stringWidth(text)/2.+Math.abs(ny)*size*.55;
                    label(text,p.getX()+nx*offset,p.getY()+ny*offset,font,false);
                });
            }
        }
    }
}
