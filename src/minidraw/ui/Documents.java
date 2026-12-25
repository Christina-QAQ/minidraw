package minidraw.ui;

import minidraw.controller.DrawingController;
import minidraw.io.ProjectFile;
import minidraw.shape.MyShape;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.event.*;
import java.io.*;
import java.util.List;
import java.nio.file.*;
import java.util.prefs.Preferences;

final class Documents {
    private final MainFrame owner;
    private final DrawingController model;
    private final CanvasPanel canvas;
    private File current;
    private long saved, backedUp, graphRevision;
    private long revision(){return model.getRevision()+graphRevision;}
    void graphChanged(){graphRevision++;title();}
    void graphMenu(JMenu menu) {
        item(menu,"新建工程","control N",this::blank);
        item(menu,"打开工程…","control O",this::open);
        JMenu rec=new JMenu("最近打开");
        for(int i=0;i<recent.getItemCount();i++){
            String path=recent.getItem(i).getText();
            item(rec,path,null,()->read(new File(path),false));
        }
        rec.setEnabled(rec.getItemCount()>0);menu.add(rec);
        item(menu,"恢复草稿…",null,this::recover);
        item(menu,"另存为…","control shift S",()->save(true));
    }
    private final Preferences prefs = Preferences.userNodeForPackage(Documents.class);
    private final JMenu recent = new JMenu("最近打开");
    private final Path directory = Paths.get(System.getProperty("user.home"), ".minidraw");
    private final Path recovery = directory.resolve("recovery-"+java.util.UUID.randomUUID()+".minidraw");
    private final Timer timer;

