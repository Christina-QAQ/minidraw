package minidraw.ui;

import java.util.ArrayList;
import java.util.List;
import static minidraw.ui.GraphBook.*;

/**
 * Boolean solids in a finite viewing box. All conditions share the same six
 * tetrahedra per lattice cell. Inside one tetrahedron each constraint is
 * affine: splitting its zero polygon by the other planes preserves sharp
 * edges and very thin intersections, even when no corner is inside both.
 */
final class SolidMesh {
    static final class P {
        final double x,y,z;
        P(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        P mix(P b,double t){return new P(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t);}
        double at(int axis){return axis==0?x:axis==1?y:z;}
        double dot(P b){return x*b.x+y*b.y+z*b.z;}
        P times(double k){return new P(x*k,y*k,z*k);}
    }
    static final class Face {
        final P a,b,c;
        final int row;
        final boolean cap,section;
        final RegionRule.Bound boundary;
        final double la,lb,lc;
        Face(P a,P b,P c,int row,boolean cap,boolean section,RegionRule.Bound boundary,double la,double lb,double lc){
            this.a=a;this.b=b;this.c=c;this.row=row;this.cap=cap;
            this.section=section;this.boundary=boundary;this.la=la;this.lb=lb;this.lc=lc;
        }
    }
    static final class Edge {
        final P a,b;
        final int row;
        Edge(P a,P b,int row){this.a=a;this.b=b;this.row=row;}
    }
    final List<Edge> edges=new ArrayList<>();
    final List<Face> faces=new ArrayList<>();
    final double[] lo,hi;
    final int count,axis,n;
    final Combine mode;
    final double fraction;
    final int[] rows;
    private final RegionRule[] rules;
    double volume,sectionArea;
    boolean touchesBox,undefined,localized;
    private final double[] step=new double[3];
    private static final class Dense extends RuntimeException {}
    final boolean reduced;
    boolean tooComplex;


