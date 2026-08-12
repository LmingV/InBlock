package me.in7.inblock.store;

import me.in7.inblock.InBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 记录"哪个坐标放着哪种自定义方块"以及其全息字实体 UUID。
 *
 * <p>用 世界名;x;y;z 作为键，值为方块定义 ID。
 * 数据持久化到插件目录下的 placed-blocks.yml，服务端重启后仍然有效。</p>
 * <p>全息字实体 UUID 仅保存在内存中（实体在重启后消失，届时重新生成）。</p>
 */
public class PlacedBlockStore {

    private final InBlock plugin;
    private final File file;
    private final Map<String, String> placed = new HashMap<>();

    /** 全息字实体 UUID 映射（仅内存，不持久化——实体在重启后消失）。 */
    private final Map<String, UUID> holograms = new HashMap<>();

    public PlacedBlockStore(InBlock plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "placed-blocks.yml");
    }

    // ---------------------------------------------------------------
    //  方块记录
    // ---------------------------------------------------------------

    /** 把某个位置标记为某种自定义方块。 */
    public void set(Location location, String blockId) {
        placed.put(key(location), blockId);
    }

    /** 取某个位置的自定义方块 ID，没有则返回 null。 */
    public String get(Location location) {
        return placed.get(key(location));
    }

    /** 移除某个位置的标记，返回原来的方块 ID（没有则 null）。 */
    public String remove(Location location) {
        return placed.remove(key(location));
    }

    /** 所有已放置方块条目（用于遍历）。 */
    public Map<String, String> all() {
        return new HashMap<>(placed);
    }

    // ---------------------------------------------------------------
    //  全息字实体 UUID
    // ---------------------------------------------------------------

    /** 记录某位置对应的全息字实体 UUID。 */
    public void setHologram(Location location, UUID uuid) {
        holograms.put(key(location), uuid);
    }

    /** 取某位置的全息字实体 UUID，没有则返回 null。 */
    public UUID getHologram(Location location) {
        return holograms.get(key(location));
    }

    /** 移除某位置的全息字实体 UUID 记录，返回原来的 UUID（没有则 null）。 */
    public UUID removeHologram(Location location) {
        return holograms.remove(key(location));
    }

    /** 所有全息字实体 UUID（用于一次性清理全部实体）。 */
    public java.util.Collection<UUID> allHologramIds() {
        return new java.util.ArrayList<>(holograms.values());
    }

    /** 清空全息字 UUID 记录（实体的移除由调用方负责）。 */
    public void clearHolograms() {
        holograms.clear();
    }

    // ---------------------------------------------------------------
    //  持久化
    // ---------------------------------------------------------------

    /** 从磁盘加载已放置方块记录。 */
    public void load() {
        placed.clear();
        if (!file.exists()) {
            return;
        }
        FileConfiguration data = YamlConfiguration.loadConfiguration(file);
        for (String k : data.getKeys(false)) {
            placed.put(k, data.getString(k));
        }
        plugin.getLogger().info("已加载 " + placed.size() + " 个已放置的自定义方块记录。");
    }

    /** 把已放置方块记录写回磁盘。 */
    public void save() {
        FileConfiguration data = new YamlConfiguration();
        for (Map.Entry<String, String> entry : placed.entrySet()) {
            data.set(entry.getKey(), entry.getValue());
        }
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("保存 placed-blocks.yml 失败：" + e.getMessage());
        }
    }

    // ---------------------------------------------------------------
    //  工具方法
    // ---------------------------------------------------------------

    /** 用方块的整数坐标生成唯一键，避免浮点误差。 */
    private String key(Location location) {
        return location.getWorld().getName() + ";"
                + location.getBlockX() + ";"
                + location.getBlockY() + ";"
                + location.getBlockZ();
    }

    /**
     * 把存储键还原为 Location。
     * 格式为 world;x;y;z，若 world 未加载则返回 null。
     */
    public Location keyToLocation(String key) {
        String[] parts = key.split(";", 4);
        if (parts.length != 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            int x = Integer.parseInt(parts[1]);
            int y = Integer.parseInt(parts[2]);
            int z = Integer.parseInt(parts[3]);
            return new Location(world, x, y, z);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