    Documents(MainFrame frame) {
        owner=frame; model=frame.getController(); canvas=frame.getCanvasPanel();
        saved=backedUp=revision();
        owner.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        owner.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { close(); }
            public void windowClosed(WindowEvent e) { timer.stop(); }
        });
        timer=new Timer(60000,e->backup());
        timer.start();
        model.addChangeListener(this::title);
        refreshRecent();
        title();
    }

    void menu(JMenu menu) {
        item(menu,"新建工程","control N",this::blank);
        item(menu,"打开工程…","control O",this::open);
        menu.add(recent);
        item(menu,"恢复草稿…",null,this::recover);
        menu.addSeparator();
        item(menu,"保存工程","control S",()->save(false));
        item(menu,"另存为…","control shift S",()->save(true));
        menu.addSeparator();
    }

    private void item(JMenu menu,String label,String key,Runnable action) {
        JMenuItem i=new JMenuItem(label);
        if (key!=null) i.setAccelerator(KeyStroke.getKeyStroke(key));
        i.addActionListener(e->action.run());
        menu.add(i);
    }

    private void title() {
        owner.setTitle((revision()!=saved?"* ":"")+
                (current==null?"未命名工程":current.getName())+"    ·    MiniDraw 4.5");
    }

    private ProjectFile snapshot() {
        ProjectFile f=new ProjectFile(model.getShapes(),canvas.zoom,canvas.panX,canvas.panY,
                model.isGridVisible(),model.isAxisTicksVisible(),model.isCursorCoordsVisible());
        f.graph=owner.graph.snapshot();f.graphMode=owner.isGraphMode();
        return f;
    }

    private void backup() {
        if (saved==revision() || backedUp==revision() || canvas.isDrawingInProgress()) return;
        try {
            Files.createDirectories(directory);
            snapshot().save(recovery);
            backedUp=revision();
            owner.showStatus("已自动保存恢复草稿");
        } catch (Exception e) { owner.showStatus("草稿写入失败  "+e.getMessage()); }
    }

    private void cleanDraft() {
        try { Files.deleteIfExists(recovery); }
        catch (IOException e) { owner.showStatus("旧草稿保留在 "+directory); }
    }

    private void recover() {
        JFileChooser c=chooser();
        if (!Files.isDirectory(directory)) {
            JOptionPane.showMessageDialog(owner,"暂时没有恢复草稿。修改后每分钟自动备份。"); return;
        }
        c.setCurrentDirectory(directory.toFile());
        c.setDialogTitle("恢复草稿 · 按修改时间选择");
        if (c.showOpenDialog(owner)==JFileChooser.APPROVE_OPTION) read(c.getSelectedFile(),true);
    }

    private void refreshRecent() {
        recent.removeAll();
        for(int i=0;i<6;i++) {
            String path=prefs.get("recent"+i,"");
            if(!path.isEmpty()) item(recent,path,null,()->read(new File(path),false));
        }
        recent.setEnabled(recent.getItemCount()>0);
    }

    private void remember() {
        String path=current.getAbsolutePath();
        java.util.Set<String> paths=new java.util.LinkedHashSet<>();
        paths.add(path);
        for(int i=0;i<6;i++) paths.add(prefs.get("recent"+i,""));
        int i=0;
        for(String p:paths) if(!p.isEmpty() && i<6) prefs.put("recent"+i++,p);
        refreshRecent();
    }

    private JFileChooser chooser() {
        JFileChooser c=new JFileChooser(current==null?null:current.getParentFile());
        c.setFileFilter(new FileNameExtensionFilter("MiniDraw 工程 (*.minidraw)","minidraw"));
        return c;
    }

    boolean save(boolean as) {
        File target=current;
        if(as || target==null) {
            JFileChooser c=chooser();
            c.setSelectedFile(target==null?new File("未命名.minidraw"):target);
            if(c.showSaveDialog(owner)!=JFileChooser.APPROVE_OPTION) return false;
            target=c.getSelectedFile();
            if(!target.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".minidraw"))
                target=new File(target+".minidraw");
            if(target.exists() && JOptionPane.showConfirmDialog(owner,"覆盖 "+target.getName()+"？",
                    "保存工程",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return false;
        }
        try {
            snapshot().save(target.toPath());
            current=target; saved=revision();
            cleanDraft(); title(); remember();
            owner.showStatus("已保存  "+target.getName());
            return true;
        } catch(Exception ex) { error(ex); return false; }
    }

    private void error(Exception ex) {
        JOptionPane.showMessageDialog(owner,ex.getMessage(),"工程读写失败",JOptionPane.ERROR_MESSAGE);
    }

    boolean proceed() {
        if(saved==revision()) return true;
        int a=JOptionPane.showConfirmDialog(owner,"当前工程有未保存的修改，是否保存？",
                "MiniDraw 4.5",JOptionPane.YES_NO_CANCEL_OPTION);
        return a==JOptionPane.NO_OPTION || (a==JOptionPane.YES_OPTION && save(false));
    }

    void close() {
        if(proceed()) { owner.graph.stop(); cleanDraft(); owner.dispose(); }
    }

    void blank() {
        if(!proceed()) return;
        reset(java.util.Collections.emptyList());
        owner.graph.load(null);
        canvas.view(1,0,0); title();
    }

    private void reset(List<MyShape> objects) {
        canvas.cancelDrawing(); canvas.clearSelection();
        model.replaceDocument(objects);
        saved=backedUp=revision();
        current=null; cleanDraft();
    }

    void open() {
        JFileChooser c=chooser();
        if(c.showOpenDialog(owner)==JFileChooser.APPROVE_OPTION) read(c.getSelectedFile(),false);
    }

    private void read(File file,boolean draft) {
        if(!proceed()) return;
        try {
            ProjectFile doc=ProjectFile.load(file.toPath());
            List<MyShape> objects=doc.restore();
            if(doc.graph!=null)doc.graph.validate();
            reset(objects);
            owner.graph.load(doc.graph);
            owner.graphMode(doc.graphMode && doc.graph!=null);
            canvas.view(doc.zoom,doc.panX,doc.panY);
            model.setGridVisible(doc.grid); model.setAxisTicksVisible(doc.ticks);
            model.setCursorCoordsVisible(doc.coordinates);
            if(draft) { saved=-1; backedUp=-1; }
            else { current=file; remember(); }
            title();
        } catch(Exception ex) { error(ex); }
    }
}
