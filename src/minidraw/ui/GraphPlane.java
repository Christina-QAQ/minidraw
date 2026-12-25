package minidraw.ui;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import static minidraw.ui.GraphBook.*;
import java.util.List;

final class GraphPlane extends JPanel {
    private final GraphPanel host;
    private GraphRenderer renderer;
    private SurfaceScene scene;
    private double startYaw,startPitch,startPanX,startPanY;
    private boolean translating;
    private final Timer turntable=new Timer(16,e->turn());
    private final JButton play;
    private final CameraAxes compass=new CameraAxes(this::snap);
    private long lastTurn;
    private int motionWidth=950,fast,slow;
    private final Timer easing=new Timer(15,e->ease());
    private double displayedZoom,displayedX,displayedY;
    private long lastTick;
    private final SurfaceFrames frames=new SurfaceFrames(this::published);
    private SurfaceFrames.Frame displayed;
    private GraphBook owner;
    private boolean dirty=true,failed;
    private int sentWidth,sentHeight,sentBW,sentBH;
    private Point probe;
    private SurfaceScene.Hit coordinates;
    private boolean fixed;
    private int layer,hitCount;
    private void probe(MouseEvent e,boolean cycle){
        boolean same=probe!=null&&probe.distance(e.getPoint())<8;
        List<SurfaceScene.Hit> hits=cache==null||scene==null?java.util.Collections.emptyList():scene.hits(e.getX(),e.getY());
        hitCount=hits.size();
        layer=cycle&&hitCount>1?(same?layer+1:1)%hitCount:0;
        coordinates=hitCount==0?null:hits.get(layer);
        probe=coordinates==null?null:e.getPoint();
        repaint();
    }
    private void paintProbe(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(new Font("SansSerif",Font.PLAIN,15));
        String text=String.format(java.util.Locale.ROOT,"#%d    (%.3f,  %.3f,  %.3f)",coordinates.row+1,
                coordinates.x,coordinates.y,coordinates.z);
        if(hitCount>1)text+="    "+(layer+1)+"/"+hitCount;
        int w=g.getFontMetrics().stringWidth(text)+38;
        int x=Math.max(5,Math.min(getWidth()-w-8,probe.x-w/2)),y=probe.y<52?probe.y+16:probe.y-48;
        g.setColor(new Color(0x253647));g.fillRoundRect(x,y,w,32,10,10);
        g.setColor(new Color(host.book.rows.get(coordinates.row).rgb));
        g.fillOval(probe.x-6,probe.y-6,12,12);g.fillOval(x+10,y+10,12,12);
        g.setColor(Color.WHITE);g.setStroke(new BasicStroke(2));g.drawOval(probe.x-6,probe.y-6,12,12);
        g.drawString(text,x+28,y+21);
    }

