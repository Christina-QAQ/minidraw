package minidraw.io;

import minidraw.shape.MyShape;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * 图片导出工具：把画布上的图形渲染到内存图片，再写成 PNG 文件。
 *
 * <p>导出的图片使用白底，不包含画布的提示文字和边框；
 * 如果调用方给出的宽高非法，会按至少 1 像素处理。</p>
 */
public final class ImageExporter {

    private ImageExporter() {
    }

    /**
     * 把图形列表渲染成一张白底图片。
     *
     * @param shapes 图形列表；可以为 null（视为空画布）
     * @param width  图片宽度（像素）
     * @param height 图片高度（像素）
     * @return 渲染好的图片
     */
    public static BufferedImage renderImage(List<MyShape> shapes, int width, int height) {
        return render(shapes, new java.awt.Rectangle(0, 0, width, height), 1);
    }

    public static BufferedImage render(List<MyShape> shapes, java.awt.Rectangle area, int factor) {
        int width = Math.multiplyExact(area.width, factor);
        int height = Math.multiplyExact(area.height, factor);
        if ((long)width * height > Math.min(64000000L, Runtime.getRuntime().maxMemory()/16))
            throw new IllegalArgumentException("导出范围过大，请降低倍率或仅导出选中图形");
        int safeWidth = Math.max(1, width);
        int safeHeight = Math.max(1, height);
        BufferedImage image = new BufferedImage(safeWidth, safeHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, safeWidth, safeHeight);
            g.scale(factor, factor);
            g.translate(-area.x, -area.y);
            if (shapes != null) {
                for (MyShape shape : shapes) {
                    if (shape != null && shape.isVisible()) {
                        shape.draw(g);
                    }
                }
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    /**
     * 把图形列表导出为 PNG 文件；父目录不存在时会自动创建。
     *
     * @param file   目标文件，扩展名由调用方保证为 .png
     * @param shapes 图形列表
     * @param width  图片宽度（像素）
     * @param height 图片高度（像素）
     * @throws IOException 目录创建失败或 PNG 写入失败时抛出
     */
    public static void writePng(File file, List<MyShape> shapes, int width, int height) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("导出文件不能为空");
        }
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
            throw new IOException("无法创建目录：" + parent.getAbsolutePath());
        }
        BufferedImage image = renderImage(shapes, width, height);
        boolean written = ImageIO.write(image, "png", file);
        if (!written) {
            throw new IOException("当前环境没有可用的 PNG 图片编码器");
        }
    }
}
