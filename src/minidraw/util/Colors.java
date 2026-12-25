package minidraw.util;

import java.awt.Color;

/** 颜色相关的小工具。 */
public final class Colors {

    private Colors() {
    }

    /**
     * 把颜色转成 {@code #RRGGBB} 形式的十六进制字符串。
     * 忽略颜色的透明度，传入 null 时返回 {@code #000000}。
     */
    public static String toHex(Color color) {
        if (color == null) {
            return "#000000";
        }
        return String.format("#%06X", color.getRGB() & 0xFFFFFF);
    }
}
