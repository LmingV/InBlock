package me.in7.inblock.config;

import java.util.List;

/**
 * 一种自定义方块的配置模型（对应 config.yml 中 blocks 下的一个条目）。
 *
 * @param id          配置里的唯一 ID（如 example_block）
 * @param material    原版材质名（如 SEA_LANTERN）
 * @param displayName 物品显示名（已含 &amp; 颜色代码的原始字符串）
 * @param lore        物品描述行（已含 &amp; 颜色代码的原始字符串）
 * @param commands    右键时执行的命令列表（支持 [player]/[console] 前缀与 %player%）
 * @param permissions 使用所需权限（需全部拥有；空 = 无限制）
 * @param hologram    是否在放置后于方块上方显示全息字（显示 displayName）
 */
public record BlockDefinition(
        String id,
        String material,
        String displayName,
        List<String> lore,
        List<String> commands,
        List<String> permissions,
        boolean hologram
) {
}
