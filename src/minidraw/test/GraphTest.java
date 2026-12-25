package minidraw.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Collections;
import minidraw.io.ProjectFile;
import static minidraw.ui.GraphBook.*;

public final class GraphTest {
    private static int count;
    static void test(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
        count++;
    }
    static void approx(double v,double expected) {
        test(Math.abs(v-expected)<1e-6,v+" != "+expected);
    }
    static GraphBook parse(String... expressions) {
        GraphBook b=GraphBook.of(expressions);
        for(Entry e:b.rows)test(e.error==null,e.text+" "+e.error);
        return b;
    }
    static BufferedImage image;
    static GraphRenderer render(GraphBook b){
        GraphRenderer r=new GraphRenderer(b,960,630,true);
        image=new BufferedImage(960,630,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        try{r.paint(g);}finally{g.dispose();}
        return r;
    }
    public static void main(String[] args)throws Exception {
        GraphBook b=GraphBook.demo();
        approx(b.rows.get(0).y(Math.PI/2),2);approx(b.rows.get(1).y(4),1);
        b.rows.get(2).text="a=-3";b.compile();approx(b.rows.get(0).y(Math.PI/2),-3);
        b=parse("y=ax^2+bx+c","a=2","b=-1","c=0.5","f(x)=sin(x)","g(x)=f(2x)","f'(x)","g(pi/4)","integral(f(x),0,pi)");
        approx(b.rows.get(0).y(3),15.5);approx(b.rows.get(6).y(0),1);approx(b.rows.get(7).value,1);approx(b.rows.get(8).value,2);
        b.degrees=true;b.compile();approx(b.rows.get(4).y(90),1);
        b=parse("y=2x+1{-3<x<=2}","y={x<0:-x,x^2}","x=2y","x^2+y^2≤16","(1,2)","(2cos(t),3sin(t))","r=4cos(3θ)");
        test(Double.isNaN(b.rows.get(0).y(-3)),"restriction");approx(b.rows.get(0).y(2),5);
        approx(b.rows.get(1).y(-2),2);approx(b.rows.get(1).y(2),4);
        approx(b.rows.get(2).x(5),10);
        test(b.rows.get(3).kind==Kind.IMPLICIT&&b.rows.get(3).shade(),"implicit");
        test(b.rows.get(4).kind==Kind.POINT&&b.rows.get(5).kind==Kind.PARAMETRIC&&b.rows.get(6).kind==Kind.POLAR,"types");
        render(b);
        b=parse("x^2+y^2<=9");b.grid=false;b.axisX=b.axisY=false;
        GraphRenderer p=render(b);
        test(p.nearest((int)p.px(3),(int)p.py(0))!=null,"contour");
        test(image.getRGB(480,315)!=Color.WHITE.getRGB()&&image.getRGB(100,100)==Color.WHITE.getRGB(),"disk");
        b=parse("-2<x<3");b.grid=false;b.axisX=b.axisY=false;render(b);
        test(image.getRGB(480,315)!=Color.WHITE.getRGB()&&image.getRGB(10,315)==Color.WHITE.getRGB(),"interval");
        b=parse("y>2x");b.grid=false;b.axisX=b.axisY=false;render(b);
        test(image.getRGB(480,250)!=Color.WHITE.getRGB()&&image.getRGB(480,400)==Color.WHITE.getRGB(),"inequality");
        b=parse("y=1/x");b.cx=.00001;b.axisX=b.axisY=b.grid=false;render(b);
        test(image.getRGB(480,315)==Color.WHITE.getRGB(),"pole");
        b=parse("y=x^2-1","y=2");b.active=0;
        p=render(b);
        test(p.special.size()==5,"landmarks "+p.special.size());
        for(double s:new double[]{.00001,.02,1,15,52,3000,1e8}) {
            double step=GraphRenderer.step(s,0);
            test(step*s>=45.99&&step*s<=116,"steps");
        }
        test(GraphRenderer.tick(-Math.PI/2,Math.PI/2,true).equals("−π/2"),"pi tick");
        double x=p.x(132),y=p.y(544);
        GraphPlane.scale(b,1.25,2.5,132,544,960,630);p=render(b);
        approx(p.x(132),x);approx(p.y(544),y);
        b=parse("");b.rows.get(0).table=new double[][]{{0,1},{1,3},{2,5}};b.rows.get(0).regression=true;
        b.compile();approx(b.rows.get(0).slope,2);approx(b.rows.get(0).intercept,1);approx(b.rows.get(0).rSquared,1);
        b=parse("f(x)=sin(x)","a=4","y=a*f(x)");b.cx=5;b.cy=-2;b.stepX=Math.PI/2;b.piX=true;
        ProjectFile project=new ProjectFile(Collections.emptyList(),1,0,0,false,true,true);
        project.graph=b;project.graphMode=true;
        Path file=Files.createTempFile("GraphTest",".minidraw");
        try{
            project.save(file);
            ProjectFile copy=ProjectFile.load(file);
            test(copy.graphMode,"mode");copy.graph.validate();
            approx(copy.graph.cx,5);approx(copy.graph.cy,-2);approx(copy.graph.stepX,Math.PI/2);
            approx(copy.graph.rows.get(2).y(Math.PI/2),4);
        } finally{Files.deleteIfExists(file);}
        b=GraphBook.of("y=ax+b","sin(","y=cos(x)");
        test(b.unknown(b.rows.get(0)).equals("a, b"),"slider suggestion");
        test(b.rows.get(1).error!=null&&b.rows.get(2).error==null,"isolate invalid rows");
        System.out.println("GraphTest OK  "+count);
    }
}
