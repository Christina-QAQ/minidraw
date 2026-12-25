package minidraw.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import minidraw.shape.SpatialAxes;
import static minidraw.ui.GraphBook.*;
import static minidraw.ui.SurfaceRaster.Vertex;

/** Shared coordinate frame, sampled geometry and picking for a 3D worksheet. */
final class SurfaceScene {
    private final double k;
    private double unitX=1,unitY=1,unitZ=1;
    private final SurfaceGeometry geometry;
    private java.util.IdentityHashMap<SolidMesh.P,Vertex> shared;
    private final GraphBook book;
    private final double sy,cy,sp,cp,scale,cx,cy0,ax,ay;
    private final int w,h,n;
    private final List<Layer> layers=new ArrayList<>();
    private final SurfaceRaster raster;
    double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
    int surfaces;
    final SolidMesh solid;
    boolean noSamples;
    private static final class Layer {
        final int row;
        final Entry e;
        final double[] z;
        double[] x,y;
        Layer(int row,Entry e,int count){
            this.row=row;this.e=e;z=new double[count];
            if(e.kind!=Kind.SURFACE){x=new double[count];y=new double[count];}
        }
    }
    SurfaceScene(GraphBook b,int width,int height,BufferedImage image){
        book=b;w=width;h=height;
        scale=(double)image.getWidth()/w;
        sy=Math.sin(Math.toRadians(-b.yaw));cy=Math.cos(Math.toRadians(-b.yaw));
        sp=Math.sin(Math.toRadians(-b.pitch));cp=Math.cos(Math.toRadians(-b.pitch));
        k=b.orthographic?0:.075;
        cx=w*(.5+b.panX);cy0=h*(.48+b.panY);ay=Math.min(w*.28,h*.29)*b.zoom3;
        ax=b.equalUnits?ay:ay*Math.max(1,Math.min(1.65,w*.86/h));
        raster=new SurfaceRaster(image.getWidth(),image.getHeight(),scale,b.intersections,b.combine==Combine.OVERLAY);
        boolean regions=b.rows.stream().anyMatch(e->e.region!=null&&e.visible3D());
        int implicitCount=0;
        for(Entry e:b.rows)if(e.visible3D()&&e.kind==Kind.SURFACE){
            surfaces++;
            if(e.implicit3D)implicitCount++;
        }
        // Keep memory bounded for large worksheets; all layers keep the same grid.
        n=Math.min(b.mesh,(int)Math.sqrt(100000./Math.max(1,surfaces)));
        if(b.geometry!=null&&b.geometry.matches(b)){
            geometry=b.geometry;
            low=geometry.low;high=geometry.high;solid=geometry.solid;noSamples=geometry.noSamples;
        }else{
            geometry=new SurfaceGeometry(b);
            build(regions,implicitCount);
            solid=geometry.solid;
            geometry.low=low;geometry.high=high;geometry.noSamples=noSamples;
            b.geometry=geometry;
        }
        if(b.equalUnits){
            double span=Math.max(high-low,Math.max(b.right-b.left,b.top-b.bottom));
            unitX=(b.right-b.left)/span;unitY=(b.top-b.bottom)/span;unitZ=(high-low)/(.82*span);
        }
        geometry.draw(b,this,raster);
    }
    private void build(boolean regions,int implicitCount){
        GraphBook b=book;
        for(int i=0;i<b.rows.size();i++){
            Entry e=b.rows.get(i);if(!e.visible3D())continue;
            if(e.implicit3D||e.region!=null)continue;
            if(e.kind==Kind.SURFACE)sample(i,e);else path(i,e);
        }
        noSamples=low>high;
        if(!b.autoZ){low=b.zmin;high=b.zmax;}
        else if(implicitCount>0||regions){
            double radius=.41*Math.max(book.right-book.left,book.top-book.bottom);
            low=Math.min(low,-radius);high=Math.max(high,radius);
        }
        else if(noSamples){low=-1;high=1;}
        else if(high-low<1e-7){low--;high++;}
        SolidMesh solid=geometry.solid=SolidMesh.get(b,low,high);
        if(solid!=null&&!solid.faces.isEmpty()){
            noSamples=false;
            shared=new java.util.IdentityHashMap<>();
            for(SolidMesh.Face f:solid.faces)solidFace(f);
            shared=null;
            if(book.intersections)for(SolidMesh.Edge edge:solid.edges){
                geometry.segment(~edge.row,lineEnd(edge.a),lineEnd(edge.b),.86,false);
            }
        }
        for(Layer layer:layers){
            if(layer.e.kind==Kind.SURFACE)mesh(layer);else strokes(layer);
        }
        layers.clear();
        if(implicitCount>0){
            int cells=Math.min(n,(int)Math.cbrt(900000./implicitCount));
            for(int i=0;i<b.rows.size();i++){
                Entry e=b.rows.get(i);
                if(e.visible3D()&&e.implicit3D)implicit(e,i,cells);
            }
        }
    }
    private Vertex lineEnd(SolidMesh.P p){
        return vertex(2*p.x/(book.right-book.left)-1,2*p.y/(book.top-book.bottom)-1,
                1.64*p.z/(high-low)-.82,0x142f50);
    }
    private Vertex solidVertex(SolidMesh.P p,SolidMesh.Face face,Entry e,double shade){
        double z=1.64*p.z/(high-low)-.82;
        int c=face.section?0xe9a13b:e.surfaceStyle==SurfaceStyle.SPECTRUM?spectrum(z):e.rgb;
        double light=face.section?1.04:shade;
        int rgb=(tint(c>>16,light)<<16)|(tint(c>>8,light)<<8)|tint(c,light);
        Vertex v=shared.get(p);
        if(v==null||v.color!=rgb){
            v=vertex(2*p.x/(book.right-book.left)-1,2*p.y/(book.top-book.bottom)-1,z,rgb);
            shared.put(p,v);
        }
        return v;
    }
    private void solidFace(SolidMesh.Face face){
        Entry e=book.rows.get(face.row);
        Vertex a=solidVertex(face.a,face,e,face.la),b=solidVertex(face.b,face,e,face.lb),c=solidVertex(face.c,face,e,face.lc);
        boolean wire=e.surfaceStyle==SurfaceStyle.WIRE;
        boolean mesh=wire||e.surfaceStyle==SurfaceStyle.MESH;
        geometry.solid(face,a,b,c,mesh,wire);
    }
    private void implicit(Entry e,int row,int cells){
        final boolean mesh=e.surfaceStyle==SurfaceStyle.MESH||e.surfaceStyle==SurfaceStyle.WIRE;
        final boolean wire=e.surfaceStyle==SurfaceStyle.WIRE;
        SurfaceNets net=new SurfaceNets(e,book,low,high,cells,new SurfaceNets.Project(){
            public Vertex vertex(double x,double y,double z,double light){
                int rgb=e.surfaceStyle==SurfaceStyle.SPECTRUM?spectrum(z):e.rgb;
                int c=(tint(rgb>>16,light)<<16)|(tint(rgb>>8,light)<<8)|tint(rgb,light);
                return SurfaceScene.this.vertex(x,y,z,c);
            }
            public void quad(Vertex a,Vertex b,Vertex c,Vertex d){
                geometry.triangle(row,a,b,d,mesh,mesh,wire);
                geometry.triangle(row,c,d,b,mesh,mesh,wire);
            }
        });
        if(net.faces>0)noSamples=false;
    }
    private double record(double z){
        if(!Double.isFinite(z)||Math.abs(z)>1e12)return Double.NaN;
        low=Math.min(low,z);high=Math.max(high,z);return z;
    }
    private void sample(int row,Entry e){
        Layer l=new Layer(row,e,(n+1)*(n+1));
        for(int j=0,index=0;j<=n;j++){
            double y=book.bottom+(book.top-book.bottom)*j/n;
            for(int i=0;i<=n;i++){
                double x=book.left+(book.right-book.left)*i/n;
                l.z[index++]=record(e.eval(x,y,0));
            }
        }
        layers.add(l);
    }
    private void path(int row,Entry e){
        int count=e.kind==Kind.POINT3D?1:Math.max(240,n*12);
        Layer l=new Layer(row,e,count);
        double begin=e.start==null?0:e.start,end=e.end==null?(book.degrees?360:2*Math.PI):e.end;
        for(int i=0;i<count;i++){
            double t=count==1?0:begin+(end-begin)*i/(count-1);
            double x=e.eval(0,0,t),y=e.b.evaluate(0,0,t);
            l.x[i]=2*(x-book.left)/(book.right-book.left)-1;
            l.y[i]=2*(y-book.bottom)/(book.top-book.bottom)-1;
            l.z[i]=x>=book.left&&x<=book.right&&y>=book.bottom&&y<=book.top?record(e.c.evaluate(0,0,t)):Double.NaN;
        }
        layers.add(l);
    }
    private void project(double x,double y,double z,double[] out){
        x*=unitX;y*=unitY;z*=unitZ;
        double ry=x*sy+y*cy,d=ry*cp+z*sp;
        out[0]=cx+ax*(x*cy-y*sy)/(1+k*d);
        out[1]=cy0-ay*(z*cp-ry*sp)/(1+k*d);
        out[2]=d/(1+k*d);
    }
    private final double[] scratch=new double[3];
    private Vertex vertex(double x,double y,double z,int rgb){
        return geometry.vertex(x,y,z,rgb);
    }
    Vertex screen(Vertex p){
        project(p.x,p.y,p.d,scratch);
        return new Vertex(scratch[0]*scale,scratch[1]*scale,scratch[2],p.color);
    }
    private double norm(double z){return 1.64*(z-low)/(high-low)-.82;}
    private void strokes(Layer l){
        Vertex prev=null;
        Entry e=l.e;
        for(int i=0;i<l.z.length;i++){
            if(!(l.z[i]>=low&&l.z[i]<=high)){prev=null;continue;}
            Vertex v=vertex(l.x[i],l.y[i],norm(l.z[i]),e.rgb&0xffffff);
            if(e.kind==Kind.POINT3D)geometry.segment(l.row,v,v,4+e.width,true);
            else if(prev!=null&&(!e.dashed||i%20<12))geometry.segment(l.row,prev,v,e.width*.55,false);
            prev=v;
        }
    }
    private double slope(double[] grid,int k,int stride,int i){
        double a=i==0?Double.NaN:grid[k-stride],b=i==n?Double.NaN:grid[k+stride];
        int len=(Double.isFinite(a)?1:0)+(Double.isFinite(b)?1:0);
        if(len==0)return 0;
        return ((Double.isFinite(b)?b:grid[k])-(Double.isFinite(a)?a:grid[k]))*.82*n/((high-low)*len);
    }
    private static int tint(int c,double light){
        double value=(c&255)*light+Math.max(0,light-1)*55;
        return Math.max(0,Math.min(255,(int)value));
    }
    private static final int[] RAMP={0x35286e,0x275596,0x1b8eaa,0x24a484,0x83c44b,0xefe346};
    private static int spectrum(double z){
        int[] colors=RAMP;
        double pos=Math.max(0,Math.min(5,(z+.82)*5/1.64));
        int j=Math.min(4,(int)pos),color=0;
        for(int k=0;k<=16;k+=8){
            int a=(colors[j]>>k)&255,b=(colors[j+1]>>k)&255;
            color|=((int)(a+(pos-j)*(b-a)))<<k;
        }
        return color;
    }
    private int shade(Layer l,int k,int i,int j,double z){
        int c=l.e.surfaceStyle==SurfaceStyle.SPECTRUM?spectrum(z):l.e.rgb;
        double dx=slope(l.z,k,1,i),dy=slope(l.z,k,n+1,j);
        double diffuse=(.72+.42*dx+.55*dy)/Math.sqrt(1+dx*dx+dy*dy);
        double light=.68+.48*Math.max(0,diffuse);
        return (tint(c>>16,light)<<16)|(tint(c>>8,light)<<8)|tint(c,light);
    }
    private void mesh(Layer l){
        Vertex[] v=new Vertex[l.z.length];
        boolean wire=l.e.surfaceStyle==SurfaceStyle.WIRE,grid=l.e.surfaceStyle!=SurfaceStyle.SMOOTH;
        int skip=n>34?2:1;
        for(int j=0,k=0;j<=n;j++)for(int i=0;i<=n;i++,k++){
            if(!Double.isFinite(l.z[k]))continue;
            double z=norm(l.z[k]);
            if(l.z[k]>=low&&l.z[k]<=high)
                v[k]=vertex(2.*i/n-1,2.*j/n-1,z,shade(l,k,i,j,z));
        }
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){
            int a=j*(n+1)+i,b=a+1,c=a+n+1,d=c+1;
            boolean left=grid&&i%skip==0,right=grid&&((i+1)%skip==0||i+1==n);
            boolean bottom=grid&&j%skip==0,top=grid&&((j+1)%skip==0||j+1==n);
            face(l,v,a,b,c,bottom,left,wire);
            face(l,v,d,c,b,top,right,wire);
        }
    }
    private void face(Layer l,Vertex[] v,int a,int b,int c,boolean ab,boolean ac,boolean wire){
        if(v[a]!=null&&v[b]!=null&&v[c]!=null){
            geometry.triangle(l.row,v[a],v[b],v[c],ab,ac,wire);
            return;
        }
        double[] z=l.z;
        if(!Double.isFinite(z[a])&&!Double.isFinite(z[b])&&!Double.isFinite(z[c]))return;
        if(Math.max(z[a],Math.max(z[b],z[c]))<low||Math.min(z[a],Math.min(z[b],z[c]))>high)return;
        // Cut each mixed triangle at the actual domain edge rather than dropping a whole cell.
        List<double[]> p=new ArrayList<>();
        int prev=c,valid=a;
        for(int k:new int[]{a,b,c}){
            boolean in=Double.isFinite(z[k]);
            if(in!=Double.isFinite(z[prev])){
                double[] edge=boundary(l,in?k:prev,in?prev:k);
                if(edge==null)return;
                p.add(edge);
            }
            if(in){p.add(new double[]{2.*(k%(n+1))/n-1,2.*(k/(n+1))/n-1,z[k]});valid=k;}
            prev=k;
        }
        p=clip(clip(p,low,true),high,false);
        if(p.size()<3)return;
        Vertex start=null,prior=null;
        for(double[] q:p){
            double nz=norm(q[2]);
            Vertex next=vertex(q[0],q[1],nz,shade(l,valid,valid%(n+1),valid/(n+1),nz));
            if(start==null)start=next;
            else if(prior!=null)geometry.triangle(l.row,start,prior,next,wire,wire,wire);
            prior=next;
        }
    }
    private double[] boundary(Layer l,int valid,int invalid){
        double x=(valid%(n+1))/(double)n,y=(valid/(n+1))/(double)n,z=l.z[valid];
        double u=(invalid%(n+1))/(double)n,v=(invalid/(n+1))/(double)n;
        for(int i=0;i<14;i++){
            double a=(x+u)*.5,b=(y+v)*.5;
            double value=l.e.eval(book.left+a*(book.right-book.left),book.bottom+b*(book.top-book.bottom),0);
            if(Double.isFinite(value)&&Math.abs(value)<=1e12){x=a;y=b;z=value;}
            else {u=a;v=b;}
        }
        if(z<low-(high-low)||z>high+(high-low))return null;
        return new double[]{x*2-1,y*2-1,z};
    }
    private static List<double[]> clip(List<double[]> poly,double z,boolean above){
        if(poly.isEmpty())return poly;
        List<double[]> result=new ArrayList<>();
        double[] prev=poly.get(poly.size()-1);
        for(double[] p:poly){
            boolean in=above?p[2]>=z:p[2]<=z;
            if(in!=(above?prev[2]>=z:prev[2]<=z)){
                double f=(z-prev[2])/(p[2]-prev[2]);
                result.add(new double[]{prev[0]+f*(p[0]-prev[0]),prev[1]+f*(p[1]-prev[1]),z});
            }
            if(in)result.add(p);
            prev=p;
        }
        return result;
    }
    void paint(Graphics2D g,BufferedImage target){
        g.setColor(Color.WHITE);g.fillRect(0,0,w,h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        SpatialAxes axes=new SpatialAxes(g,new Rectangle(0,0,w,h),this::project,
                new double[]{book.left,book.bottom,low},new double[]{book.right,book.top,high},
                sy,cy,sp,book.numbers,book.grid,book.minor);
        axes.background();
        raster.paint(target);
        axes.foreground();
    }

    static final class Hit {
        final int row;
        final double x,y,z;
        Hit(int row,double x,double y,double z){this.row=row;this.x=x;this.y=y;this.z=z;}
    }
    private Hit world(int row,double u,double v,double d){
        double rx=u*(1+k*d),ry=v*(1+k*d);
        double nx=rx*cy-ry*sy*sp+d*sy*cp,ny=-rx*sy-ry*cy*sp+d*cy*cp;
        return new Hit(row,book.left+(nx/unitX+1)*(book.right-book.left)*.5,
                book.bottom+(ny/unitY+1)*(book.top-book.bottom)*.5,
                low+((ry*cp+d*sp)/unitZ+.82)*(high-low)/1.64);
    }
    private static double residual(Entry e,RegionRule.Bound rule,Hit h){
        if(rule!=null)return rule.value(h.x,h.y,h.z);
        return e.implicit3D?e.eval(h.x,h.y,h.z):e.eval(h.x,h.y,0)-h.z;
    }
    // Refine only near the chosen mesh intersection, preserving the selected layer.
    private Hit refine(Entry e,RegionRule.Bound rule,Hit start,double u,double v,double depth){
        Hit h=start;double d=depth;
        for(int j=0;j<5;j++){
            double value=residual(e,rule,h);
            if(!Double.isFinite(value)||Math.abs(value)<1e-10)break;
            double diff=residual(e,rule,world(h.row,u,v,d+1e-6))-value;
            if(!Double.isFinite(diff)||Math.abs(diff)<1e-15)break;
            double step=1e-6*value/diff;
            if(Math.abs(d-step-depth)>1.5/n)break;
            d-=step;
            Hit next=world(h.row,u,v,d);
            if(next.x<book.left||next.x>book.right||next.y<book.bottom||next.y>book.top
                    ||next.z<low-1e-10||next.z>high+1e-10||!(Math.abs(residual(e,rule,next))<Math.abs(value)))break;
            h=next;
        }
        return rule!=null||e.implicit3D?h:new Hit(h.row,h.x,h.y,e.eval(h.x,h.y,0));
    }
    List<Hit> hits(int x,int y){
        List<Hit> result=new ArrayList<>();
        int ix=(int)(x*scale),iy=(int)(y*scale);
        double u=((ix+.5)/scale-cx)/ax,v=(cy0-(iy+.5)/scale)/ay;
        raster.probe(ix,iy,(row,depth,face)->{
            Entry e=book.rows.get(row);
            double d=depth/(1-k*depth);
            Hit h=world(row,u,v,d);
            if(e.kind==Kind.POINT3D)h=new Hit(row,e.a.evaluate(0),e.b.evaluate(0),e.c.evaluate(0));
            if(e.kind==Kind.SURFACE)h=refine(e,null,h,u,v,d);
            if(face!=null&&face.boundary!=null)h=refine(e,face.boundary,h,u,v,d);
            if(Double.isFinite(h.z)&&h.z>=low-1e-9&&h.z<=high+1e-9)result.add(h);
        });
        return result;
    }
}