    private static void status(Graphics2D g,SurfaceFrames.Frame frame){
        SurfaceScene view=frame.scene;
        GraphBook b=frame.book;
        int w=frame.width,h=frame.height;
        g.setFont(new Font("Microsoft YaHei UI",Font.PLAIN,13));
        if(b.zoom3>1.12||Math.abs(b.panX)+Math.abs(b.panY)>.08){
            g.setColor(new Color(255,255,255,218));
            int rows=view.solid==null&&!view.noSamples?1:
                    view.solid!=null&&(view.solid.reduced||view.solid.undefined)?3:2;
            g.fillRoundRect(9,7,Math.min(w-75,rows==1?327:425),23*rows+5,12,12);
            g.fillRoundRect(9,h-36,Math.min(w-20,w>610?542:340),28,12,12);
        }
        g.setColor(new Color(0x566678));
        SolidMesh solid=view.solid;
        String angle=String.format(java.util.Locale.ROOT,"旋转 %.0f°    俯仰 %.0f°    %.0f%%",b.yaw,b.pitch,b.zoom3*100);
        if(b.orthographic&&w>620)angle+="    正交";
        if(solid==null)g.drawString(view.surfaces+" 个曲面     "+angle,18,26);
        else {
            String title=solid.count+" 行不等式  ·  "+solid.mode.label;
            if(view.surfaces>0)title+="    "+view.surfaces+" 个曲面";
            g.drawString(title+(w>485?"      "+angle:""),18,26);
            g.setColor(new Color(0x274a70));
            if(solid.tooComplex)g.drawString("区域过于复杂，请缩小范围或简化条件",18,49);
            else if(solid.faces.isEmpty())g.drawString("当前范围内未检测到有体积的区域",18,49);
            else{
                String measure=solid.mode==Combine.OVERLAY?"分别显示各区域":
                        (solid.touchesBox?"框内体积":"体积")+" ≈ "+measure(solid.volume);
                if(solid.axis!=0){
                    measure+="    "+"XYZ".charAt(solid.axis-1)+" ≤ "+measure(solid.cutValue());
                    if(solid.mode!=Combine.OVERLAY&&solid.fraction<1)measure+="    截面积 ≈ "+measure(solid.sectionArea);
                }
                g.drawString(measure,18,49);
                if(solid.undefined)g.drawString("存在未定义的采样点，估算可能不准确",18,70);
                else if(solid.reduced)g.drawString("网格已自动简化，缩小范围可查看细节",18,70);
            }
        }
        g.drawString(w>610?"拖动旋转    滚轮缩放    Shift + 拖动平移    单击固定坐标    Shift + 单击切换层    双击复位":
                "拖动旋转    滚轮缩放    Shift + 拖动平移    双击复位",18,h-17);
        if(view.noSamples&&solid==null)g.drawString(b.rows.stream().anyMatch(Entry::visible3D)?
                "当前范围内没有有效采样点":"输入 z = f(x,y) 或显示隐藏的曲面",18,49);
    }
    private static String measure(double v){
        if(v==0)return "0";
        if(Math.abs(v)<1e-3||Math.abs(v)>=1e6)return String.format(java.util.Locale.ROOT,"%.3g",v);
        return number(Math.rint(v*1000)/1000);
    }
    private BufferedImage cache;
    private final Timer settle=new Timer(155,e->{dirty=true;repaint();});
    // Limit transient frame size only while rotating or adjusting sliders.
    void preview(){
        if(!host.book.space){refresh();return;}
        dirty=true;scene=null;probe=null;fixed=false;failed=false;
        settle.restart();repaint();
    }
    private Point drag;
    private int moving=-1,tracking=-1;
    private GraphRenderer.Hit hover,pinned;
    private boolean panned;
    private final JPanel controls=new JPanel(new GridLayout(0,1,0,4));
    GraphPlane(GraphPanel host) {
        this.host=host;settle.setRepeats(false);
        setLayout(null);setBackground(Color.WHITE);setFocusable(true);
        controls.setOpaque(false);
        control("⚙","坐标系设置",host::settings);
        control("+","放大",()->zoom(1.4));
        control("−","缩小",()->zoom(1/1.4));
        control("⌂","默认视图",this::home);
        control("□","二维等比例 / 三维俯视",()->{
            GraphBook g=host.book;if(g.locked)return;
            if(g.space){g.yaw=0;g.pitch=90;host.viewChanged();}
            else g.sy=g.sx;
            refresh();
        });
        add(controls);
        play=Studio.button("▶",this::toggleTurn);
        play.setFont(new Font("Segoe UI Symbol",Font.PLAIN,18));
        play.setToolTipText("自动旋转 / 暂停");
        play.setMargin(new Insets(0,0,0,0));add(play);
        compass.setVisible(false);add(compass);
        addComponentListener(new ComponentAdapter(){
            public void componentResized(ComponentEvent e){
                if(isShowing()&&host.book.space&&displayed!=null)preview();
            }
        });
        MouseAdapter mouse=new MouseAdapter(){
            public void mousePressed(MouseEvent e){
                requestFocusInWindow();
                drag=e.getPoint();panned=false;
                if(host.book.space){
                    pauseTurn();easing.stop();
                    startYaw=host.book.yaw;startPitch=host.book.pitch;
                    startPanX=host.book.panX;startPanY=host.book.panY;
                    translating=e.isShiftDown()||SwingUtilities.isMiddleMouseButton(e);
                    return;
                }
                GraphRenderer.Hit hit=hit(e);
                if(hit!=null && !host.book.locked) {
                    tracking=-1;
                    Entry row=host.book.rows.get(hit.index);
                    if(row.kind==Kind.Y)tracking=hit.index;
                    if(row.kind==Kind.POINT && row.text.matches("[\\s(),.0-9+\\-]+"))moving=hit.index;
                }
            }
            public void mouseDragged(MouseEvent e){
                GraphBook g=host.book;
                if(drag==null||g.locked)return;
                int dx=e.getX()-drag.x,dy=e.getY()-drag.y;
                if(!panned && Math.abs(dx)+Math.abs(dy)<3)return;
                if(g.space){
                    if(translating){
                        g.panX=clampPan(startPanX+dx/(double)getWidth());
                        g.panY=clampPan(startPanY+dy/(double)getHeight());
                    }else{
                        g.yaw=(startYaw+dx*.43)%360;
                        g.pitch=Math.max(-90,Math.min(90,startPitch+dy*.4));
                    }
                    panned=true;preview();return;
                }
                if(tracking>=0&&renderer!=null&&tracking<g.rows.size()) {
                    if(!panned)host.select(tracking);
                    double y=g.rows.get(tracking).y(renderer.x(e.getX()));
                    pinned=Double.isFinite(y)?new GraphRenderer.Hit(tracking,e.getX(),renderer.py(y),""):null;
                    hover=null;panned=true;repaint();return;
                }
                if(moving>=0 && renderer!=null) {
                    if(!panned) host.remember();
                    double x=renderer.x(e.getX()),y=renderer.y(e.getY());
                    if(!e.isAltDown()){
                        double a=GraphRenderer.step(g.sx,g.stepX),b=GraphRenderer.step(g.sy,g.stepY);
                        a/=GraphRenderer.subdivisions(a);b/=GraphRenderer.subdivisions(b);
                        x=Math.round(x/a)*a;y=Math.round(y/b)*b;
                    }
                    host.setText(moving,"("+number(x)+", "+number(y)+")");
                } else if(e.isShiftDown()) {
                    double kx=Math.exp(dx*.008),ky=Math.exp(-dy*.008);
                    scale(g,kx,ky,getWidth()/2.,getHeight()/2.,getWidth(),getHeight());
                } else {g.cx-=dx/g.sx;g.cy+=dy/g.sy;}
                panned=true;drag=e.getPoint();refresh();
            }
            public void mouseReleased(MouseEvent e){
                drag=null;moving=tracking=-1;
                if(host.book.space){
                    if(panned)host.viewChanged();
                    else if(e.isShiftDown()){probe(e,true);fixed=probe!=null;}
                    else if(e.getClickCount()==2)home();
                    else if(fixed&&probe!=null&&probe.distance(e.getPoint())<9){fixed=false;probe=null;repaint();}
                    else {probe(e,false);fixed=probe!=null;}
                    return;
                }
                if(panned)return;
                GraphRenderer.Hit hit=hit(e);
                if(hit!=null) {
                    if(pinned!=null && pinned.distance(hit.u,hit.v)<25){pinned=hover=null;repaint();return;}
                    host.select(hit.index);
                    pinned=hit;hover=null;
                } else {
                    host.select(-1);
                    if(e.getClickCount()==2) zoomAt(1.6,1.6,e.getX(),e.getY());
                }
                repaint();
            }
            public void mouseExited(MouseEvent e){if(!fixed)probe=null;hover=null;repaint();}
            public void mouseMoved(MouseEvent e){
                if(host.book.space){
                    if(!fixed)probe(e,false);
                    setCursor(Cursor.getPredefinedCursor(probe==null?Cursor.HAND_CURSOR:Cursor.CROSSHAIR_CURSOR));return;
                }
                hover=hit(e);
                setCursor(Cursor.getPredefinedCursor(hover==null?Cursor.MOVE_CURSOR:Cursor.HAND_CURSOR));
                repaint();
            }
            public void mouseWheelMoved(MouseWheelEvent e){
                double k=Math.pow(1.16,-e.getPreciseWheelRotation());
                if(host.book.space&&e.isControlDown())range(k,k);
                else zoomAt(e.isAltDown()?1:k,e.isShiftDown()?1:k,e.getX(),e.getY());
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
    }

    private void control(String s,String hint,Runnable action) {
        JButton b=Studio.button(s,action);
        b.setFont(new Font("Segoe UI Symbol",Font.PLAIN,23));b.setToolTipText(hint);
        b.setForeground(new Color(0x373737)); b.setBackground(new Color(0xfafafa));
        b.setMargin(new Insets(0,0,0,0));controls.add(b);
    }
    public void doLayout(){
        controls.setBounds(getWidth()-56,14,42,216);
        play.setBounds(getWidth()-56,234,42,40);
        compass.setBounds(getWidth()-121,getHeight()-123,104,104);
        updateCompass();
        play.setVisible(host.book.space&&getHeight()>320);
    }
    private void updateCompass(){
        boolean visible=host.book.space&&displayed!=null&&getWidth()>=680&&getHeight()>=455;
        if(visible)compass.orient(displayed.book);
        compass.setEnabled(!host.book.locked);
        compass.setVisible(visible);
    }
    private void snap(int axis){
        GraphBook b=host.book;
        if(b.locked||!b.space)return;
        b.yaw=axis==0?90:0;b.pitch=axis==2?90:0;
        b.panX=b.panY=0;b.zoom3=1;
        host.viewChanged();refresh();
    }
    private void toggleTurn(){
        if(turntable.isRunning()){pauseTurn();return;}
        if(!host.book.space||host.book.locked)return;
        play.setText("Ⅱ");lastTurn=System.nanoTime();
        turntable.start();host.viewChanged();
    }
    private void pauseTurn(){
        if(!turntable.isRunning())return;
        turntable.stop();play.setText("▶");
    }
    private void turn(){
        GraphBook b=host.book;
        if(!isShowing()||!b.space||b.locked||b!=owner){pauseTurn();return;}
        long now=System.nanoTime();
        b.yaw=(b.yaw+Math.min(.08,(now-lastTurn)*1e-9)*18)%360;lastTurn=now;
        preview();
    }
    private GraphRenderer.Hit hit(MouseEvent e){return renderer==null?null:renderer.nearest(e.getX(),e.getY());}
    void home(){
        GraphBook g=host.book;
        if(g.locked)return;
        if(g.space){
            g.yaw=38;g.pitch=29;g.panX=g.panY=0;g.zoom3=1;
            host.viewChanged();refresh();return;
        }
        g.cx=g.cy=0;g.sx=g.sy=Math.max(20,getWidth()/20.);
        refresh();
    }
    void zoom(double k){zoomAt(k,k,getWidth()/2,getHeight()/2);}
    void zoomAt(double kx,double ky,int u,int v){
        if(host.book.locked)return;
        if(host.book.space){
            if(kx!=ky){range(kx,ky);return;}
            GraphBook b=host.book;
            if(!easing.isRunning()){
                displayedZoom=b.zoom3;displayedX=b.panX;displayedY=b.panY;
                lastTick=System.nanoTime();
            }
            zoomCamera(b,kx,u/(double)Math.max(1,getWidth()),v/(double)Math.max(1,getHeight()));
            if(isShowing())easing.start();
            host.viewChanged();preview();return;
        }
        scale(host.book,kx,ky,u,v,getWidth(),getHeight());refresh();
    }
    private static double clampPan(double value){return Math.max(-32,Math.min(32,value));}
    static void zoomCamera(GraphBook b,double factor,double u,double v){
        double zoom=Math.min(20,Math.max(.15,b.zoom3*factor)),ratio=zoom/b.zoom3;
        b.panX=clampPan(b.panX+(u-.5-b.panX)*(1-ratio));
        b.panY=clampPan(b.panY+(v-.48-b.panY)*(1-ratio));
        b.zoom3=zoom;
    }
    // Save the destination camera immediately. Only the displayed snapshot
    // eases towards it, so saving mid-gesture never stores a partial zoom.
    private void ease(){
        GraphBook b=host.book;
        if(!isShowing()||!b.space||b.locked){easing.stop();return;}
        long now=System.nanoTime();
        double t=1-Math.exp(-(now-lastTick)/34000000.);
        lastTick=now;
        displayedZoom+=(b.zoom3-displayedZoom)*t;
        displayedX+=(b.panX-displayedX)*t;displayedY+=(b.panY-displayedY)*t;
        if(Math.abs(b.zoom3-displayedZoom)+Math.abs(b.panX-displayedX)+Math.abs(b.panY-displayedY)<.001)
            easing.stop();
        preview();
    }
    private void range(double kx,double ky){
        GraphBook b=host.book;
        if(b.locked)return;
        double x=(b.left+b.right)/2,y=(b.bottom+b.top)/2;
        double dx=(b.right-b.left)/(2*kx),dy=(b.top-b.bottom)/(2*ky);
        if(dx>1e-5&&dy>1e-5&&dx<1e6&&dy<1e6){
            b.left=x-dx;b.right=x+dx;b.bottom=y-dy;b.top=y+dy;
            host.viewChanged();preview();
        }
    }
    static void scale(GraphBook g,double kx,double ky,double u,double v,int w,int h){
        double x=g.sx,y=g.sy;
        g.sx=Math.min(1e8,Math.max(1e-5,x*kx));
        g.sy=Math.min(1e8,Math.max(1e-5,y*ky));
        g.cx+=(u-w*.5)*(1/x-1/g.sx);
        g.cy-=(v-h*.5)*(1/y-1/g.sy);
        if(Math.abs(g.cx*g.sx)>1e14||Math.abs(g.cy*g.sy)>1e14) {g.cx=g.cy=0;}
    }
    void refresh(){
        settle.stop();easing.stop();pauseTurn();
        play.setVisible(host.book.space&&getHeight()>320);
        play.setEnabled(!host.book.locked);
        boolean discard=owner!=host.book||!host.book.space;
        frames.reset(discard);
        if(discard)displayed=null;
        updateCompass();
        owner=host.book;dirty=true;failed=false;
        scene=null;probe=null;fixed=false;cache=null;hover=pinned=null;repaint();
    }
    @Override public void removeNotify(){
        owner=null;refresh();super.removeNotify();
    }
    private void published(SurfaceFrames.Frame frame){
        if(frame==null){failed=true;repaint();return;}
        if(displayed!=null)frames.recycle(displayed.image);
        if(frame.preview&&displayed!=null&&frame.book.geometry==displayed.book.geometry){
            // Step down under sustained load, restore detail gradually.
            slow=frame.renderTime>20500000?slow+1:0;
            fast=frame.renderTime<10500000?fast+1:0;
            if(slow>=3){motionWidth=Math.max(640,motionWidth-110);slow=0;}
            if(fast>=8){motionWidth=Math.min(1250,motionWidth+75);fast=0;}
        }
        displayed=frame;updateCompass();
        if(frame.width==getWidth()&&frame.height==getHeight()&&!frame.preview){
            cache=frame.image;scene=frame.scene;
        }else {cache=null;scene=null;}
        probe=null;fixed=false;repaint();
    }
    BufferedImage image(int factor){
        int w=getWidth(),h=getHeight();
        if(w<1||h<1||(long)w*h*factor*factor>Math.min(64000000L,Runtime.getRuntime().maxMemory()/16))
            throw new IllegalArgumentException("图片太大，请降低倍率");
        if(host.book.space){
            int samples=factor==1&&(long)w*h<=4000000?2:factor;
            SurfaceFrames.Frame export=new SurfaceFrames.Frame(host.book,w,h,w*samples,h*samples,false);
            export.render(displayed==null?null:displayed.book.geometry,null);
            if(samples==factor)return export.image;
            BufferedImage down=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=down.createGraphics();
            try{
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(export.image,0,0,w,h,null);
            }finally{g.dispose();}
            return down;
        }
        BufferedImage img=new BufferedImage(w*factor,h*factor,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        try {g.scale(factor,factor);new GraphRenderer(host.book,w,h,false).paint(g);}
        finally {g.dispose();}
        return img;
    }
    protected void paintComponent(Graphics graphics){
        int w=getWidth(),h=getHeight();
        if(w<=0||h<=0)return;
        Graphics2D g=(Graphics2D)graphics.create();
        double device=Math.min(2,Math.max(1,g.getTransform().getScaleX()));
        if(host.book.space){
            renderer=null;
            boolean moving=settle.isRunning()&&isShowing();
            double scale=moving?Math.min(device,Math.max(.4,(double)motionWidth/Math.max(w,h))):
                    Math.max(device,Math.min(2*device,Math.sqrt(4800000./w/h)));
            int bw=(int)Math.ceil(w*scale),bh=(int)Math.ceil(h*scale);
            if(dirty||sentWidth!=w||sentHeight!=h||sentBW!=bw||sentBH!=bh){
                dirty=false;sentWidth=w;sentHeight=h;sentBW=bw;sentBH=bh;
                SurfaceFrames.Frame job=new SurfaceFrames.Frame(host.book,w,h,bw,bh,moving);
                if(easing.isRunning()){
                    job.book.zoom3=displayedZoom;job.book.panX=displayedX;job.book.panY=displayedY;
                }
                if(isShowing())frames.submit(job);
                else{
                    job.render(displayed==null?null:displayed.book.geometry,null);
                    published(job);
                }
            }
            g.setColor(Color.WHITE);g.fillRect(0,0,w,h);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if(displayed!=null&&!failed){
                g.drawImage(displayed.image,0,0,w,h,null);
                status(g,displayed);
                if(probe!=null)paintProbe(g);
            }else{
                g.setColor(new Color(0x566678));
                g.drawString(failed?"绘制失败，请降低精度或缩小范围":"正在计算三维图形…",18,26);
            }
            g.dispose();return;
        }
        int bw=(int)Math.ceil(w*device),bh=(int)Math.ceil(h*device);
        if(cache==null||cache.getWidth()!=bw||cache.getHeight()!=bh) {
            if(renderer!=null && (renderer.w!=w||renderer.h!=h))hover=pinned=null;
            probe=null;fixed=false;scene=null;
            cache=new BufferedImage(bw,bh,BufferedImage.TYPE_INT_RGB);
            Graphics2D ink=cache.createGraphics();
            try {
                double ratio=(double)bw/w;
                ink.scale(ratio,ratio);
                renderer=new GraphRenderer(host.book,w,h,true);renderer.paint(ink);
            } finally {ink.dispose();}

        }
        g.drawImage(cache,0,0,w,h,null);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        if(pinned!=null)label(g,pinned);
        if(hover!=null&&(pinned==null||pinned.distance(hover.u,hover.v)>100))label(g,hover);
        g.dispose();
    }
    private void label(Graphics2D g,GraphRenderer.Hit p){
        if(p.index>=host.book.rows.size())return;
        Color c=new Color(host.book.rows.get(p.index).rgb);
        g.setColor(Color.WHITE);g.fill(new Ellipse2D.Double(p.u-7,p.v-7,14,14));
        g.setColor(c);g.fill(new Ellipse2D.Double(p.u-5,p.v-5,10,10));
        String s=p.tag+"  ("+display(renderer.x(p.u),host.book.sx)+", "+display(renderer.y(p.v),host.book.sy)+")";
        g.setFont(new Font("Microsoft YaHei UI",Font.PLAIN,15));
        int width=g.getFontMetrics().stringWidth(s)+20;
        int x=Math.max(4,Math.min(getWidth()-width-5,(int)p.u-width/2));
        int y=(int)p.v-49;if(y<4)y=(int)p.v+14;
        g.setColor(new Color(0,0,0,38));g.fillRoundRect(x+1,y+2,width,34,9,9);
        g.setColor(Color.WHITE);g.fillRoundRect(x,y,width,34,9,9);
        g.setColor(Color.GRAY);g.drawRoundRect(x,y,width,34,9,9);
        g.setColor(Color.BLACK);g.drawString(s,x+9,y+23);
    }
    private String display(double v,double scale) {
        double precision=Math.max(1000,Math.pow(10,Math.ceil(Math.log10(scale))+1));
        return number(Math.rint(v*precision)/precision);
    }
}
