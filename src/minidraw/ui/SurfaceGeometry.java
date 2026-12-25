package minidraw.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import minidraw.ui.GraphBook.Entry;
import minidraw.ui.SurfaceRaster.Vertex;

/** Camera-independent drawing commands. Reuse through rotations, resizing,
 * pan, zoom, projection changes and high-resolution exports. */
final class SurfaceGeometry {
    private final GraphBook key;
    private final List<Vertex> vertices=new ArrayList<>();
    private final List<Command> commands=new ArrayList<>();
    double low,high;
    boolean noSamples;
    SolidMesh solid;
    private static final class Command {
        final int row,a,b,c;
        final boolean ab,ac,wire;
        final double radius;
        final SolidMesh.Face face;
        Command(int row,Vertex a,Vertex b,Vertex c,boolean ab,boolean ac,boolean wire,double radius,SolidMesh.Face face){
            this.face=face;
            this.row=row;this.a=a.index;this.b=b.index;this.c=c==null?-1:c.index;
            this.ab=ab;this.ac=ac;this.wire=wire;this.radius=radius;
        }
    }
    SurfaceGeometry(GraphBook book){key=book.snapshot();}
    boolean matches(GraphBook b){
        if(key.mesh!=b.mesh||key.left!=b.left||key.right!=b.right||key.bottom!=b.bottom||key.top!=b.top||
                key.zmin!=b.zmin||key.zmax!=b.zmax||key.autoZ!=b.autoZ||key.degrees!=b.degrees||
                key.combine!=b.combine||key.cutAxis!=b.cutAxis||key.cutPosition!=b.cutPosition||
                key.intersections!=b.intersections||key.rows.size()!=b.rows.size())return false;
        for(int i=0;i<key.rows.size();i++){
            Entry x=key.rows.get(i),y=b.rows.get(i);
            if(x.visible3D()!=y.visible3D())return false;
            if(!x.visible3D())continue;
            if(x.kind!=y.kind||x.region!=y.region||x.a!=y.a||x.b!=y.b||x.c!=y.c||
                    x.limits!=y.limits||x.branches!=y.branches||x.rgb!=y.rgb||
                    x.width!=y.width||x.dashed!=y.dashed||x.surfaceStyle!=y.surfaceStyle||
                    !Objects.equals(x.start,y.start)||!Objects.equals(x.end,y.end))return false;
        }
        return true;
    }
    Vertex vertex(double x,double y,double z,int color){
        Vertex v=new Vertex(x,y,z,color);
        v.index=vertices.size();vertices.add(v);return v;
    }
    void triangle(int row,Vertex a,Vertex b,Vertex c,boolean ab,boolean ac,boolean wire){
        commands.add(new Command(row,a,b,c,ab,ac,wire,0,null));
    }
    void solid(SolidMesh.Face face,Vertex a,Vertex b,Vertex c,boolean mesh,boolean wire){
        commands.add(new Command(face.row,a,b,c,mesh,mesh,wire,0,face));
    }
    void segment(int row,Vertex a,Vertex b,double radius,boolean point){
        commands.add(new Command(row,a,b,null,false,false,point,radius,null));
    }
    void draw(GraphBook book,SurfaceScene scene,SurfaceRaster raster){
        int[] opacity=new int[book.rows.size()];
        for(int i=0;i<opacity.length;i++)opacity[i]=(book.rows.get(i).opacity*255+50)/100;
        Vertex[] screen=new Vertex[vertices.size()];
        for(int i=0;i<screen.length;i++)screen[i]=scene.screen(vertices.get(i));
        for(int i=0;i<commands.size();i++){
            Command p=commands.get(i);
            // Complemented row IDs identify seam highlights, excluded from picking.
            int alpha=p.row<0?Math.min(196,book.rows.get(~p.row).opacity*3):opacity[p.row];
            if(p.face!=null&&p.face.cap&&!p.face.section)alpha=(alpha*2+2)/3;
            if(p.c<0)raster.segment(p.row,alpha,screen[p.a],screen[p.b],p.radius,p.wire);
            else raster.triangle(p.row,alpha,screen[p.a],screen[p.b],screen[p.c],p.ab,p.ac,p.wire,p.face);
        }
    }
}
