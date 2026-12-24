package ru.sovietmetro.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.sovietmetro.SovietMetroPlugin;
import ru.sovietmetro.model.MetroTrain;

public class MetroCommand {

    public static void register(Commands registrar, SovietMetroPlugin plugin) {
        registrar.register(
                Commands.literal("metro")
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("wagons", IntegerArgumentType.integer(1, 8))
                                        .then(Commands.argument("route", StringArgumentType.word())
                                                .then(Commands.argument("destination", StringArgumentType.greedyString())
                                                        .executes(ctx -> {
                                                            if (!(ctx.getSource().getSender() instanceof Player player)) return 0;
                                                            int wagons = IntegerArgumentType.getInteger(ctx, "wagons");
                                                            String route = StringArgumentType.getString(ctx, "route");
                                                            String dest = StringArgumentType.getString(ctx, "destination");
                                                            Location loc = player.getLocation();
                                                            loc.setPitch(0f);
                                                            loc.setYaw(Math.round(loc.getYaw() / 90f) * 90f);

                                                            MetroTrain train = new MetroTrain(plugin, loc, wagons, route, dest);
                                                            plugin.getActiveTrains().add(train);
                                                            player.sendMessage(Component.text("Состав 81-717 (" + wagons + " ваг.) маршрута №" + route + " заспавнен!", NamedTextColor.AQUA));
                                                            return Command.SINGLE_SUCCESS;
                                                        })))))
                        .then(Commands.literal("panel")
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getSender() instanceof Player player)) return 0;
                                    if (!plugin.getActiveTrains().isEmpty()) {
                                        plugin.getControlPanelGUI().open(player, plugin.getActiveTrains().getLast());
                                    }
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .then(Commands.literal("key")
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getSender() instanceof Player player)) return 0;
                                    ItemStack key = new ItemStack(Material.PAPER);
                                    ItemMeta meta = key.getItemMeta();
                                    meta.setItemModel(new NamespacedKey("sovietmetro", "btn_panel_key"));
                                    meta.displayName(Component.text("Пульт машиниста 81-717 (ПКМ — открыть)", NamedTextColor.GOLD));
                                    key.setItemMeta(meta);
                                    player.getInventory().addItem(key);
                                    player.sendMessage(Component.text("Выдан Пульт машиниста! Кликни ПКМ, чтобы управлять поездом мышкой.", NamedTextColor.GREEN));
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .then(Commands.literal("holiday")
                                .then(Commands.argument("state", StringArgumentType.word())
                                        .executes(ctx -> {
                                            if (plugin.getActiveTrains().isEmpty()) return 0;
                                            boolean on = StringArgumentType.getString(ctx, "state").equalsIgnoreCase("on");
                                            plugin.getActiveTrains().getLast().setHolidayMode(on);
                                            ctx.getSource().getSender().sendMessage(Component.text(
                                                    on ? "🎄 Новогодний режим включён!" : "Новогодний режим выключен.", NamedTextColor.GREEN));
                                            return Command.SINGLE_SUCCESS;
                                        })))
                        .then(Commands.literal("track")
                                .then(Commands.literal("contact")
                                        .executes(ctx -> {
                                            if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                                            plugin.getInfraManager().placeContactRail(p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5));
                                            p.sendMessage(Component.text("⚡ Установлен контактный рельс (825В)!", NamedTextColor.YELLOW));
                                            return Command.SINGLE_SUCCESS;
                                        })))
                        .then(Commands.literal("station")
                                .then(Commands.argument("side", StringArgumentType.word())
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                                                    String side = StringArgumentType.getString(ctx, "side");
                                                    String name = StringArgumentType.getString(ctx, "name");
                                                    plugin.getInfraManager().addStation(p.getLocation(), name, side);
                                                    p.sendMessage(Component.text("Станция «" + name + "» (двери: " + side + ") добавлена!", NamedTextColor.AQUA));
                                                    return Command.SINGLE_SUCCESS;
                                                }))))
                        .then(Commands.literal("signal")
                                .then(Commands.literal("add")
                                        .executes(ctx -> {
                                            if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                                            plugin.getInfraManager().placeSignal(p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5), false);
                                            p.sendMessage(Component.text("Установлен светофор АЛС-АРС.", NamedTextColor.GREEN));
                                            return Command.SINGLE_SUCCESS;
                                        }))
                                .then(Commands.literal("toggle")
                                        .executes(ctx -> {
                                            if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                                            plugin.getInfraManager().toggleNearestSignal(p.getLocation());
                                            p.sendMessage(Component.text("Светофор переключён.", NamedTextColor.YELLOW));
                                            return Command.SINGLE_SUCCESS;
                                        })))
                        .then(Commands.literal("turnstile")
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
                                    plugin.getInfraManager().placeTurnstile(p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5));
                                    p.sendMessage(Component.text("Установлен советский турникет (проход за Золотой самородок).", NamedTextColor.GOLD));
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .then(Commands.literal("remove")
                                .executes(ctx -> {
                                    plugin.getActiveTrains().forEach(MetroTrain::remove);
                                    plugin.getActiveTrains().clear();
                                    ctx.getSource().getSender().sendMessage(Component.text("Все составы удалены.", NamedTextColor.YELLOW));
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .build(),
                "Управление советским метро 81-717 v3.0"
        );
    }
}
