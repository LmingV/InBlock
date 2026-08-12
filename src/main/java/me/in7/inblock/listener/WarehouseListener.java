package me.in7.inblock.listener;

import me.in7.inblock.InBlock;
import me.in7.inblock.gui.WarehouseHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 处理仓库界面的点击。
 *
 * <p>仓库是一个"取货架"：点击某个方块就把它（1 个）放进背包，
 * 而不是让玩家把界面里的物品搬走或塞东西进来。所以这里：</p>
 * <ul>
 *   <li>取消所有默认点击行为（防止拿走/换位/塞入）；</li>
 *   <li>左键点击有效格子时，给玩家发 1 个对应的自定义方块。</li>
 * </ul>
 */
public class WarehouseListener implements Listener {

    private final InBlock plugin;

    public WarehouseListener(InBlock plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // 只处理我们自己的仓库界面
        if (!(event.getInventory().getHolder() instanceof WarehouseHolder)) {
            return;
        }

        // 仓库界面里一律禁止默认行为（拿取、放入、shift 移动等）
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // 只响应点在仓库区域（上半部分）的点击，忽略点自己背包
        if (event.getClickedInventory() == null
                || !(event.getClickedInventory().getHolder() instanceof WarehouseHolder)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) {
            return;
        }

        String blockId = plugin.readBlockId(clicked);
        if (blockId == null) {
            return;
        }

        // 配置可能已变动，重新按 ID 取定义生成一份干净的物品发给玩家
        var def = plugin.getConfigManager().get(blockId);
        if (def == null) {
            return;
        }

        ItemStack give = plugin.createItem(def, 1);
        if (give == null) {
            return;
        }

        // 背包满了就掉在脚下
        player.getInventory().addItem(give).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }
}
