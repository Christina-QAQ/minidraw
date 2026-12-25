package minidraw.ui;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

/**
 * Software rasterizer for the worksheet. A sorted fragment list per pixel is
 * kept for just one scanline, so a 4x export needs no screen-sized depth layers.
 * Depth is camera depth divided by perspective w, affine in screen coordinates.
 */
final class SurfaceRaster {
    static final class Vertex {
        final double x,y,d;
        final int color;
        int index; // Used only for vertices in the normalized geometry cache.
        Vertex(double x,double y,double d,int color){
            this.x=x;this.y=y;this.d=d;this.color=color;
        }
    }
    private abstract static class Primitive {
        int start,end,row,alpha;
        double dx,dy;
        SolidMesh.Face face;
        abstract void scan(Line line,int y);
    }
    private final int width,height;
    private final double scale;
    private static final int STRIP=32;
    private static final ForkJoinPool POOL=new ForkJoinPool(
            Math.max(1,Math.min(8,Runtime.getRuntime().availableProcessors()-1)));
    private final List<List<Primitive>> bands=new ArrayList<>();
    private final Line line;
    SurfaceRaster(int width,int height,double scale,boolean intersections,boolean overlay){
        this.width=width;this.height=height;this.scale=scale;
        line=new Line(width,scale,intersections,overlay);
        for(int y=0;y<height;y+=STRIP)bands.add(new ArrayList<>());
    }
    private void add(Primitive p,double top,double bottom){
        p.start=Math.max(0,(int)Math.ceil(top-.5));
        p.end=Math.min(height,(int)Math.ceil(bottom-.5));
        if(p.end<=p.start)return;
        for(int i=p.start/STRIP;i<=(p.end-1)/STRIP;i++)bands.get(i).add(p);
    }
    void triangle(int row,int alpha,Vertex a,Vertex b,Vertex c,boolean ab,boolean ac,boolean wire,SolidMesh.Face face){
        if(a.x<0&&b.x<0&&c.x<0||a.x>=width&&b.x>=width&&c.x>=width||
                a.y<0&&b.y<0&&c.y<0||a.y>=height&&b.y>=height&&c.y>=height)return;
        double area=(b.x-a.x)*(c.y-a.y)-(c.x-a.x)*(b.y-a.y);
        if(Math.abs(area)<1e-8||!Double.isFinite(area))return;
        Triangle t=new Triangle(a,b,c,area,ab,ac,wire);
        t.row=row;t.alpha=alpha;t.face=face;
        add(t,Math.min(a.y,Math.min(b.y,c.y)),Math.max(a.y,Math.max(b.y,c.y)));
    }
    void segment(int row,int alpha,Vertex a,Vertex b,double radius,boolean point){
        Stroke s=new Stroke(a,b,radius*scale,point);
        s.row=row;s.alpha=alpha;
        add(s,Math.min(a.y,b.y)-s.radius-1,Math.max(a.y,b.y)+s.radius+1);
    }
    private static final class Triangle extends Primitive {
        final Vertex a,b,c;
        final double bx,by,cx,cy,edgeB,edgeC;
        final boolean wire;
        Triangle(Vertex a,Vertex b,Vertex c,double area,boolean ab,boolean ac,boolean wire){
            this.a=a;this.b=b;this.c=c;this.wire=wire;
            bx=(c.y-a.y)/area;by=(a.x-c.x)/area;
            cx=(a.y-b.y)/area;cy=(b.x-a.x)/area;
            dx=(b.d-a.d)*bx+(c.d-a.d)*cx;
            dy=(b.d-a.d)*by+(c.d-a.d)*cy;
            edgeB=ac?1/Math.hypot(bx,by):0;
            edgeC=ab?1/Math.hypot(cx,cy):0;
        }
        // Half-open spans ensure a shared mesh edge never blends twice.
        static double at(Vertex a,Vertex b,double y){
            if(a.y>b.y){Vertex t=a;a=b;b=t;}
            return a.x+(y-a.y)*(b.x-a.x)/(b.y-a.y);
        }
        void scan(Line out,int rowY){
            double y=rowY+.5;
            boolean i=a.y<=y,j=b.y<=y,k=c.y<=y;
            double x0=i!=j?at(a,b,y):at(a,c,y);
            double x1=j!=k?at(b,c,y):at(a,c,y);
            int start=Math.max(out.left,(int)Math.ceil(Math.min(x0,x1)-.5));
            int end=Math.min(out.right,(int)Math.ceil(Math.max(x0,x1)-.5));
            if(end<=start)return;
            double u=(start+.5-a.x)*bx+(y-a.y)*by;
            double v=(start+.5-a.x)*cx+(y-a.y)*cy;
            double depth=a.d+u*(b.d-a.d)+v*(c.d-a.d);
            for(int x=start;x<end;x++,u+=bx,v+=cx,depth+=dx){
                double dist=Math.min(edgeB==0?1e9:u*edgeB,edgeC==0?1e9:v*edgeC);
                int opacity=alpha;
                double shade=1;
                if(wire){
                    double coverage=Math.min(1,.64*out.scale+.5-dist);
                    if(coverage<=0)continue;
                    opacity=(int)(alpha*coverage+.5);
                }else shade-=.25*Math.min(1,Math.max(0,.37*out.scale+.5-dist));
                int color=channel(a.color>>16,b.color>>16,c.color>>16,u,v,shade)<<16
                         |channel(a.color>>8,b.color>>8,c.color>>8,u,v,shade)<<8
                         |channel(a.color,b.color,c.color,u,v,shade);
                out.put(x,depth,color,opacity,this);
            }
        }
        private static int channel(int a,int b,int c,double u,double v,double light){
            a&=255;b&=255;c&=255;
            return (int)((a+(b-a)*u+(c-a)*v)*light+.5);
        }
    }
    private static final class Stroke extends Primitive {
        final Vertex a,b;
        final double radius,vx,vy,len2;
        final boolean point;
        Stroke(Vertex a,Vertex b,double radius,boolean point){
            this.a=a;this.b=b;this.radius=radius;this.point=point;
            vx=b.x-a.x;vy=b.y-a.y;len2=vx*vx+vy*vy;
        }
        void scan(Line out,int y){
            int start=Math.max(out.left,(int)(Math.min(a.x,b.x)-radius-1));
            int end=Math.min(out.right,(int)(Math.max(a.x,b.x)+radius+2));
            double py=y+.5-a.y;
            for(int x=start;x<end;x++){
                double px=x+.5-a.x;
                double t=len2==0?0:Math.max(0,Math.min(1,(px*vx+py*vy)/len2));
                double sx=px-vx*t,sy=py-vy*t;
                double d=Math.sqrt(sx*sx+sy*sy);
                if(d>=radius+.5)continue;
                int color=point&&d>radius-1.6*out.scale?0xffffff:a.color;
                int opacity=(int)(alpha*Math.min(1,radius+.5-d)+.5);
                out.put(x,a.d+t*(b.d-a.d)-.0003,color,opacity,this);
            }
        }
    }

