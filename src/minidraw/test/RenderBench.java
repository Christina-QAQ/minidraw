package minidraw.ui;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Locale;

/** Optional headless comparison. Includes axes, projections and rasterization, excludes Swing and display. */
public final class RenderBench {
    private static boolean legacy;
    private static void measure(String name,GraphBook b){
        // The comparison uses the same aspect settings as 4.4.
        if(!legacy)b.equalUnits=false;
        boolean zoom=name.equals("zoom");
        BufferedImage image=new BufferedImage(900,700,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        double[] frames=new double[36],setup=new double[36];
        for(int i=-12;i<frames.length;i++){
            long start=System.nanoTime();
            if(zoom){
                double factor=(i+12)%12<6?1.04:1/1.04;
                if(legacy){
                    b.left=b.bottom=-b.right/factor;
                    b.right=b.top=-b.left;
                }else GraphPlane.zoomCamera(b,factor,.5,.5);
            }else b.yaw+=1.2;
            SurfaceScene s=new SurfaceScene(b,900,700,image);
            long ready=System.nanoTime();
            s.paint(g,image);
            if(i>=0){
                frames[i]=(System.nanoTime()-start)*1e-6;
                setup[i]=(ready-start)*1e-6;
            }
        }
        g.dispose();
        Arrays.sort(frames);Arrays.sort(setup);
        System.out.printf(Locale.ROOT,"%s  median %.2f ms  p95 %.2f ms  setup %.2f ms%n",name,frames[18],frames[34],setup[18]);
    }
    private static void solid(String name,double expected,String... expr){
        GraphBook b=GraphBook.of(expr);
        b.left=b.bottom=-5;b.top=b.right=5;
        long start=System.nanoTime();
        SolidMesh m=SolidMesh.get(b,-5,5);
        System.out.printf(Locale.ROOT,"%s n=%d faces=%d volume %.8f err %.5f%% cold %.1f ms%n",
                name,m.n,m.faces.size(),m.volume,Math.abs(m.volume/expected-1)*100,(System.nanoTime()-start)*1e-6);
    }
    public static void main(String[] args){
        legacy=args.length>0&&args[0].equals("--4.4");
        solid("ball",4*Math.PI*64/3,"x^2+y^2+z^2<=16");
        solid("lens",Math.PI*14*16/12,"(x-1)^2+y^2+z^2<=9","(x+1)^2+y^2+z^2<=9");
        solid("slab",1,"x>=.021","x<=.031","z<=5");
        solid("tricylinder",8*(2-Math.sqrt(2))*27,"x^2+y^2<=9","y^2+z^2<=9","z^2+x^2<=9");
        measure("layers",GraphBook.layers());
        measure("sphere",GraphBook.sphere());
        measure("tricylinder",GraphBook.solidExample(2));
        measure("zoom",GraphBook.solidExample(2));
    }
}
