package minidraw.ui;

import minidraw.ui.SurfaceRaster.Vertex;

/**
 * Dual grid for F(x,y,z)=0. A mixed cell contributes a vertex at the mean
 * of its edge crossings. Each sign-changing lattice edge connects four cells.
 */
final class SurfaceNets {
    interface Project {
        Vertex vertex(double x,double y,double z,double light);
        void quad(Vertex a,Vertex b,Vertex c,Vertex d);
    }
    private final int n,side,plane;
    private final double[] field;
    private final Vertex[] vertices;
    private final int[] offsets;
    private final Project project;
    private final GraphBook.Entry equation;
    private final double x0,y0,z0,sx,sy,sz;
    private static final int[] EDGE={0,1,2,3,4,5,6,7, 0,2,1,3,4,6,5,7, 0,4,1,5,2,6,3,7};
    int faces;
    SurfaceNets(GraphBook.Entry e,GraphBook b,double low,double high,int n,Project project){
        this.n=n;side=n+3;plane=side*side;
        this.project=project;equation=e;
        x0=b.left;y0=b.bottom;z0=low;
        sx=(b.right-x0)/n;sy=(b.top-y0)/n;sz=(high-low)/n;
        offsets=new int[]{0,1,side,side+1,plane,plane+1,plane+side,plane+side+1};
        field=new double[plane*side];vertices=new Vertex[field.length];
        // Duplicate end samples so surfaces reach the exact limits of the box.
        for(int k=0,p=0;k<side;k++){
            double z=low+(high-low)*unit(k);
            for(int j=0;j<side;j++){
                double y=b.bottom+(b.top-b.bottom)*unit(j);
                for(int i=0;i<side;i++)field[p++]=e.eval(b.left+(b.right-b.left)*unit(i),y,z);
            }
        }
        for(int k=0;k<=n+1;k++)for(int j=0;j<=n+1;j++){
            for(int i=0,p=k*plane+j*side;i<=n+1;i++,p++){
                cell(p,i,j,k);
                if(vertices[p]==null)continue;
                if(j>0&&k>0)connect(p,1,side,plane);
                if(i>0&&k>0)connect(p,side,1,plane);
                if(i>0&&j>0)connect(p,plane,1,side);
            }
        }
    }
    private double unit(int i){return Math.max(0,Math.min(1,(i-1.)/n));}
    private void connect(int p,int along,int u,int v){
        if((field[p]<0)==(field[p+along]<0))return;
        Vertex b=vertices[p-u],c=vertices[p-u-v],d=vertices[p-v];
        if(b==null||c==null||d==null)return;
        project.quad(vertices[p],b,c,d);faces++;
    }
    private void cell(int p,int i,int j,int k){
        int signs=0;
        for(int c=0;c<8;c++){
            double f=field[p+offsets[c]];
            if(!Double.isFinite(f))return;
            if(f<0)signs|=1<<c;
        }
        if(signs==0||signs==255)return;
        double x=0,y=0,z=0,gx=0,gy=0,gz=0;
        int count=0;
        for(int edge=0;edge<24;edge+=2){
            int a=EDGE[edge],b=EDGE[edge+1];
            double f=field[p+offsets[a]],g=field[p+offsets[b]];
            if(edge<8)gx+=g-f;else if(edge<16)gy+=g-f;else gz+=(g-f)/.82;
            if((f<0)==(g<0))continue;
            double t=f/(f-g);
            x+=(a&1)+(edge<8?t:0);
            y+=((a>>1)&1)+(edge>=8&&edge<16?t:0);
            z+=(a>>2)+(edge>=16?t:0);
            count++;
        }
        double norm=Math.sqrt(gx*gx+gy*gy+gz*gz);
        double diffuse=norm>1e-15?(-.42*gx-.55*gy+.72*gz)/norm:0;
        double light=.74+.45*Math.max(0,diffuse);
        // Move the mean crossing back onto the equation along the averaged
        // cell normal. Restrict corrections to the cell and require improvement.
        x/=count;y/=count;z/=count;
        gx*=.25;gy*=.25;gz*=.82*.25;
        double denom=gx*gx+gy*gy+gz*gz;
        if(denom>0&&i>0&&j>0&&k>0&&i<=n&&j<=n&&k<=n){
            double a=x0+(i-1)*sx,b=y0+(j-1)*sy,c=z0+(k-1)*sz;
            double value=equation.eval(a+x*sx,b+y*sy,c+z*sz);
            for(int q=0;q<2&&Math.abs(value)>1e-12;q++){
                double u=x-value*gx/denom,v=y-value*gy/denom,w=z-value*gz/denom;
                if(u<0||u>1||v<0||v>1||w<0||w>1)break;
                double next=equation.eval(a+u*sx,b+v*sy,c+w*sz);
                if(!(Math.abs(next)<Math.abs(value)))break;
                x=u;y=v;z=w;value=next;
            }
        }
        vertices[p]=project.vertex(pos(i,x),pos(j,y),.82*pos(k,z),light);
    }
    private double pos(int i,double f){
        return i==0?-1:i==n+1?1:2*(i-1+f)/n-1;
    }
}