    static SolidMesh get(GraphBook b,double low,double high){
        int count=0;
        for(Entry e:b.rows)if(e.region!=null&&e.visible3D())count++;
        if(count==0)return b.solidCache=null;
        SolidMesh cached=b.solidCache;
        if(cached!=null&&cached.matches(b,count,low,high))return cached;
        b.solidCache=null;
        // Bound transient geometry for highly oscillatory fields. Retry the
        // complete operation at a coarser spacing, never show a partial shell.
        int limit=b.mesh;
        while(true){
            try{return b.solidCache=new SolidMesh(b,count,low,high,limit);}
            catch(Dense overflow){limit=limit<8?0:limit*2/3;}
        }
    }
    private boolean matches(GraphBook b,int size,double low,double high){
        if(count!=size||axis!=b.cutAxis||fraction!=b.cutPosition||mode!=b.combine
                ||lo[0]!=b.left||lo[1]!=b.bottom||lo[2]!=low||hi[0]!=b.right||hi[1]!=b.top||hi[2]!=high
                ||precision!=b.mesh)return false;
        for(int i=0;i<count;i++){
            if(rows[i]>=b.rows.size())return false;
            Entry e=b.rows.get(rows[i]);
            if(!e.visible3D()||rules[i]!=e.region)return false;
        }
        return true;
    }
    private final int precision;
    private SolidMesh(GraphBook b,int size,double low,double high,int limit){
        count=size;mode=b.combine;axis=b.cutAxis;fraction=b.cutPosition;precision=b.mesh;
        lo=new double[]{b.left,b.bottom,low};hi=new double[]{b.right,b.top,high};
        rows=new int[size];rules=new RegionRule[size];
        int terms=0;
        for(int r=0,k=0;r<b.rows.size();r++){
            Entry e=b.rows.get(r);
            if(e.region==null||!e.visible3D())continue;
            rules[k]=e.region;rows[k++]=r;terms+=e.region.bounds.size();
        }
        n=Math.max(4,Math.min(limit,(int)Math.cbrt(1800000./terms)));
        reduced=n<precision;
        if(limit==0){tooComplex=true;return;}
        for(int d=0;d<3;d++)step[d]=(hi[d]-lo[d])*(axis==d+1?fraction:1)/n;
        if(axis>0&&fraction==0)return;
        if(mode==Combine.OVERLAY){
            for(int i=0;i<size;i++)new Builder(i,i+1).build();
        }else{
            Builder builder=new Builder(0,size);
            builder.build();
            if(mode==Combine.INTERSECTION&&axis==0&&terms>1&&n>=32){
                for(int pass=0;pass<2&&!undefined&&!touchesBox&&faces.size()<2000;pass++){
                    if(!builder.focus())break;
                    localized=true;
                }
            }
        }
        volume=Math.max(0,volume);
    }
    double cutValue(){return axis==0?0:lo[axis-1]+step[axis-1]*n;}
    boolean contains(double x,double y,double z){
        if(x<lo[0]||x>hi[0]||y<lo[1]||y>hi[1]||z<lo[2]||z>hi[2])return false;
        if(axis>0&&(axis==1?x:axis==2?y:z)>cutValue())return false;
        boolean in=rules[0].contains(x,y,z);
        for(int i=1;i<count;i++){
            boolean next=rules[i].contains(x,y,z);
            if(mode==Combine.INTERSECTION)in&=next;
            else if(mode==Combine.DIFFERENCE)in&=!next;
            else in|=next;
        }
        return in;
    }
    private static final int[][] ORDER={{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
    private static final P[] CORNERS=new P[8];
    static {for(int i=0;i<8;i++)CORNERS[i]=new P(i&1,(i>>1)&1,i>>2);}
    private static final P[] NORMAL={new P(1,0,0),new P(0,1,0),new P(0,0,1)};
    private static final class Plane {
        final double[] samples;
        final int group;
        final boolean strict;
        final double[] f=new double[4],g=new double[3];
        double norm;
        boolean mixed;
        final RegionRule.Bound rule;
        Plane(int group,RegionRule.Bound rule,int size){
            this.group=group;this.rule=rule;this.strict=rule.strict;samples=new double[size];
        }
        double value(P p){return f[0]+g[0]*p.x+g[1]*p.y+g[2]*p.z;}
        double dot(P normal){return g[0]*normal.x+g[1]*normal.y+g[2]*normal.z;}
        void set(int[] order,int[] index){
            int negatives=0;
            for(int j=0;j<4;j++){
                f[j]=samples[index[j]];
                if(f[j]<0)negatives++;
                if(j>0)g[order[j-1]]=f[j]-f[j-1];
            }
            norm=Math.max(Math.abs(g[0]),Math.max(Math.abs(g[1]),Math.abs(g[2])));
            mixed=negatives>0&&negatives<4;
        }
    }

    // All tetrahedra sharing a node must use the same correction. Keys are
    // lattice coordinates before refinement, with sub-picocell rounding.
    private static final class Node {
        final long x,y,z;
        Node(double x,double y,double z){
            this.x=Math.round(x*1e12);this.y=Math.round(y*1e12);this.z=Math.round(z*1e12);
        }
        public int hashCode(){
            long h=(x*73856093L)^(y*19349663L)^(z*83492791L);
            return (int)(h^(h>>>32));
        }
        public boolean equals(Object o){
            if(!(o instanceof Node))return false;
            Node p=(Node)o;return p.x==x&&p.y==y&&p.z==z;
        }
    }
    private final class Builder {
        private final java.util.Map<Node,P> nodes=new java.util.HashMap<>();
        private final double[][] basis=new double[3][3];
        private final double[] delta=new double[3],position=new double[3],gradient=new double[3];
        private final boolean[] locked=new boolean[3];
        private final List<Plane> incident=new ArrayList<>();
        final int first,end,side=n+1,area=side*side;
        final int[] stride={1,side,area};
        final int[] origin=new int[3],index=new int[4];
        final P[] vertex=new P[4],inside=new P[4],outside=new P[4];
        final double[] a=new double[4],b=new double[4];
        final List<Plane> fields=new ArrayList<>(),active=new ArrayList<>();
        final boolean[] flags=new boolean[count];
        int owner;
        int[] axes;
        private final double[] offset=new double[3],step=SolidMesh.this.step.clone();
        Builder(int first,int end){
            this.first=first;this.end=end;
            for(int i=first;i<end;i++)for(RegionRule.Bound rule:rules[i].bounds){
                Plane plane=new Plane(i,rule,side*area);fields.add(plane);
            }
            sample();
        }
        private void sample(){
            for(Plane plane:fields){
                for(int k=0,p=0;k<=n;k++)for(int j=0;j<=n;j++)for(int u=0;u<=n;u++){
                    double value=plane.rule.value(lo[0]+offset[0]+step[0]*u,lo[1]+offset[1]+step[1]*j,lo[2]+offset[2]+step[2]*k);
                    if(!Double.isFinite(value)){undefined=true;value=1e20;}
                    plane.samples[p++]=Math.max(-1e20,Math.min(1e20,value));
                }
            }
        }
        // Grazing intersections can fit between lattice samples. Bound the
        // candidate cells using each field separately, allowing a one-node
        // halo even if none of the corners satisfies every constraint.
        boolean focus(){
            int[] min={n,n,n},max={0,0,0};
            for(int z=0,p=0;z<=n;z++)for(int y=0;y<=n;y++)for(int x=0;x<=n;x++,p++){
                boolean possible=true;
                for(Plane f:fields){
                    double[] s=f.samples;
                    if(s[p]<=0||x>0&&s[p-1]<=0||x<n&&s[p+1]<=0||y>0&&s[p-side]<=0||
                            y<n&&s[p+side]<=0||z>0&&s[p-area]<=0||z<n&&s[p+area]<=0)continue;
                    possible=false;break;
                }
                if(!possible)continue;
                min[0]=Math.min(min[0],x);min[1]=Math.min(min[1],y);min[2]=Math.min(min[2],z);
                max[0]=Math.max(max[0],x);max[1]=Math.max(max[1],y);max[2]=Math.max(max[2],z);
            }
            for(Face f:faces)for(P p:new P[]{f.a,f.b,f.c})for(int d=0;d<3;d++){
                double grid=(p.at(d)-offset[d])/step[d];
                min[d]=Math.min(min[d],(int)Math.floor(grid));max[d]=Math.max(max[d],(int)Math.ceil(grid));
            }
            for(int d=0;d<3;d++)if(min[d]>max[d]||min[d]<2||max[d]>n-2||max[d]-min[d]>.55*n)return false;
            for(int d=0;d<3;d++){
                offset[d]+=(min[d]-2)*step[d];
                step[d]*=(max[d]-min[d]+4.)/n;
            }
            // Local bounds are internal, never accept a new artificial cap.
            List<Face> before=new ArrayList<>(faces);
            List<Edge> seams=new ArrayList<>(edges);
            double original=volume;
            faces.clear();edges.clear();nodes.clear();volume=0;
            sample();build();
            if(!touchesBox&&!undefined)return true;
            faces.clear();faces.addAll(before);edges.clear();edges.addAll(seams);
            volume=original;touchesBox=false;return false;
        }
        void build(){
            int offset=1+side+area;
            for(int z=0;z<n;z++)for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                int base=z*area+y*side+x;
                boolean edge=x==0||y==0||z==0||x==n-1||y==n-1||z==n-1;
                if(!edge&&!crosses(base))continue;
                origin[0]=x;origin[1]=y;origin[2]=z;
                index[0]=base;index[3]=base+offset;
                vertex[0]=CORNERS[0];vertex[3]=CORNERS[7];
                for(int[] order:ORDER){
                    axes=order;
                    int u=order[0],w=order[2];
                    index[1]=base+stride[u];index[2]=base+offset-stride[w];
                    vertex[1]=CORNERS[1<<u];vertex[2]=CORNERS[7-(1<<w)];
                    active.clear();
                    for(Plane field:fields){
                        field.set(order,index);
                        if(field.mixed)active.add(field);
                    }
                    for(int j=0;j<active.size();j++)boundary(j);
                    if(origin[w]==0)split(new P[]{vertex[0],vertex[1],vertex[2]},0,-1,NORMAL[w].times(-1),false);
                    if(origin[u]==n-1)split(new P[]{vertex[1],vertex[2],vertex[3]},0,-1,NORMAL[u],axis==u+1&&fraction<1);
                }
            }
        }
        boolean crosses(int p){
            for(Plane f:fields){
                double[] v=f.samples;boolean s=v[p]<0;
                if((v[p+1]<0)!=s||(v[p+side]<0)!=s||(v[p+side+1]<0)!=s
                        ||(v[p+area]<0)!=s||(v[p+area+1]<0)!=s||(v[p+area+side]<0)!=s
                        ||(v[p+area+side+1]<0)!=s)return true;
            }
            return false;
        }
        P intersection(int i,int j){return inside[i].mix(outside[j],a[i]/(a[i]-b[j]));}
        void boundary(int which){
            Plane f=active.get(which);int in=0,out=0;
            for(int j=0;j<4;j++){
                if(f.f[j]<0){inside[in]=vertex[j];a[in++]=f.f[j];}
                else {outside[out]=vertex[j];b[out++]=f.f[j];}
            }
            P[] poly;
            if(in==2)poly=new P[]{intersection(0,0),intersection(0,1),intersection(1,1),intersection(1,0)};
            else{
                poly=new P[3];
                for(int i=0;i<3;i++)poly[i]=intersection(in==1?0:i,out==1?0:i);
            }
            // A boundary coincident with the clipping box is drawn by its cap.
            for(int d=0;d<3;d++){
                double t=origin[d]+poly[0].at(d);
                if(t!=0&&t!=n)continue;
                boolean same=true;
                for(P p:poly)if(origin[d]+p.at(d)!=t){same=false;break;}
                if(same)return;
            }
            split(poly,0,which,new P(f.g[0],f.g[1],f.g[2]),false);
        }

        // Partition a candidate face by the other planes. Only pieces with a
        // change in Boolean membership across them belong to the outer shell.
        void split(P[] poly,int from,int which,P normal,boolean section){
            for(int j=from;j<active.size();j++){
                if(j==which)continue;
                Plane plane=active.get(j);
                double eps=plane.norm*1e-10;
                boolean neg=false,pos=false;
                for(P p:poly){double f=plane.value(p);neg|=f< -eps;pos|=f>eps;}
                if(!neg&&!pos&&which>=0&&j<which)return;
                if(!neg||!pos)continue;
                List<P> less=new ArrayList<>(),more=new ArrayList<>();
                P previous=poly[poly.length-1];double last=plane.value(previous);
                for(P p:poly){
                    double value=plane.value(p);
                    if(last< -eps&&value>eps||last>eps&&value< -eps){
                        P cross=previous.mix(p,last/(last-value));
                        less.add(cross);more.add(cross);
                    }
                    if(value<=eps)less.add(p);if(value>=-eps)more.add(p);
                    last=value;previous=p;
                }
                if(mode!=Combine.INTERSECTION)split(more.toArray(new P[0]),j+1,which,normal,section);
                poly=less.toArray(new P[0]);
            }
            double x=0,y=0,z=0;
            for(P p:poly){x+=p.x;y+=p.y;z+=p.z;}
            P center=new P(x/poly.length,y/poly.length,z/poly.length);
            boolean before=member(center,normal,-1);
            int row=owner;
            boolean after=which>=0&&member(center,normal,1);
            if(before==after)return;
            if(!before)normal=normal.times(-1);
            if(which>=0)row=active.get(which).group;
            Plane field=which<0?null:active.get(which);
            P root=world(poly[0]),prev=world(poly[1]);
            double la=lighting(field,normal,poly[0]),lb=lighting(field,normal,poly[1]);
            for(int i=2;i<poly.length;i++){
                P next=world(poly[i]);
                double lc=lighting(field,normal,poly[i]);
                P r=poly[0],s=poly[i-1],t=poly[i];
                double u=s.x-r.x,v=s.y-r.y,w=s.z-r.z,dx=t.x-r.x,dy=t.y-r.y,dz=t.z-r.z;
                double orientation=(v*dz-w*dy)*normal.x+(w*dx-u*dz)*normal.y+(u*dy-v*dx)*normal.z;
                if(orientation!=0)emit(root,prev,next,orientation>0?1:-1,field,rows[row],section,la,lb,lc);
                prev=next;lb=lc;
            }
            if(field!=null)for(int i=0;i<poly.length;i++){
                P p=poly[i],q=poly[(i+1)%poly.length];
                boolean edge=false;
                for(int d=0;d<3;d++)if(p.at(d)==q.at(d)){
                    double t=origin[d]+p.at(d);
                    if(t==0||t==n)edge=true;
                }
                for(Plane other:fields){
                    if(other==field||other.norm==0)continue;
                    double eps=other.norm*1e-8;
                    if(Math.abs(other.value(p))<=eps&&Math.abs(other.value(q))<=eps
                            &&Math.abs(other.value(center))>eps)edge=true;
                }
                if(edge&&Math.abs(p.x-q.x)+Math.abs(p.y-q.y)+Math.abs(p.z-q.z)>1e-7)
                    edges.add(new Edge(world(p),world(q),rows[row]));
            }
        }
        // Interpolate the scalar field gradient within the same tetrahedron.
        // Each constraint keeps its own normal at an intersection seam.
        double lighting(Plane field,P normal,P p){
            double nx=normal.x,ny=normal.y,nz=normal.z;
            if(field!=null){
                double sign=field.dot(normal)<0?-1:1;
                nx=ny=nz=0;
                for(int j=0;j<4;j++){
                    double weight=(j==0?1:p.at(axes[j-1]))-(j==3?0:p.at(axes[j]));
                    for(int d=0;d<3;d++){
                        int t=origin[d]+(int)vertex[j].at(d);
                        int a=t==0?0:stride[d],b=t==n?0:stride[d];
                        double diff=(field.samples[index[j]+b]-field.samples[index[j]-a])/(a==0||b==0?1:2);
                        double value=weight*diff*sign;
                        if(d==0)nx+=value;else if(d==1)ny+=value;else nz+=value;
                    }
                }
            }
            nx*=(hi[0]-lo[0])/step[0];ny*=(hi[1]-lo[1])/step[1];nz*=(hi[2]-lo[2])/(.82*step[2]);
            double length=Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(length<1e-20)return .85;
            double diffuse=(-.43*nx-.49*ny+.75*nz)/length;
            return .88+.28*diffuse+.11*Math.pow(Math.max(0,diffuse),12);
        }
        boolean member(P p,P normal,int direction){
            java.util.Arrays.fill(flags,first,end,true);
            for(Plane f:fields){
                if(!flags[f.group])continue;
                double v=f.value(p);
                if(Math.abs(v)<=1e-10*f.norm)v=direction*f.dot(normal);
                if(v>0||v==0&&f.strict)flags[f.group]=false;
            }
            owner=first;
            if(mode==Combine.UNION){
                for(int i=first;i<end;i++)if(flags[i]){owner=i;return true;}
                return false;
            }
            if(!flags[first])return false;
            for(int i=first+1;i<end;i++)if(flags[i]==(mode==Combine.DIFFERENCE))return false;
            return true;
        }
        P world(P p){
            double x=origin[0]+p.x,y=origin[1]+p.y,z=origin[2]+p.z;
            Node key=new Node(x,y,z);
            P result=nodes.get(key);
            if(result!=null)return result;
            P base=new P(x*step[0],y*step[1],z*step[2]);
            incident.clear();
            for(Plane f:fields)if(f.norm>0&&Math.abs(f.value(p))<=1e-10*f.norm)incident.add(f);
            result=incident.isEmpty()?base:refine(base);
            if(offset[0]!=0||offset[1]!=0||offset[2]!=0)
                result=new P(result.x+offset[0],result.y+offset[1],result.z+offset[2]);
            nodes.put(key,result);
            return result;
        }
        // Solve the original equations, including simultaneous constraints at
        // seams. Orthogonalize gradients in cell units, fixing box/cut planes.
        // Reject large or unstable moves instead of crossing to another root.
        P refine(P base){
            for(int d=0;d<3;d++){
                position[d]=base.at(d)/step[d];
                locked[d]=position[d]<1e-10||position[d]>n-1e-10;
            }
            P current=base;
            double last=Double.POSITIVE_INFINITY;
            for(int pass=0;pass<=3;pass++){
                int rank=0;
                delta[0]=delta[1]=delta[2]=0;
                double error=0;
                double x=lo[0]+offset[0]+current.x,y=lo[1]+offset[1]+current.y,z=lo[2]+offset[2]+current.z;
                for(Plane f:incident){
                    RegionRule.Bound rule=f.rule;
                    double value=rule.value(x,y,z);
                    if(!Double.isFinite(value))return base;
                    error=Math.max(error,Math.abs(value)/f.norm);
                    if(rank==3||pass==3||pass==0&&incident.size()==1&&error<1e-11)continue;
                    double eps=1e-5;
                    gradient[0]=locked[0]?0:(rule.value(x+step[0]*eps,y,z)-value)/eps;
                    gradient[1]=locked[1]?0:(rule.value(x,y+step[1]*eps,z)-value)/eps;
                    gradient[2]=locked[2]?0:(rule.value(x,y,z+step[2]*eps)-value)/eps;
                    for(int d=0;d<3;d++)value+=delta[d]*gradient[d];
                    for(int i=0;i<rank;i++){
                        double[] q=basis[i];
                        double dot=q[0]*gradient[0]+q[1]*gradient[1]+q[2]*gradient[2];
                        for(int d=0;d<3;d++)gradient[d]-=dot*q[d];
                    }
                    double norm=Math.sqrt(gradient[0]*gradient[0]+gradient[1]*gradient[1]+gradient[2]*gradient[2]);
                    if(!(norm>1e-7*f.norm))continue;
                    for(int d=0;d<3;d++){
                        basis[rank][d]=gradient[d]/norm;
                        delta[d]-=value/norm*basis[rank][d];
                    }
                    rank++;
                }
                if(error<1e-10)return current;
                if(!(error<last)||rank==0)return error<1e-6?current:base;
                last=error;
                for(int d=0;d<3;d++){
                    position[d]+=delta[d];
                    if(!(position[d]>=0&&position[d]<=n&&Math.abs(position[d]-base.at(d)/step[d])<.28))return base;
                }
                current=new P(position[0]*step[0],position[1]*step[1],position[2]*step[2]);
            }
            return base;
        }
        void emit(P a,P b,P c,double sign,Plane field,int row,boolean section,double la,double lb,double lc){
            boolean cap=field==null;
            double ux=b.x-a.x,uy=b.y-a.y,uz=b.z-a.z,vx=c.x-a.x,vy=c.y-a.y,vz=c.z-a.z;
            double x=uy*vz-uz*vy,y=uz*vx-ux*vz,z=ux*vy-uy*vx;
            double size=Math.sqrt(x*x+y*y+z*z);
            if(!(size>0))return;
            volume+=sign*(x*a.x+y*a.y+z*a.z)/6;
            // For a smooth patch with vertices on the true boundary, the
            // mean quadratic sag is 3/4 of the centroid sag. Integrate its
            // displacement along the field gradient against oriented area.
            if(field!=null){
                double gx=field.g[0]/step[0],gy=field.g[1]/step[1],gz=field.g[2]/step[2];
                double value=field.rule.value(lo[0]+(a.x+b.x+c.x)/3,lo[1]+(a.y+b.y+c.y)/3,lo[2]+(a.z+b.z+c.z)/3);
                if(Math.abs(value)<.12*field.norm){
                    double correction=.375*sign*value*(x*gx+y*gy+z*gz)/(gx*gx+gy*gy+gz*gz);
                    if(Double.isFinite(correction))volume-=correction;
                }
            }
            if(section)sectionArea+=size*.5;
            if(cap&&!section)touchesBox=true;
            if(faces.size()>=180000||edges.size()>150000)throw new Dense();
            faces.add(new Face(a,b,c,row,cap,section,field==null?null:field.rule,la,lb,lc));
        }
    }
}
