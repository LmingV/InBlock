package me.in7.inblock.listener;

import me.in7.inblock.InBlock;
import me.in7.inblock.config.BlockDefinition;
import me.in7.inblock.util.TextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * 自定义方块的核心行为：
 * <ul>
 *   <li>放置：记录"这个坐标是哪种自定义方块"，必要时生成全息字。</li>
 *   <li>右键：执行配置里的命令（先校验权限）。</li>
 *   <li>破坏：阻止原版掉落，改为掉落带原名/原 lore 的自定义物品，清理全息字。</li>
 * </ul>
 */
public class BlockListener implements Listener {

    private final InBlock plugin;

    public BlockListener(InBlock plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------
    //  放置
    // ---------------------------------------------------------------
    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        ItemStack inHand = event.getItemInHand();
        String blockId = plugin.readBlockId(inHand);
        if (blockId == null) {
            return; // 普通方块，不管
        }

        // 配置里可能已经删掉了这个 ID，做个兜底
        if (!plugin.getConfigManager().exists(blockId)) {
            return;
        }

        BlockDefinition def = plugin.getConfigManager().get(blockId);
        Location loc = event.getBlockPlaced().getLocation();
        plugin.getPlacedBlockStore().set(loc, blockId);

        // 如果开启了全息字，生成 TextDisplay
        if (def != null && def.hologram()) {
            spawnHologram(loc, def);
        }
    }

    // ---------------------------------------------------------------
    //  右键执行命令
    // ---------------------------------------------------------------
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        // 只处理右键方块，且只认主手，避免一次交互触发两遍
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }

        Location loc = event.getClickedBlock().getLocation();
        String blockId = plugin.getPlacedBlockStore().get(loc);
        if (blockId == null) {
            return; // 不是自定义方块
        }

        BlockDefinition def = plugin.getConfigManager().get(blockId);
        if (def == null) {
            return; // 配置已删除
        }

        Player player = event.getPlayer();

        // 阻止右键的默认行为（比如方块本身的交互），交互归我们处理
        event.setCancelled(true);

        // 权限校验：需要拥有 permissions 列表里的全部权限
        for (String perm : def.permissions()) {
            if (!player.hasPermission(perm)) {
                player.sendMessage(Component.text("你没有权限使用该方块（缺少权限：" + perm + "）。",
                        NamedTextColor.RED));
                return;
            }
        }

        executeCommands(player, def.commands());
    }

    /**
     * 执行方块配置的命令列表。
     *
     * <p>支持前缀：</p>
     * <ul>
     *   <li>无前缀 / [console]：以控制台身份执行</li>
     *   <li>[player]：以玩家身份执行</li>
     * </ul>
     * 占位符 %player% 会替换成玩家名。
     */
    private void executeCommands(Player player, List<String> commands) {
        for (String raw : commands) {
            if (raw == null || raw.isBlank()) {
                continue;
            }

            String line = raw.trim();
            CommandSender executor = Bukkit.getConsoleSender();

            if (line.startsWith("[player]")) {
                executor = player;
                line = line.substring("[player]".length()).trim();
            } else if (line.startsWith("[console]")) {
                line = line.substring("[console]".length()).trim();
            }

            if (line.isEmpty()) {
                continue;
            }

            String finalCommand = line.replace("%player%", player.getName());
            Bukkit.dispatchCommand(executor, finalCommand);
        }
    }

    // ---------------------------------------------------------------
    //  破坏：掉落原物品
    // ---------------------------------------------------------------
    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Location loc = event.getBlock().getLocation();
        String blockId = plugin.getPlacedBlockStore().remove(loc);
        if (blockId == null) {
            return; // 不是自定义方块，走原版逻辑
        }

        BlockDefinition def = plugin.getConfigManager().get(blockId);

        // 阻止原版掉落（否则会掉一个没有名字/lore 的普通方块）
        event.setDropItems(false);

        // 配置还在的话，掉落带原名/原 lore 的自定义物品
        if (def != null) {
            ItemStack drop = plugin.createItem(def, 1);
            if (drop != null) {
                loc.getWorld().dropItemNaturally(loc.toCenterLocation(), drop);
            }
        }

        // 清理全息字
        removeHologram(loc);
    }

    // ---------------------------------------------------------------
    //  全息字
    // ---------------------------------------------------------------

    /**
     * 在方块上方生成全息字 TextDisplay，显示 displayName。
     *
     * @param blockLoc 方块的 Location（整数坐标）
     * @param def      方块定义（提供全息文本和颜色）
     */
    public void spawnHologram(Location blockLoc, BlockDefinition def) {
        World world = blockLoc.getWorld();
        if (world == null) {
            return;
        }

        // 先清理可能残留的旧全息字（如重新放置方块）
        removeHologram(blockLoc);

        Component text = TextUtil.color(def.displayName());

        // 全息字位置：方块正中心上方 1.2 格
        Location holoLoc = blockLoc.clone().add(0.5, 1.2, 0.5);

        TextDisplay display = world.spawn(holoLoc, TextDisplay.class, td -> {
            td.text(text);
            td.setBillboard(Display.Billboard.CENTER);
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setSeeThrough(false);
            td.setShadowed(true);
            td.setPersistent(false); // 不随区块保存，重启后由插件重新生成
        });

        plugin.getPlacedBlockStore().setHologram(blockLoc, display.getUniqueId());
    }

    /**
     * 移除方块上方的全息字实体。
     *
     * @param blockLoc 方块的 Location（整数坐标）
     */
    public void removeHologram(Location blockLoc) {
        UUID uuid = plugin.getPlacedBlockStore().removeHologram(blockLoc);
        if (uuid == null) {
            return;
        }
        Entity entity = Bukkit.getEntity(uuid);
        if (entity != null) {
            entity.remove();
        }
    }
}
