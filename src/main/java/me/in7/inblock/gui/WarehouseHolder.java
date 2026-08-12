package me.in7.inblock.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * 仓库界面的 InventoryHolder 标识。
 *
 * <p>点击事件里通过 {@code inventory.getHolder() instanceof WarehouseHolder}
 * 来判断"这个界面是不是我们的仓库界面"，比对比标题更可靠。</p>
 */
public class WarehouseHolder implements InventoryHolder {

    private Inventory inventory;

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @NotNull
    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
