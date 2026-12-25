package minidraw.test;

import minidraw.controller.DrawingController;
import minidraw.ui.MainFrame;
import minidraw.ui.FunctionPlotDialog;
import javax.imageio.ImageIO;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * 界面预览工具：启动主窗口、画一组示例图形，然后把窗口画面保存成 PNG。
 *
 * <p>用途：生成 README 使用的界面截图（docs/screenshot.png），
 * 也可以在改完界面后快速确认布局是否正常。该工具需要图形环境，
 * 不能在 headless 模式下运行。</p>
 *
 * <p>用法：{@code java -cp out minidraw.test.UiPreview [输出路径]}</p>
 */
public final class UiPreview {

    private UiPreview() {
    }

    public static void main(String[] args) throws Exception {
        final File output = new File(args.length > 0 ? args[0] : "docs/screenshot.png");
        final DrawingController controller = new DrawingController();
        final FunctionPlotDialog[] dialog=new FunctionPlotDialog[1];
        final MainFrame[] frameHolder = new MainFrame[1];

        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                try {
                    minidraw.ui.Studio.theme(false);
                } catch (Exception ignored) {
                    // 外观设置失败时使用默认外观
                }
                MainFrame frame = new MainFrame(controller);
                frame.setSize(args.length>2?Integer.parseInt(args[2]):1440,args.length>3?Integer.parseInt(args[3]):930);
                frame.addNotify();
                frame.validate();
                frameHolder[0] = frame;
                boolean graph=args.length>1 && args[1].equals("graph");
                frame.graphMode(graph);
                if(!graph && (args.length<2 || !args[1].equals("welcome"))) frame.showDemo();
                frame.validate();
                if(args.length>1 && args[1].equals("dark")) {frame.toggleTheme();frame.validate();}
                if(args.length>1 && args[1].equals("dialog")) {
                    dialog[0]=new FunctionPlotDialog(frame,controller,frame.getCanvasPanel(),1,frame.getCanvasPanel().getSelectedShape());
                    dialog[0].addNotify(); dialog[0].validate();
                }
                frame.repaint();
            }
        });

        // 等待窗口完成首次绘制，避免截图里出现尚未渲染的区域
        Thread.sleep(600);

        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                try {
                    MainFrame frame = frameHolder[0];
                    JRootPane root = dialog[0]==null ? frame.getRootPane():dialog[0].getRootPane();
                    int width = root.getWidth();
                    int height = root.getHeight();
                    if (width <= 0 || height <= 0) {
                        width = frame.getWidth();
                        height = frame.getHeight();
                    }
                    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = image.createGraphics();
                    try {
                        root.paint(g);
                    } finally {
                        g.dispose();
                    }
                    File parent = output.getAbsoluteFile().getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new IOException("无法创建截图目录：" + parent.getAbsolutePath());
                    }
                    if (!ImageIO.write(image, "png", output)) {
                        throw new IOException("当前环境没有可用的 PNG 编码器");
                    }
                    System.out.println("界面截图已生成：" + output.getAbsolutePath()
                            + "（" + width + " × " + height + "）");
                    frame.dispose();
                } catch (Exception e) {
                    e.printStackTrace();
                    System.exit(1);
                }
            }
        });
        System.exit(0);
    }

}
