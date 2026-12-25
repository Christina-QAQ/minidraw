package minidraw.ui;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import static minidraw.ui.GraphBook.*;

/** One viewport for every expression. All geometry is measured in logical display pixels. */
final class GraphRenderer {
    final GraphBook book;
    final int w,h;
    final double ox,oy;
    final List<Hit> samples=new ArrayList<>(), special=new ArrayList<>();
    private final boolean interactive;
    private static final Color AXIS=new Color(0x151515), MAJOR=new Color(0xB6B6B6), MINOR=new Color(0xE3E3E3);

    GraphRenderer(GraphBook g,int w,int h,boolean interactive) {
        this.book=g;this.w=w;this.h=h;this.interactive=interactive;
        ox=w*.5-g.cx*g.sx;oy=h*.5+g.cy*g.sy;
    }
    double px(double x){return ox+x*book.sx;}
    double py(double y){return oy-y*book.sy;}
    double x(double u){return (u-ox)/book.sx;}
    double y(double v){return (oy-v)/book.sy;}

    static double step(double scale,double custom) {
        if(custom>0 && custom*scale>=12 && Double.isFinite(custom*scale)) return custom;
        double unit=46/scale, power=Math.pow(10,Math.floor(Math.log10(unit)));
        return power*(unit/power<=1?1:unit/power<=2?2:unit/power<=5?5:10);
    }
    static int subdivisions(double step){
        double base=step/Math.pow(10,Math.floor(Math.log10(step)));
        return base<=2.01?4:5;
    }
    static String tick(double n,double step,boolean pi) {
        if(Math.abs(n)<step*1e-6) return "0";
        if(pi) for(int d:new int[]{1,2,3,4,6,8,12,16,24,36,180}) {
            double k=n*d/Math.PI;
            if(Math.abs(k-Math.rint(k))<1e-7 && Math.abs(k)>0.5)
                return (k<0?"−":"")+(Math.round(Math.abs(k))==1?"":Long.toString(Math.round(Math.abs(k))))+"π"+(d==1?"":"/"+d);
        }
        return number(n).replace('-','−');
    }
    private static double clamp(double n,double low,double high){return Math.max(low,Math.min(n,high));}
    private void grid(Graphics2D g,boolean horizontalAxis,boolean labels) {
        double scale=horizontalAxis?book.sx:book.sy;
        double spacing=step(scale,horizontalAxis?book.stepX:book.stepY);
        boolean pi=horizontalAxis?book.piX:book.piY;
        int div=spacing*scale>=46?subdivisions(spacing):1;
        int count=labels?1:div;
        double delta=spacing/count, start=horizontalAxis?x(0):y(h);
        long first=(long)Math.ceil(start/delta);
        int length=horizontalAxis?w:h;
        int steps=(int)(length/(delta*scale))+2;
        FontMetrics fm=g.getFontMetrics();
        double previous=Double.NEGATIVE_INFINITY;
        for(int j=0;j<steps;j++) {
            long i=first+j;
            double n=i*delta, pos=horizontalAxis?px(n):py(n);
            if(pos<-.01||pos>length+.01) continue;
            if(!labels) {
                if(!book.minor && i%div!=0) continue;
                g.setColor(i%div==0?MAJOR:MINOR);
                int p=(int)Math.round(pos);
                if(horizontalAxis) g.drawLine(p,0,p,h);else g.drawLine(0,p,w,p);
            } else {
                if(i==0 || (horizontalAxis?Math.abs(pos-ox):Math.abs(pos-oy))<20) continue;
                String s=tick(n,spacing,pi);
                int width=fm.stringWidth(s);
                double extent=horizontalAxis?width/2.+5:12;
                if(pos<extent || pos>length-extent || j*delta*scale-extent<previous) continue;
                previous=j*delta*scale+extent;
                int a=(int)Math.round(horizontalAxis?pos-width*.5:clamp(ox-width-7,5,w-width-5));
                int b=(int)Math.round(horizontalAxis?clamp(oy+21,18,h-6):pos+6);
                label(g,s,a,b);
            }
        }
    }
    private void label(Graphics2D g,String s,int x,int y) {
        g.setColor(new Color(255,255,255,218));
        for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++) if(i!=0||j!=0)g.drawString(s,x+i,y+j);
        g.setColor(AXIS);g.drawString(s,x,y);
    }

    private void polarGrid(Graphics2D g) {
        double d=step(Math.min(book.sx,book.sy),book.stepX);
        double start=Math.hypot(Math.max(0,Math.max(x(0),-x(w))),Math.max(0,Math.max(y(h),-y(0))));
        double end=Math.hypot(Math.max(Math.abs(x(0)),Math.abs(x(w))),Math.max(Math.abs(y(0)),Math.abs(y(h))));
        int div=book.minor?5:1;
        long first=(long)Math.floor(start/d*div);
        for(int j=0;j<1500;j++) {
            double r=(first+j)*d/div;
            if(r>end)break;
            g.setColor((first+j)%div==0?MAJOR:MINOR);
            g.draw(new Ellipse2D.Double(px(-r),py(r),2*r*book.sx,2*r*book.sy));
        }
        for(int i=0;i<24;i++) {
            if(i%3!=0&&!book.minor) continue;
            double t=i*Math.PI/12;
            g.setColor(i%3==0?MAJOR:MINOR);
            g.draw(new Line2D.Double(ox,oy,px(end*Math.cos(t)),py(end*Math.sin(t))));
        }
    }

    void paint(Graphics2D g) {
        g.setColor(Color.WHITE);g.fillRect(0,0,w,h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font("SansSerif",Font.PLAIN,17));
        g.setStroke(new BasicStroke(1));
        if(book.grid) {
            if(book.polar) polarGrid(g);
            else {grid(g,true,false);grid(g,false,false);}
        }
        g.setColor(AXIS);g.setStroke(new BasicStroke(1.8f));
        if(book.axisX) g.draw(new Line2D.Double(0,oy,w,oy));
        if(book.axisY) g.draw(new Line2D.Double(ox,0,ox,h));
        if(book.numbers) {
            if(book.axisX)grid(g,true,true);
            if(book.axisY)grid(g,false,true);
            if(book.axisX&&book.axisY&&ox>=17&&oy>=0&&ox<w&&oy<h-20) label(g,"0",(int)ox-16,(int)oy+21);
        }
        g.setFont(new Font("Serif",Font.ITALIC,21));
        if(book.axisX)label(g,book.labelX,w-15-g.getFontMetrics().stringWidth(book.labelX),(int)clamp(oy-12,26,h-10));
        if(book.axisY)label(g,book.labelY,(int)clamp(ox+10,6,w-50),26);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        for(int i=0;i<book.rows.size();i++) {
            Entry e=book.rows.get(i);
            if(!e.curve()) continue;
            float width=e.width+(interactive&&i==book.active?.8f:0);
            boolean dash=e.dashed||"<".equals(e.relation)||">".equals(e.relation);
            g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,10,
                    dash?new float[]{8,7}:null,0));
            g.setColor(new Color(e.rgb));
            if(e.kind==Kind.IMPLICIT) implicit(g,e,i);
            else if(e.kind==Kind.TABLE||e.kind==Kind.POINT) points(g,e,i);
            else trace(g,e,i);
        }
        if(interactive && book.active>=0 && book.active<book.rows.size()) {
            Entry current=book.rows.get(book.active);
            if(current.curve()&&current.kind==Kind.Y) landmarks(current);
            for(Hit p:special) {
                g.setColor(Color.WHITE);g.fill(new Ellipse2D.Double(p.u-5,p.v-5,10,10));
                g.setColor(new Color(0x656565));g.fill(new Ellipse2D.Double(p.u-4,p.v-4,8,8));
            }
        }
    }

    static class Hit {
        final int index;
        final double u,v;
        final String tag;
        Hit(int index,double u,double v,String tag){this.index=index;this.u=u;this.v=v;this.tag=tag;}
        double distance(double a,double b){return Point2D.distanceSq(u,v,a,b);}
    }
    Hit nearest(int u,int v) {
        for(Hit p:special)if(p.distance(u,v)<121)return p;
        double best=144;Hit hit=null;
        for(Hit p:samples) {
            double d=p.distance(u,v);
            if(d<=best){best=d;hit=p;}
        }
        return hit;
    }
    private void sample(int i,double u,double v) {
        if(interactive&&u>=-5&&u<w+5&&v>=-5&&v<h+5) samples.add(new Hit(i,u,v,""));
    }
    private void points(Graphics2D g,Entry e,int i) {
        double[][] data=e.table!=null?e.table:new double[][]{{e.a.evaluate(0),e.b.evaluate(0)}};
        if(e.regression&&Double.isFinite(e.slope)) {
            g.draw(new Line2D.Double(0,py(e.slope*x(0)+e.intercept),w,py(e.slope*x(w)+e.intercept)));
        }
        double a=0,b=0;
        for(int k=0;k<data.length;k++) {
            double u=px(data[k][0]),v=py(data[k][1]);
            if(k>0&&e.join)g.draw(new Line2D.Double(a,b,u,v));
            double r=e.width+2;
            g.fill(new Ellipse2D.Double(u-r,v-r,2*r,2*r));sample(i,u,v);a=u;b=v;
        }
    }
    private void trace(Graphics2D g,Entry e,int i) {
        boolean vertical=e.kind==Kind.X, param=e.kind==Kind.PARAMETRIC||e.kind==Kind.POLAR;
        int n=param?Math.max(2400,w*3):(vertical?h:w)*2;
        Path2D.Double curve=new Path2D.Double(),fill=new Path2D.Double();
        double a=Double.NaN,b=Double.NaN;
        for(int j=0;j<=n;j++) {
            double u,v;
            if(param) {
                double lo=e.start==null?0:e.start,hi=e.end==null?(book.degrees?360:2*Math.PI):e.end;
                double t=lo+(hi-lo)*j/n;
                double z=e.eval(t,0,t);
                if(e.kind==Kind.POLAR) {
                    double r=book.degrees?Math.toRadians(t):t;
                    u=px(z*Math.cos(r));v=py(z*Math.sin(r));
                } else {u=px(z);v=py(e.b.evaluateT(t));}
            } else if(vertical) {v=j*.5;u=px(e.x(y(v)));}
            else {u=j*.5;v=py(e.y(x(u)));}
            if(!Double.isFinite(u+v)) {a=Double.NaN;continue;}
            u=clamp(u,-w*2,w*3);v=clamp(v,-h*2,h*3);
            if(e.shade()) {
                boolean less=e.relation.startsWith("<");
                double end=vertical?(less?0:w):(less?h:0);
                if(!Double.isFinite(a)){if(vertical)fill.moveTo(end,v);else fill.moveTo(u,end);}
                else {if(vertical)fill.moveTo(end,b);else fill.moveTo(a,end);fill.lineTo(a,b);}
                fill.lineTo(u,v);
                if(vertical)fill.lineTo(end,v);else fill.lineTo(u,end);
                fill.closePath();
            }
            boolean join=Double.isFinite(a);
            if(join&&(Math.abs(v-b)>30||Math.abs(u-a)>30)) {
                if(param)join=false;
                else {
                    double mid=vertical?px(e.x(y((b+v)/2))):py(e.y(x((a+u)/2)));
                    double avg=vertical?(a+u)/2:(b+v)/2;
                    join=Math.abs(mid-avg)<3;
                }
            }
            if(join)curve.lineTo(u,v);else curve.moveTo(u,v);
            sample(i,u,v);a=u;b=v;
        }
        if(e.shade()) shade(g,e,fill);
        g.draw(curve);
    }
    private void shade(Graphics2D g,Entry e,Path2D.Double fill) {
        g.setColor(new Color(0x44000000|(e.rgb&0xffffff),true));g.fill(fill);g.setColor(new Color(e.rgb));
    }

    /** Split each crossing cell into four triangles to disambiguate saddle points. */
    private void implicit(Graphics2D g,Entry e,int index) {
        int stride=Math.max(3,(int)Math.ceil(Math.sqrt(w*(double)h/170000)));
        double[] prev=new double[w/stride+3],next=new double[prev.length];
        Path2D.Double path=new Path2D.Double(), fill=new Path2D.Double();
        for(int v=0;v<h+stride;v+=stride) {
            int run=-1;
            for(int j=0;j<next.length;j++) {
                int u=j*stride;
                next[j]=e.eval(x(u),y(v),0);
                if(v==0||j==0)continue;
                double a=prev[j-1],b=prev[j],c=next[j],d=next[j-1];
                boolean finite=Double.isFinite(a)&&Double.isFinite(b)&&Double.isFinite(c)&&Double.isFinite(d);
                boolean solid=finite&&(a<0)==(b<0)&&(a<0)==(c<0)&&(a<0)==(d<0);
                if(solid&&e.shade()&&e.inside(a)) {
                    if(run<0)run=u-stride;
                    continue;
                }
                if(run>=0) {fill.append(new Rectangle(run,v-stride,u-stride-run,stride),false);run=-1;}
                if(!finite||solid)continue;
                double m=u-stride*.5,n=v-stride*.5,z=e.eval(x(m),y(n),0);
                if(!Double.isFinite(z))continue;
                double[] xx={u-stride,u,u,u-stride,m}, yy={v-stride,v-stride,v,v,n}, vals={a,b,c,d,z};
                for(int k=0;k<4;k++) {
                    int[] tri={k,(k+1)%4,4};
                    boolean started=false,cut=false;
                    double p=0,q=0;
                    for(int l=0;l<3;l++) {
                        int s=tri[l],t=tri[(l+1)%3];
                        if(e.shade()&&e.inside(vals[s])) {
                            if(started)fill.lineTo(xx[s],yy[s]);else fill.moveTo(xx[s],yy[s]);
                            started=true;
                        }
                        if((vals[s]<0)==(vals[t]<0))continue;
                        double r=vals[s]/(vals[s]-vals[t]);
                        double uu=xx[s]+r*(xx[t]-xx[s]),vv=yy[s]+r*(yy[t]-yy[s]);
                        if(cut) {
                            double test=e.eval(x((p+uu)/2),y((q+vv)/2),0);
                            if(Math.abs(test)<=Math.max(Math.abs(vals[s]),Math.abs(vals[t]))) {
                                path.moveTo(p,q);path.lineTo(uu,vv);sample(index,uu,vv);
                            }
                        }
                        p=uu;q=vv;cut=true;
                        if(e.shade()) {
                            if(started)fill.lineTo(p,q);else fill.moveTo(p,q);
                            started=true;
                        }
                    }
                    if(started)fill.closePath();
                }
            }
            if(run>=0)fill.append(new Rectangle(run,v-stride,w-run+stride,stride),false);
            double[] swap=prev;prev=next;next=swap;
        }
        if(e.shade())shade(g,e,fill);
        g.draw(path);
    }

    private void mark(double x,double y,String name) {
        double u=px(x),v=py(y);
        if(!(u>=0&&u<=w&&v>=0&&v<=h)||special.size()>120)return;
        for(Hit p:special)if(p.distance(u,v)<64)return;
        special.add(new Hit(book.active,u,v,name));
    }
    private void landmarks(Entry e) {
        mark(0,e.y(0),"纵截距");
        roots(e,e::y,"零点");
        for(Entry other:book.rows)if(other!=e&&other.curve()) {
            if(other.kind==Kind.Y)roots(e,z->e.y(z)-other.y(z),"交点");
            if(other.kind==Kind.X)roots(e,z->z-other.x(e.y(z)),"交点");
            if(other.kind==Kind.IMPLICIT)roots(e,z->other.eval(z,e.y(z),0),"交点");
        }
        double dx=.005/book.sx;
        roots(e,z->(e.y(z+dx)-e.y(z-dx))/(2*dx),"极值");
    }
    private void roots(Entry e,DoubleUnaryOperator fn,String tag) {
        double a=x(0),fa=fn.applyAsDouble(a);
        for(int u=2;u<=w&&special.size()<120;u+=2) {
            double b=x(u),fb=fn.applyAsDouble(b);
            if(Double.isFinite(fa)&&Double.isFinite(fb)&&(fa<0)!=(fb<0)) {
                double l=a,r=b;
                for(int k=0;k<45;k++) {
                    double m=(l+r)/2;
                    if((fn.applyAsDouble(m)<0)==(fa<0))l=m;else r=m;
                }
                double z=(l+r)/2;
                if(Math.abs(fn.applyAsDouble(z))<1e-5)mark(z,e.y(z),tag);
            }
            a=b;fa=fb;
        }
    }
}
