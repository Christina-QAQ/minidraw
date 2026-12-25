package minidraw.ui;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/** Latest-view queue. All scheduling and publication happen on the EDT.
 * Only one scene is built at a time, even if mouse events arrive faster. */
final class SurfaceFrames {
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"MiniDraw-3D");
        t.setDaemon(true);return t;
    });
    static final class Frame {
        final GraphBook book;
        final int width,height,bw,bh;
        final boolean preview;
        BufferedImage image;
        SurfaceScene scene;
        long renderTime;
        Frame(GraphBook source,int width,int height,int bw,int bh,boolean preview){
            this.book=source.snapshot();this.width=width;this.height=height;this.bw=bw;this.bh=bh;
            this.preview=preview;
        }
        void render(SurfaceGeometry previous,BufferedImage spare){
            long start=System.nanoTime();
            if(previous!=null&&previous.matches(book))book.geometry=previous;
            else if(preview){
                // Only a change of formula, parameter or clipping needs a
                // coarse mesh. Camera moves retain all precomputed detail.
                book.mesh=Math.min(book.mesh,28);
                if(previous!=null&&previous.matches(book))book.geometry=previous;
            }
            image=spare!=null&&spare.getWidth()==bw&&spare.getHeight()==bh?spare:
                    new BufferedImage(bw,bh,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();
            try{
                double scale=(double)bw/width;
                g.scale(scale,scale);
                scene=new SurfaceScene(book,width,height,image);
                scene.paint(g,image);
            }finally{g.dispose();}
            renderTime=System.nanoTime()-start;
        }
    }
    private final Consumer<Frame> publish;
    private Frame pending;
    private boolean running;
    private long generation;
    private SurfaceGeometry geometry;
    private BufferedImage spare;

    SurfaceFrames(Consumer<Frame> publish){this.publish=publish;}
    void reset(boolean discardGeometry){
        generation++;pending=null;
        if(discardGeometry){geometry=null;spare=null;}
    }
    void submit(Frame frame){
        pending=frame;
        if(!running)start();
    }
    void recycle(BufferedImage image){spare=image;}
    private void start(){
        Frame job=pending;pending=null;
        long stamp=generation;
        SurfaceGeometry previous=geometry;
        BufferedImage reusable=spare;spare=null;
        running=true;
        WORKER.execute(()->{
            boolean complete=false;
            try{
                job.render(previous,reusable);
                complete=true;
            }finally{
                boolean success=complete;
                SwingUtilities.invokeLater(()->{
                    running=false;
                    if(stamp==generation){
                        if(success)geometry=job.book.geometry;
                        if(success||pending==null)publish.accept(success?job:null);
                    }
                    if(pending!=null)start();
                });
            }
        });
    }
}
