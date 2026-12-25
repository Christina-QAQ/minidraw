package minidraw.plugin;

import minidraw.ui.CanvasOverlay;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 内置示例插件：在画布右下角添加半透明水印。
 *
 * <p>水印通过 {@link CanvasOverlay} 绘制，只影响屏幕显示，
 * 不会出现在导出的 PNG 图片中。</p>
 */
public class WatermarkPlugin implements MiniDrawPlugin {

    private boolean watermarkAdded;

    @Override
    public String getName() {
        return "水印";
    }

    @Override
    public void install(final MiniDrawContext context) {
        context.addMenuAction("添加水印", new Runnable() {
            @Override
            public void run() {
                if (watermarkAdded) {
                    context.showStatus("水印已经添加过了");
                    return;
                }
                watermarkAdded = true;
                context.addOverlay(new CanvasOverlay() {
                    @Override
                    public void paintOverlay(Graphics2D g, int width, int height) {
                        Graphics2D copy = (Graphics2D) g.create();
                        try {
                            copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                            copy.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
                            copy.setColor(new Color(25, 118, 210, 70));
                            String text = "MiniDraw";
                            FontMetrics metrics = copy.getFontMetrics();
                            copy.drawString(text,
                                    width - metrics.stringWidth(text) - 24,
                                    height - 18);
                        } finally {
                            copy.dispose();
                        }
                    }
                });
                context.showStatus("已添加水印（仅显示在画布上，不会出现在导出的 PNG 中）");
            }
        });
    }
}
