package me.in7.inblock;

import me.in7.inblock.command.InbCommand;
import me.in7.inblock.config.BlockDefinition;
import me.in7.inblock.config.ConfigManager;
import me.in7.inblock.gui.WarehouseHolder;
import me.in7.inblock.listener.BlockListener;
import me.in7.inblock.listener.WarehouseListener;
import me.in7.inblock.store.PlacedBlockStore;
import me.in7.inblock.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * InBlock 主类。
 *
 * <p>负责插件的启动/关闭，并提供两个共享能力：</p>
 * <ul>
 *   <li>把 {@link BlockDefinition} 渲染成带隐藏标记（PDC）的物品；</li>
 *   <li>从物品上读回它对应的方块 ID。</li>
 * </ul>
 */
public final class InBlock extends JavaPlugin {

    private ConfigManager configManager;
    private PlacedBlockStore placedBlockStore;
    private BlockListener blockListener;

    // 写在物品 PersistentDataContainer 上的标记键，值为方块定义 ID。
    // 放置/给予的物品都带这个标记，用来识别"这是哪种自定义方块"。
    private NamespacedKey blockIdKey;

    @Override
    public void onEnable() {
        // 首次运行时把默认 config.yml 释放到插件目录
        saveDefaultConfig();

        this.blockIdKey = new NamespacedKey(this, "block-id");

        this.configManager = new ConfigManager(this);
        this.configManager.reload();

        this.placedBlockStore = new PlacedBlockStore(this);
        this.placedBlockStore.load();

        // 注册命令
        PluginCommand inb = getCommand("inb");
        if (inb != null) {
            InbCommand executor = new InbCommand(this);
            inb.setExecutor(executor);
            inb.setTabCompleter(executor);
        } else {
            getLogger().severe("找不到 inb 命令，请检查 plugin.yml。");
        }

        // 注册监听器
        this.blockListener = new BlockListener(this);
        Bukkit.getPluginManager().registerEvents(blockListener, this);
        Bukkit.getPluginManager().registerEvents(new WarehouseListener(this), this);

        // 为已有方块重新生成全息字（服务端重启后实体已消失）
        refreshHolograms();

        getLogger().info("InBlock 已启用。");
    }

    @Override
    public void onDisable() {
        // 关闭前清理全息字实体（它们是非持久化的，避免世界里残留）
        clearAllHologramEntities();
        if (placedBlockStore != null) {
            placedBlockStore.save();
        }
        getLogger().info("InBlock 已关闭。");
    }

    // ---------------------------------------------------------------
    //  共享能力
    // ---------------------------------------------------------------

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public PlacedBlockStore getPlacedBlockStore() {
        return placedBlockStore;
    }

    public NamespacedKey getBlockIdKey() {
        return blockIdKey;
    }

    /**
     * 按方块定义生成一个带标记的物品（用于 give / 仓库界面 / 破坏掉落）。
     *
     * @param def    方块定义
     * @param amount 数量
     * @return 渲染好的物品；若材质无效返回 null
     */
    public ItemStack createItem(BlockDefinition def, int amount) {
        Material material = Material.matchMaterial(def.material());
        if (material == null) {
            return null;
        }

        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();

        // 显示名
        meta.displayName(TextUtil.color(def.displayName()));

        // lore
        List<Component> lore = new ArrayList<>();
        for (String line : def.lore()) {
            lore.add(TextUtil.color(line));
        }
        meta.lore(lore);

        // 打上隐藏标记：记录这是哪种自定义方块
        meta.getPersistentDataContainer().set(blockIdKey, PersistentDataType.STRING, def.id());

        item.setItemMeta(meta);
        return item;
    }

    /**
     * 从物品上读回它对应的自定义方块 ID。
     *
     * @return 方块 ID；若该物品不是自定义方块则返回 null
     */
    public String readBlockId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return pdc.get(blockIdKey, PersistentDataType.STRING);
    }

    /**
     * 创建并打开仓库界面：陈列所有已配置的自定义方块。
     */
    public void openWarehouse(Player player) {
        List<BlockDefinition> defs = configManager.all();

        // 按需求向上取整到整行（9 格一行），至少 1 行，最多 6 行
        int rows = Math.max(1, Math.min(6, (int) Math.ceil(defs.size() / 9.0)));
        int size = rows * 9;

        WarehouseHolder holder = new WarehouseHolder();
        Inventory inv = Bukkit.createInventory(holder, size, Component.text("InBlock 仓库"));
        holder.setInventory(inv);

        for (BlockDefinition def : defs) {
            ItemStack item = createItem(def, 1);
            if (item != null) {
                inv.addItem(item);
            }
        }

        player.openInventory(inv);
    }

    // ---------------------------------------------------------------
    //  全息字恢复 / 清理
    // ---------------------------------------------------------------

    /**
     * 刷新所有全息字：先清掉现有的，再为所有已放置且开启全息字的方块重新生成。
     * 启动时与 {@code /inb reload} 时都会调用，保证全息字与最新配置一致。
     * 若某个方块所在的世界尚未加载，则跳过。
     */
    public void refreshHolograms() {
        // 先清理现有全息字实体，避免重复
        clearAllHologramEntities();

        int count = 0;
        for (Map.Entry<String, String> entry : placedBlockStore.all().entrySet()) {
            String blockId = entry.getValue();
            BlockDefinition def = configManager.get(blockId);
            if (def == null || !def.hologram()) {
                continue;
            }

            Location loc = placedBlockStore.keyToLocation(entry.getKey());
            if (loc == null) {
                continue; // 世界未加载
            }

            blockListener.spawnHologram(loc, def);
            count++;
        }

        if (count > 0) {
            getLogger().info("已为 " + count + " 个方块生成全息字。");
        }
    }

    /**
     * 移除所有当前已生成的全息字实体并清空记录。
     * 用于关闭、reload 前的清理（全息字实体非持久化，避免世界里残留）。
     */
    public void clearAllHologramEntities() {
        if (placedBlockStore == null) {
            return;
        }
        for (UUID uuid : placedBlockStore.allHologramIds()) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) {
                entity.remove();
            }
        }
        placedBlockStore.clearHolograms();
    }
}
