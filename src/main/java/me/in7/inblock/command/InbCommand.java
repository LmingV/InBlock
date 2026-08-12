package me.in7.inblock.command;

import me.in7.inblock.InBlock;
import me.in7.inblock.config.BlockDefinition;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 处理 /inb 命令及其 Tab 补全。
 *
 * <pre>
 *   /inb open
 *   /inb give &lt;玩家&gt; &lt;方块ID&gt; &lt;数量&gt;
 *   /inb reload
 * </pre>
 */
public class InbCommand implements TabExecutor {

    private final InBlock plugin;

    public InbCommand(InBlock plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "open" -> handleOpen(sender);
            case "give" -> handleGive(sender, args);
            case "reload" -> handleReload(sender);
            default -> sendUsage(sender);
        }
        return true;
    }

    // ---------------------------------------------------------------
    //  /inb open
    // ---------------------------------------------------------------
    private void handleOpen(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("该命令只能由玩家执行。", NamedTextColor.RED));
            return;
        }
        if (!player.hasPermission("Inblock.open")) {
            noPermission(player);
            return;
        }
        plugin.openWarehouse(player);
    }

    // ---------------------------------------------------------------
    //  /inb give <玩家> <方块ID> <数量>
    // ---------------------------------------------------------------
    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("Inblock.give")) {
            noPermission(sender);
            return;
        }
        if (args.length != 4) {
            sender.sendMessage(Component.text("用法：/inb give <玩家> <方块ID> <数量>", NamedTextColor.RED));
            return;
        }

        // 目标玩家（必须在线，给在线玩家发物品才有意义）
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("玩家 " + args[1] + " 不在线。", NamedTextColor.RED));
            return;
        }

        // 方块 ID
        String blockId = args[2];
        BlockDefinition def = plugin.getConfigManager().get(blockId);
        if (def == null) {
            sender.sendMessage(Component.text("不存在方块 ID：" + blockId, NamedTextColor.RED));
            return;
        }

        // 数量
        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("数量必须是整数。", NamedTextColor.RED));
            return;
        }
        if (amount <= 0) {
            sender.sendMessage(Component.text("数量必须大于 0。", NamedTextColor.RED));
            return;
        }

        // 生成物品并发放；背包满了的部分掉落在玩家脚下
        ItemStack item = plugin.createItem(def, amount);
        if (item == null) {
            sender.sendMessage(Component.text("生成物品失败，请检查该方块的 material 配置。", NamedTextColor.RED));
            return;
        }
        target.getInventory().addItem(item).values()
                .forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));

        sender.sendMessage(Component.text("已给予 " + target.getName() + " "
                + amount + " 个 [" + blockId + "]。", NamedTextColor.GREEN));
    }

    // ---------------------------------------------------------------
    //  /inb reload
    // ---------------------------------------------------------------
    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("Inblock.reload")) {
            noPermission(sender);
            return;
        }
        plugin.getConfigManager().reload();
        sender.sendMessage(Component.text("InBlock 配置已重载，共 "
                + plugin.getConfigManager().all().size() + " 个自定义方块。", NamedTextColor.GREEN));
    }

    // ---------------------------------------------------------------
    //  辅助
    // ---------------------------------------------------------------
    private void sendUsage(CommandSender sender) {
        sender.sendMessage(Component.text("InBlock 命令：", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("  /inb open", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("  /inb give <玩家> <方块ID> <数量>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("  /inb reload", NamedTextColor.YELLOW));
    }

    private void noPermission(CommandSender sender) {
        sender.sendMessage(Component.text("你没有权限执行该操作。", NamedTextColor.RED));
    }

    // ---------------------------------------------------------------
    //  Tab 补全
    // ---------------------------------------------------------------
    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                       @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return filter(List.of("open", "give", "reload"), args[0]);
        }

        if (args[0].equalsIgnoreCase("give")) {
            if (args.length == 2) {
                // 在线玩家名
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    names.add(p.getName());
                }
                return filter(names, args[1]);
            }
            if (args.length == 3) {
                // 方块 ID
                return filter(plugin.getConfigManager().ids(), args[2]);
            }
            if (args.length == 4) {
                return filter(List.of("1", "16", "32", "64"), args[3]);
            }
        }

        return Collections.emptyList();
    }

    /** 按已输入前缀过滤候选项（忽略大小写）。 */
    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> result = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase().startsWith(lower)) {
                result.add(opt);
            }
        }
        return result;
    }
}
