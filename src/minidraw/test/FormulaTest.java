package minidraw.ui;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.Collections;
import javax.swing.*;
import minidraw.io.ProjectFile;
import minidraw.shape.*;
import static minidraw.ui.GraphBook.*;

public final class FormulaTest {
    static int count;
    static void check(boolean ok,String msg){
        if(!ok)throw new AssertionError(msg);
        count++;
    }
    static void near(double actual,double expected){check(Math.abs(actual-expected)<1e-7,actual+" expected "+expected);}
    static void type(FormulaField f,String s){
        for(char c:s.toCharArray()){
            f.processKeyEvent(new KeyEvent(f,KeyEvent.KEY_TYPED,1,0,KeyEvent.VK_UNDEFINED,c));
            f.rowHeight();
        }
    }
    static void expect(FormulaField f,String s){check(f.getText().equals(s),f.getText()+" expected "+s);}
    static GraphBook parse(String... text){
        GraphBook b=GraphBook.of(text);
        for(Entry e:b.rows)check(e.error==null,e.text+" "+e.error);
        return b;
    }
    static void input(){
        FormulaField f=new FormulaField("");
        type(f,"z=(x^2-y^2)/4");
        expect(f,"z=(x^(2)-y^(2))/(4)");
        near(parse(f.getText()).rows.get(0).eval(5,3,0),4);
        f.arrow(1,false);check(f.getCaretPosition()==f.getText().length(),"exit fraction");
        f.selectAll();type(f,"y=sqrt(x^2+1)+3");
        expect(f,"y=sqrt(x^(2)+1)+3");
        near(parse(f.getText()).rows.get(0).y(0),4);
        f.selectAll();type(f,"a_1=2");expect(f,"a_(1)=2");
        String slider=f.getText();
        f.selectAll();type(f,"y=a_1^2*x");
        near(parse(slider,f.getText()).rows.get(1).y(3),12);
        f.selectAll();type(f,"x^2/4");expect(f,"(x^(2))/(4)");
        f.selectAll();f.erase();f.input("frac");
        expect(f,"()/()");type(f,"12");
        int d=f.vertical(false);check(d==6,"down "+d);
        f.setCaretPosition(d);type(f,"sqrt(9)");
        check(f.vertical(true)>0,"up");
        near(parse(f.getText()).rows.get(0).value,4);
        MathLayout m=new MathLayout(f,f.getText());
        Rectangle r=m.stops[1];
        check(m.nearest(r.x,(int)r.getCenterY(),0,f.getText().length())==1,"hit numerator");
        f.selectAll();type(f,"x/");f.erase();expect(f,"x");
        f.selectAll();type(f,"x+2");f.selectAll();f.input("√");expect(f,"sqrt(x+2)");
        f.selectAll();f.replaceSelection("\\frac{\\sqrt{x^{2}+1}}{a_{1}}");
        near(parse(slider,f.getText()).rows.get(1).y(0),.5);
        f.selectAll();f.toggle();f.input("1/2");expect(f,"1/2");f.toggle();
        f.selectAll();type(f,"sqrt(x^2+y^2)");expect(f,"sqrt(x^(2)+y^(2))");
        check(f.getCaretPosition()==f.getText().length(),"exit root");
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(FormulaTest::input);
        GraphBook angle=parse("z=sin(x)+cos(y)");
        angle.degrees=true;angle.compile();near(angle.surfaceEntry().eval(90,0,0),2);
        for(int yaw:new int[]{0,38,90,137,213,359}){
            Function3DConfig cfg=new Function3DConfig("0",-8,8,-8,8,24,yaw,29,
                    Function3DConfig.ColorMode.SPECTRUM,true,false);
            Function3DShape shape=new Function3DShape(0,0,ShapeStyle.of(Color.BLUE,1),cfg);
            shape.extendTo(800,600);shape.useGraphView(true,true);
            Graphics2D g=new java.awt.image.BufferedImage(800,600,1).createGraphics();
            try{shape.draw(g);}finally{g.dispose();}
            double[] hit=shape.surfaceCoordinates(400,288);
            check(hit!=null&&Math.abs(hit[0])+Math.abs(hit[1])+Math.abs(hit[2])<.0001,"center "+yaw);
            check(shape.surfaceCoordinates(0,0)==null,"background "+yaw);
        }
        GraphBook values=parse("sum(x^2,1,10)","prod(x,1,5)","mean(1,2,3)","median(1,2,4,9)","stdev(1,2,3)","root(3,-8)");
        double[] wanted={385,120,2,3,1,-2};
        for(int i=0;i<wanted.length;i++)near(values.rows.get(i).value,wanted[i]);
        GraphBook b=parse("z=x+y","z=a_1*sin(x)*cos(y)","a_1=2");
        b.space=true;b.active=1;b.yaw=137;
        near(b.surfaceEntry().eval(Math.PI/2,0,0),2);
        b.active=2;b.rows.get(2).text="a_1=3";b.compile();
        near(b.surfaceEntry().eval(Math.PI/2,0,0),3);
        ProjectFile project=new ProjectFile(Collections.emptyList(),1,0,0,false,true,true);
        project.graph=b;project.graphMode=true;
        Path file=Files.createTempFile("FormulaTest",".minidraw");
        try {
            project.save(file);
            GraphBook copy=ProjectFile.load(file).graph;copy.validate();
            check(copy.space&&copy.yaw==137,"restore view");
            near(copy.surfaceEntry().eval(Math.PI/2,0,0),3);
        }finally{Files.deleteIfExists(file);}
        System.out.println("FormulaTest OK  "+count);
    }
}