    private static final class Line {
        final double scale;
        final boolean crossings,overlay;
        final int[] head;
        int count,left,right;
        double[] depth;
        int[] next,color;
        Primitive[] owner;
        Line(int w,double scale,boolean crossings,boolean overlay){
            this.overlay=overlay;
            this.scale=scale;this.crossings=crossings;
            head=new int[w];grow(Math.max(32,w*3));
        }
        void grow(int n){
            depth=depth==null?new double[n]:Arrays.copyOf(depth,n);
            color=color==null?new int[n]:Arrays.copyOf(color,n);
            next=next==null?new int[n]:Arrays.copyOf(next,n);
            owner=owner==null?new Primitive[n]:Arrays.copyOf(owner,n);
        }
        void reset(int l,int r){
            left=l;right=r;count=0;Arrays.fill(head,l,r,-1);
        }
        void put(int x,double d,int rgb,int alpha,Primitive p){
            if(alpha<=0)return;
            int prev=-1,cur=head[x];
            while(cur>=0&&(depth[cur]<d||depth[cur]==d&&owner[cur].row<p.row)){
                prev=cur;cur=next[cur];
            }
            // Consecutive line segments share their round caps.
            if(p instanceof Stroke){
                int near=cur>=0&&owner[cur].row==p.row?cur:prev;
                if(near>=0&&owner[near].row==p.row&&Math.abs(depth[near]-d)<.015){
                    if((color[near]>>>24)<alpha)color[near]=rgb|(alpha<<24);
                    return;
                }
            }
            if(count==depth.length)grow(count*2);
            int id=count++;
            depth[id]=d;owner[id]=p;color[id]=rgb|(alpha<<24);next[id]=cur;
            if(prev<0)head[x]=id;else next[prev]=id;
        }
        // Local screen-space distance to the intersection of two depth planes.
        double crossing(int i,int j){
            if(j<0||owner[i].row==owner[j].row||!(owner[i] instanceof Triangle)
                    ||!(owner[j] instanceof Triangle))return 0;
            // Curved solid seams are drawn explicitly from the clipped mesh.
            // A second slope test here would speckle steep cut faces.
            if(!overlay&&owner[i].face!=null&&owner[j].face!=null)return 0;
            double a=owner[i].dx-owner[j].dx,b=owner[i].dy-owner[j].dy;
            double slope=a*a+b*b,delta=depth[j]-depth[i];
            if(slope<1e-14||delta*delta>4*scale*scale*slope)return 0;
            double edge=Math.min(1,Math.max(0,1.15*scale+.5-delta/Math.sqrt(slope)));
            return edge*Math.min(1,Math.min(color[i]>>>24,color[j]>>>24)/80.);
        }
        void composite(int[] pixels,int offset){
            for(int x=left;x<right;x++){
                int id=head[x];if(id<0)continue;
                int r=0,g=0,b=0,remain=255;
                while(id>=0&&remain>0){
                    int c=color[id];
                    if(crossings&&next[id]>=0){
                        double t=crossing(id,next[id]);
                        if(t>0){
                            int ink=(int)(remain*t*.92+.5);
                            r+=ink*32;g+=ink*40;b+=ink*62;remain-=ink;
                        }
                    }
                    int weight=(remain*(c>>>24)+127)/255;
                    r+=weight*((c>>16)&255);g+=weight*((c>>8)&255);b+=weight*(c&255);
                    remain-=weight;id=next[id];
                }
                int bg=pixels[offset+x];
                pixels[offset+x]=0xff000000|((r+remain*((bg>>16)&255)+127)/255<<16)
                        |((g+remain*((bg>>8)&255)+127)/255<<8)|(b+remain*(bg&255)+127)/255;
            }
        }
    }
    // Bands own disjoint rows. Depth sorting and transparency stay local to
    // each pixel, so the result is independent of worker scheduling.
    private final class PaintBands extends RecursiveAction {
        final int from,to;
        final int[] pixels;
        PaintBands(int[] pixels,int from,int to){this.pixels=pixels;this.from=from;this.to=to;}
        protected void compute(){
            if(to-from>1){
                int mid=(from+to)>>>1;
                invokeAll(new PaintBands(pixels,from,mid),new PaintBands(pixels,mid,to));
                return;
            }
            List<Primitive> parts=bands.get(from);
            int count=parts.size();
            if(count==0)return;
            int top=from*STRIP,bottom=Math.min(height,top+STRIP);
            int[] first=new int[STRIP],next=new int[count];
            Arrays.fill(first,-1);
            for(int i=0;i<count;i++){
                int offset=Math.max(0,parts.get(i).start-top);
                next[i]=first[offset];first[offset]=i;
            }
            Line buffer=new Line(width,scale,line.crossings,line.overlay);
            Primitive[] active=new Primitive[count];
            int size=0;
            for(int y=top;y<bottom;y++){
                for(int i=first[y-top];i>=0;i=next[i])active[size++]=parts.get(i);
                if(size==0)continue;
                buffer.reset(0,width);
                for(int i=size-1;i>=0;i--){
                    Primitive p=active[i];
                    if(y<p.end)p.scan(buffer,y);
                    else active[i]=active[--size];
                }
                buffer.composite(pixels,y*width);
            }
        }
    }
    void paint(BufferedImage target){
        int[] pixels=((DataBufferInt)target.getRaster().getDataBuffer()).getData();
        POOL.invoke(new PaintBands(pixels,0,bands.size()));
    }
    interface Visitor { void hit(int row,double depth,SolidMesh.Face face); }
    void probe(int x,int y,Visitor visitor){
        if(x<0||y<0||x>=width||y>=height)return;
        line.reset(x,x+1);
        for(Primitive p:bands.get(y/STRIP))if(p.start<=y&&y<p.end)p.scan(line,y);
        for(int i=line.head[x];i>=0;i=line.next[i])if(line.owner[i].row>=0)visitor.hit(line.owner[i].row,line.depth[i],line.owner[i].face);
    }
}
