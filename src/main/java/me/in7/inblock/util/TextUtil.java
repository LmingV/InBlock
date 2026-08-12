package me.in7.inblock.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * 文本工具：把配置里的 &amp; 颜色代码（如 &amp;6、&amp;a）转换成 Adventure Component。
 */
public final class TextUtil {

    // 用 '&' 作为颜色代码前缀的传统序列化器
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.legacyAmpersand();

    private TextUtil() {
    }

    /**
     * 把含 &amp; 颜色代码的字符串转成 Component。
     * 额外关闭斜体——物品名/lore 默认带斜体，关掉更接近配置里看到的样子。
     */
    public static Component color(String input) {
        if (input == null) {
            return Component.empty();
        }
        return LEGACY.deserialize(input)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
