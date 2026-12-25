package minidraw.ui;

import com.google.gson.Gson;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Collections;
import java.util.List;
import minidraw.io.ProjectFile;
import static minidraw.ui.GraphBook.*;

/** Pixel, depth, expression, and persistence checks for the spatial worksheet. */
public final class SurfaceTest {
    private static int checks;
    private static final int W=540,H=450,X=W/2,Y=216;
    private static BufferedImage img;
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        checks++;
    }
    private static SurfaceScene paint(GraphBook b){
        b.validate();
        img=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        SurfaceScene scene=new SurfaceScene(b,W,H,img);
        try{scene.paint(g,img);}finally{g.dispose();}
        return scene;
    }
    private static int pixel(){return img.getRGB(X,Y)&0xffffff;}
    private static int red(){return pixel()>>16;}
    private static int blue(){return pixel()&255;}
    private static int[] frame(){return img.getRGB(0,0,W,H,null,0,W);}
    private static void planes(){
        GraphBook b=GraphBook.of("z=1","z=-1","z=1+","z=100");
        b.space=true;b.pitch=85;b.autoZ=false;b.zmin=-2;b.zmax=2;
        b.grid=false;b.intersections=false;
        Entry high=b.rows.get(0),low=b.rows.get(1);
        high.opacity=low.opacity=100;high.rgb=0xff0000;low.rgb=0x0000ff;
        high.surfaceStyle=low.surfaceStyle=SurfaceStyle.SMOOTH;
        b.rows.get(3).hidden=true;
        for(double yaw:new double[]{0,31,90,137,250,357}){
            b.yaw=yaw;
            SurfaceScene scene=paint(b);
            check(scene.surfaces==2,"hidden/invalid");
            check(red()>200&&blue()<10,"upper plane occludes lower "+yaw);
            List<SurfaceScene.Hit> hits=scene.hits(X,Y);
            check(hits.size()==2&&hits.get(0).z==1&&hits.get(1).z==-1,"front to back "+yaw);
            check(scene.hits(2,2).isEmpty(),"outside box");
        }
        int first=pixel();
        Collections.swap(b.rows,0,1);paint(b);check(pixel()==first,"independent of list order");
        high.opacity=50;paint(b);
        check(Math.abs(red()-blue())<4&&red()>115&&red()<135,"half opacity "+Integer.toHexString(pixel()));
        int mixed=pixel();
        Collections.swap(b.rows,0,1);paint(b);check(pixel()==mixed,"layer order and alpha");
        high.opacity=0;
        SurfaceScene scene=paint(b);
        check(scene.surfaces==1&&scene.hits(X,Y).size()==1&&blue()>220,"transparent excluded");
        high.opacity=100;b.pitch=-85;paint(b);check(blue()>220&&red()<20,"below");
        b.pitch=85;high.hidden=true;paint(b);check(blue()>220,"hide");
        low.hidden=true;scene=paint(b);check(scene.surfaces==0&&scene.noSamples&&pixel()==0xffffff,"empty");
        b.autoZ=true;high.hidden=low.hidden=false;scene=paint(b);
        check(scene.low==-1&&scene.high==1,"shared automatic bounds");
        high.surfaceStyle=SurfaceStyle.WIRE;b.pitch=70;
        paint(b);int[] wire=frame();
        high.surfaceStyle=SurfaceStyle.SMOOTH;paint(b);
        check(!java.util.Arrays.equals(wire,frame()),"wire style");
    }
    private static void crossings(){
        GraphBook b=GraphBook.of("z=x","z=-x");
        b.pitch=70;b.autoZ=false;b.zmin=-3;b.zmax=3;b.intersections=false;
        paint(b);int[] original=frame();b.intersections=true;paint(b);
        int[] marked=frame();int changed=0;
        for(int i=0;i<marked.length;i++)if(original[i]!=marked[i])changed++;
        check(changed>70&&changed<4000,"local intersection "+changed);
        b=GraphBook.of("z=x+y{x^2+y^2<=9}","z={x<0:-y,y}","(1,2,3)","(cos(t),sin(t),t)");
        for(Entry e:b.rows)check(e.error==null,"parse "+e.text+" "+e.error);
        check(b.rows.get(0).eval(1,1,0)==2&&Double.isNaN(b.rows.get(0).eval(3,2,0)),"disk");
        check(b.rows.get(1).eval(-1,1,0)==-1&&b.rows.get(1).eval(1,1,0)==1,"piecewise");
        check(b.rows.get(2).kind==Kind.POINT3D&&b.rows.get(3).kind==Kind.PATH3D,"triples");
        check(paint(b).high>=6.28,"path bounds");
        b=GraphBook.sphere();
        SurfaceScene scene=paint(b);
        List<SurfaceScene.Hit> hits=scene.hits(X,Y);
        check(hits.size()==3,"sphere front, plane, sphere rear "+hits.size());
        for(SurfaceScene.Hit h:hits)if(h.row==0)check(Math.abs(h.x*h.x+h.y*h.y+h.z*h.z-16)<1e-7,"sphere equation");
        b.rows.get(0).hidden=true;
        check(paint(b).hits(X,Y).size()==1,"only plane");
        b=GraphBook.of("x^2+y^2+z^2=a^2","a=3","z=b*x","b=1");
        check(b.rows.get(0).implicit3D&&b.rows.get(0).eval(0,0,3)==0,"implicit slider");
        check(paint(b).surfaces==2,"implicit+explicit");
        b=GraphBook.of("z=0","z=sqrt(-1)","z=sin(");
        check(paint(b).hits(X,Y).size()==1,"undefined samples");
    }
    private static void roundTrip()throws Exception{
        GraphBook b=GraphBook.layers();b.intersections=false;
        b.orthographic=b.equalUnits=true;b.zoom3=1.2;b.panX=.04;b.panY=-.07;b.mesh=77;
        b.rows.get(1).hidden=true;b.rows.get(2).surfaceStyle=SurfaceStyle.WIRE;
        paint(b);int[] pixels=frame();
        ProjectFile p=new ProjectFile(Collections.emptyList(),1,0,0,false,true,true);
        p.graph=b;p.graphMode=true;
        Path file=Files.createTempFile("SurfaceTest",".minidraw");
        try{
            p.save(file);GraphBook copy=ProjectFile.load(file).graph;
            check(copy.zoom3==1.2&&copy.panX==.04&&copy.panY==-.07&&copy.mesh==77
                    &&copy.orthographic&&copy.equalUnits,"camera and quality saved");
            check(!copy.intersections&&copy.space&&copy.rows.get(1).hidden,"settings");
            check(copy.rows.get(2).surfaceStyle==SurfaceStyle.WIRE&&copy.rows.get(0).opacity==88,"styles");
            paint(copy);check(java.util.Arrays.equals(pixels,frame()),"pixels round trip");
        }finally{Files.deleteIfExists(file);}
        GraphBook old=new Gson().fromJson("{\"palette\":\"TRANSLUCENT\",\"rows\":[{\"text\":\"z=2\"}]}",GraphBook.class);
        old.validate();check(old.zoom3==1&&!old.orthographic&&!old.equalUnits,"legacy camera defaults");
        check(old.rows.get(0).opacity==48&&old.rows.get(0).visible3D(),"4.2 palette");
    }
    private static void camera(){
        GraphBook b=GraphBook.sphere();
        paint(b);
        SurfaceGeometry geometry=b.geometry;
        b.yaw=0;b.pitch=45;b.panX=.04;b.panY=-.03;
        double x=(.44-.5-b.panX)/b.zoom3,y=(.48-.48-b.panY)/b.zoom3;
        GraphPlane.zoomCamera(b,2,.44,.48);
        check(Math.abs((.44-.5-b.panX)/b.zoom3-x)<1e-12&&Math.abs((.48-.48-b.panY)/b.zoom3-y)<1e-12,
                "zoom anchored under cursor");
        b.orthographic=true;
        SurfaceScene scene=new SurfaceScene(b,W,H,img);
        check(b.geometry==geometry,"camera reuses all samples");
        check(scene.hits(X,Y).size()==3,"orthographic projection");
        b.rows.get(0).opacity=35;
        new SurfaceScene(b,W,H,img);
        check(b.geometry==geometry,"opacity reuses mesh");
        b.rows.get(0).rgb^=0xffff;
        new SurfaceScene(b,W,H,img);
        check(b.geometry!=geometry,"refresh color");
        geometry=b.geometry;b.rows.get(2).text="a=1";b.compile();
        new SurfaceScene(b,W,H,img);
        check(b.geometry!=geometry,"formula invalidation");
        b=GraphBook.solidExample(2);
        scene=new SurfaceScene(b,W,H,img);
        SolidMesh m=scene.solid;
        GraphPlane.zoomCamera(b,35,.52,.49);b.yaw=-82;
        scene=new SurfaceScene(b,W,H,img);
        check(b.zoom3==20&&m==scene.solid,"camera-only zoom");
        GraphPlane.zoomCamera(b,1e-6,.52,.49);check(b.zoom3==.15,"min zoom");
        GraphBook snapshot=b.snapshot();
        b.rows.get(0).hidden=true;b.compile();
        check(!snapshot.rows.get(0).hidden&&snapshot.rows.get(0).region!=b.rows.get(0).region,"snapshot isolation");
    }
    private static void queue()throws Exception{
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
        java.util.List<SurfaceFrames.Frame> shown=new java.util.ArrayList<>();
        javax.swing.SwingUtilities.invokeAndWait(()->{
            GraphBook original=GraphBook.layers();
            SurfaceFrames frames=new SurfaceFrames(frame->{
                shown.add(frame);done.countDown();
            });
            frames.submit(new SurfaceFrames.Frame(original,320,240,320,240,true));
            frames.reset(true);
            for(int j=1;j<=100;j++){
                original.yaw=j;
                frames.submit(new SurfaceFrames.Frame(original,320,240,320,240,j!=100));
            }
            original.rows.clear();
        });
        check(done.await(20,java.util.concurrent.TimeUnit.SECONDS),"background renderer completed");
        check(shown.size()==1&&shown.get(0)!=null&&shown.get(0).book.yaw==100&&!shown.get(0).preview&&
                shown.get(0).scene.surfaces==3,"obsolete work ignored and pending frames coalesced");
    }
    public static void main(String[] args)throws Exception{
        planes();crossings();roundTrip();camera();queue();
        System.out.println("SurfaceTest OK  "+checks);
    }
}
