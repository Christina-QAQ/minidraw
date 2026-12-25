package minidraw.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Collections;
import minidraw.io.ProjectFile;
import static minidraw.ui.GraphBook.*;

public final class SolidTest {
    private static int count;
    private static void check(boolean yes,String message){
        if(!yes)throw new AssertionError(message);
        count++;
    }
    private static void near(double v,double expected,double tolerance){
        check(Math.abs(v-expected)<=tolerance,"expected "+expected+" but got "+v);
    }
    private static GraphBook graph(String... expr){
        GraphBook b=GraphBook.of(expr);b.space=true;b.left=b.bottom=b.zmin=-5;b.right=b.top=b.zmax=5;
        b.autoZ=false;b.mesh=36;
        for(Entry e:b.rows)check(e.error==null,e.text+" "+e.error);
        return b;
    }
    private static SolidMesh mesh(GraphBook b){return SolidMesh.get(b,b.zmin,b.zmax);}
    private static void planeCases(){
        GraphBook b=graph("z>=0","x≤0","y>=0");
        SolidMesh s=mesh(b);
        near(s.volume,125,1e-7);
        check(s.contains(-2,1,3)&&!s.contains(1,1,3),"octant");
        check(s.touchesBox,"bounded by window");
        b.yaw=120;check(mesh(b)==s,"reuse on rotation");
        b.rows.get(2).hidden=true;near(mesh(b).volume,250,1e-7);
        b.rows.get(0).opacity=0;near(mesh(b).volume,500,1e-7);
        b.rows.get(1).hidden=true;check(mesh(b)==null,"no effective rules");
        b=graph("z>=0","z<=-1");
        check(mesh(b).faces.isEmpty(),"disjoint slabs");
        b=graph("z>=0","z<=0");
        check(mesh(b).faces.isEmpty(),"zero volume");
        b=graph("0.01<z<=0.02");
        check(!mesh(b).contains(0,0,.01)&&mesh(b).contains(0,0,.02),"open/closed endpoints");
        near(mesh(b).volume,1,1e-7);
        b=graph("-2<=x<=2","-3<=y<=3","-1≤z≤1");
        near(mesh(b).volume,48,1e-7);
        b.cutAxis=1;b.cutPosition=.5;
        near(mesh(b).volume,24,1e-7);near(mesh(b).sectionArea,12,1e-7);
        b.cutAxis=2;near(mesh(b).sectionArea,8,1e-7);
        b.cutAxis=3;near(mesh(b).sectionArea,24,1e-7);
        b=graph("z>=1","z>=1");near(mesh(b).volume,400,1e-6);
        b=graph("z>=0","z<=0");b.combine=Combine.UNION;near(mesh(b).volume,1000,1e-6);
        b=graph("z<=0","z>=2");b.combine=Combine.UNION;near(mesh(b).volume,800,1e-6);
        b=graph("z<=3","z>=1");b.combine=Combine.DIFFERENCE;near(mesh(b).volume,600,1e-6);
        b=graph("(x>0)&&(z<1)","y<0");near(mesh(b).volume,150,1e-6);
        check(Boolean.FALSE.equals(b.inRegion(0,-1,0)),"strict point");
        b=graph("x>=0,y<=0","z<1");near(mesh(b).volume,150,1e-6);
        check(Boolean.TRUE.equals(b.inRegion(0,-1,0)),"closed point");
        b=graph("x>0 ∧ z<1","y<0");near(mesh(b).volume,150,1e-6);
        b=graph("z<=1{x<=0,y>=0}");near(mesh(b).volume,150,1e-6);
        b=graph("z≤1{max(x,y)<0}");near(mesh(b).volume,150,.7);
        b=graph("z >= a and x<=0","a=2");near(mesh(b).volume,150,1e-6);
        b.rows.get(1).text="a=1";b.compile();near(mesh(b).volume,200,1e-6);
        b=graph("x^2+y^2≤9");check(b.rows.get(0).kind==Kind.IMPLICIT&&b.rows.get(0).curve(),"2D compatibility");
        near(mesh(b).volume,90*Math.PI,1.3);
        b=graph("z<=1","z>3");b.combine=Combine.OVERLAY;
        check(mesh(b).contains(0,0,4)&&!mesh(b).contains(0,0,2),"overlay");
    }
    private static void roundCases()throws Exception{
        GraphBook b=graph("x^2+y^2+z^2<=16");b.mesh=50;
        SolidMesh s=mesh(b);
        near(s.volume,4*Math.PI*64/3,.65);check(!s.touchesBox,"closed sphere");
        b.cutAxis=3;near(mesh(b).volume,2*Math.PI*64/3,.4);
        near(mesh(b).sectionArea,16*Math.PI,.15);
        b=graph("x^2+y^2+z^2<=16","z>=0");
        near(mesh(b).volume,2*Math.PI*64/3,.7);
        b=graph("(x+1)^2+y^2+z^2<=9","(x-1)^2+y^2+z^2<=9");
        b.mesh=48;
        double lens=Math.PI*14*16/12;
        near(mesh(b).volume,lens,.5);
        b.combine=Combine.UNION;near(mesh(b).volume,72*Math.PI-lens,.8);
        b.combine=Combine.DIFFERENCE;near(mesh(b).volume,36*Math.PI-lens,.5);
        Collections.swap(b.rows,0,1);check(mesh(b).contains(3,0,0),"difference order");
        b.cutAxis=2;b.cutPosition=.78;
        SolidMesh before=mesh(b);
        ProjectFile file=new ProjectFile(Collections.emptyList(),1,0,0,false,true,true);
        file.graph=b;file.graphMode=true;
        Path path=Files.createTempFile("solid",".minidraw");
        try{
            file.save(path);GraphBook copy=ProjectFile.load(path).graph;copy.validate();
            check(copy.combine==Combine.DIFFERENCE&&copy.cutAxis==2&&copy.cutPosition==.78,"save settings");
            near(mesh(copy).volume,before.volume,1e-7);
        }finally{Files.deleteIfExists(path);}
        b=graph("x^2+y^2+z^2<=16","z>=0","z=x","(0,0,1)");
        BufferedImage target=new BufferedImage(640,500,BufferedImage.TYPE_INT_RGB);
        SurfaceScene scene=new SurfaceScene(b,640,500,target);
        Graphics2D g=target.createGraphics();
        try{scene.paint(g,target);}finally{g.dispose();}
        check(scene.solid.count==2&&scene.surfaces==1,"mixed scene");
        check(scene.hits(320,240).size()>=2,"multiple layers");
        check(target.getRGB(320,240)!=Color.WHITE.getRGB(),"paint");
        check(GraphBook.of("z<=").rows.get(0).error!=null,"syntax");
    }
    private static void precision(){
        GraphBook b=graph("x^2+y^2+z^2<=16");b.mesh=54;
        near(mesh(b).volume,256*Math.PI/3,.001);
        b=graph("x^2+y^2<=9","y^2+z^2<=9","x^2+z^2<=9");b.mesh=54;
        SolidMesh s=mesh(b);
        near(s.volume,8*(2-Math.sqrt(2))*27,.002);
        double worst=0;
        for(SolidMesh.Edge edge:s.edges){
            for(SolidMesh.P p:new SolidMesh.P[]{edge.a,edge.b}){
                double x=p.x-5,y=p.y-5,z=p.z-5;
                double[] r={Math.abs(x*x+y*y-9),Math.abs(y*y+z*z-9),Math.abs(x*x+z*z-9)};
                java.util.Arrays.sort(r);
                worst=Math.max(worst,r[1]);
            }
        }
        check(!s.edges.isEmpty()&&worst<1e-6,"seams satisfy two equations "+worst);
        check(!s.reduced,"sample budget");
        b=graph("x>=.021","x<=.031","z<=5");b.mesh=54;
        near(mesh(b).volume,1,1e-8);
        for(double d:new double[]{2,5.12,5.95,5.99,5.999,6,6.01}){
            String tail="^2+(y-.157)^2+(z+.087)^2<=9";
            b=graph("(x-"+(.033+d/2)+")"+tail,"(x+"+(d/2-.033)+")"+tail);
            b.mesh=54;s=mesh(b);
            double exact=d>=6?0:Math.PI*(12+d)*(6-d)*(6-d)/12;
            near(s.volume,exact,exact*.0001+1e-12);
            if(d>=6)check(s.faces.isEmpty(),"no phantom lens");
            if(d==5.999)check(s.localized&&s.contains(.033,.157,-.087),"grazing intersection");
        }
        b=graph("x^2+y^2+z^2<=16");b.mesh=54;b.orthographic=b.equalUnits=true;
        b.zoom3=1.3;b.panX=.09;b.panY=-.04;
        BufferedImage target=new BufferedImage(640,500,BufferedImage.TYPE_INT_RGB);
        SurfaceScene scene=new SurfaceScene(b,640,500,target);
        java.util.List<SurfaceScene.Hit> hits=scene.hits(400,250);
        check(hits.size()==2,"front and back of solid");
        for(SurfaceScene.Hit h:hits)near(h.x*h.x+h.y*h.y+h.z*h.z,16,1e-7);
        b.cutAxis=3;b.cutPosition=.5;b.pitch=90;
        scene=new SurfaceScene(b,640,500,target);
        hits=scene.hits(400,250);
        check(hits.size()==2,"cut sphere");
        near(hits.get(0).z,0,1e-8);
    }

    public static void main(String[] args)throws Exception{
        planeCases();roundCases();precision();
        System.out.println("SolidTest OK  "+count);
    }
}
