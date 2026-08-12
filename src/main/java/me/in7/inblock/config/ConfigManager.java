package me.in7.inblock.config;

import me.in7.inblock.InBlock;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 负责读取 config.yml，把 blocks 节点解析成 {@link BlockDefinition}。
 * 支持运行时 reload。
 */
public class ConfigManager {

    private final InBlock plugin;

    // 按 ID 存放所有方块定义，保持配置文件中的顺序（仓库界面用得上）
    private final Map<String, BlockDefinition> definitions = new LinkedHashMap<>();

    public ConfigManager(InBlock plugin) {
        this.plugin = plugin;
    }

    /**
     * 从磁盘重新加载 config.yml 并解析所有方块定义。
     * 解析过程中遇到错误的条目会跳过并在控制台告警，不影响其他条目。
     */
    public void reload() {
        plugin.reloadConfig();
        definitions.clear();

        FileConfiguration config = plugin.getConfig();
        ConfigurationSection blocks = config.getConfigurationSection("blocks");
        if (blocks == null) {
            plugin.getLogger().warning("config.yml 中找不到 blocks 节点，没有任何自定义方块被加载。");
            return;
        }

        for (String id : blocks.getKeys(false)) {
            ConfigurationSection section = blocks.getConfigurationSection(id);
            if (section == null) {
                continue;
            }

            String materialName = section.getString("material", "");
            Material material = Material.matchMaterial(materialName);
            if (material == null || !material.isBlock()) {
                plugin.getLogger().warning("方块 [" + id + "] 的 material \"" + materialName
                        + "\" 无效或不是可放置方块，已跳过。");
                continue;
            }

            String displayName = section.getString("display.name", id);
            List<String> lore = section.getStringList("display.lore");
            List<String> commands = section.getStringList("commands");
            List<String> permissions = section.getStringList("permissions");
            boolean hologram = section.getBoolean("hologram", false);

            BlockDefinition def = new BlockDefinition(
                    id,
                    material.name(),
                    displayName,
                    lore,
                    commands,
                    permissions,
                    hologram
            );
            definitions.put(id, def);

            // 解析结果调试日志，方便排查配置是否被正确读取
            plugin.getLogger().info("方块 [" + id + "] 已加载："
                    + "material=" + material.name()
                    + ", hologram=" + hologram
                    + ", permissions=" + permissions);
        }

        plugin.getLogger().info("已加载 " + definitions.size() + " 个自定义方块。");
    }

    /** 按 ID 取方块定义，不存在返回 null。 */
    public BlockDefinition get(String id) {
        return definitions.get(id);
    }

    /** 是否存在该 ID 的方块定义。 */
    public boolean exists(String id) {
        return definitions.containsKey(id);
    }

    /** 所有方块定义（只读），保持配置顺序。 */
    public List<BlockDefinition> all() {
        return Collections.unmodifiableList(new ArrayList<>(definitions.values()));
    }

    /** 所有方块 ID（只读），用于 Tab 补全。 */
    public List<String> ids() {
        return Collections.unmodifiableList(new ArrayList<>(definitions.keySet()));
    }
}
