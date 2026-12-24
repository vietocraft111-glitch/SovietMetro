package ru.sovietmetro.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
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
                                                            // Выравниваем состав по сторонам света (0, 90, 180, 270)
                                                            loc.setYaw(Math.round(loc.getYaw() / 90f) * 90f);

                                                            MetroTrain train = new MetroTrain(loc, wagons, route, dest);
                                                            plugin.getActiveTrains().add(train);
                                                            player.sendMessage(Component.text(
                                                                    "Состав 81-717 (" + wagons + " ваг.) маршрута №" + route + " «" + dest + "» заспавнен!",
                                                                    NamedTextColor.AQUA
                                                            ));
                                                            return Command.SINGLE_SUCCESS;
                                                        })))))
                        .then(Commands.literal("doors")
                                .then(Commands.argument("side", StringArgumentType.word())
                                        .then(Commands.argument("action", StringArgumentType.word())
                                                .executes(ctx -> {
                                                    if (plugin.getActiveTrains().isEmpty()) {
                                                        ctx.getSource().getSender().sendMessage(Component.text("Нет активных составов.", NamedTextColor.RED));
                                                        return 0;
                                                    }
                                                    String side = StringArgumentType.getString(ctx, "side");
                                                    boolean open = StringArgumentType.getString(ctx, "action").equalsIgnoreCase("open");
                                                    MetroTrain train = plugin.getActiveTrains().getLast();
                                                    train.setDoors(side, open);
                                                    ctx.getSource().getSender().sendMessage(Component.text(
                                                            open ? "Двери открываются..." : "Осторожно, двери закрываются!",
                                                            NamedTextColor.GREEN
                                                    ));
                                                    return Command.SINGLE_SUCCESS;
                                                }))))
                        .then(Commands.literal("sign")
                                .then(Commands.argument("route", StringArgumentType.word())
                                        .then(Commands.argument("destination", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    if (plugin.getActiveTrains().isEmpty()) return 0;
                                                    String route = StringArgumentType.getString(ctx, "route");
                                                    String dest = StringArgumentType.getString(ctx, "destination");
                                                    plugin.getActiveTrains().getLast().updateSign(route, dest);
                                                    ctx.getSource().getSender().sendMessage(Component.text(
                                                            "Маршрут обновлён: №" + route + " — " + dest,
                                                            NamedTextColor.GOLD
                                                    ));
                                                    return Command.SINGLE_SUCCESS;
                                                }))))
                        .then(Commands.literal("remove")
                                .executes(ctx -> {
                                    plugin.getActiveTrains().forEach(MetroTrain::remove);
                                    plugin.getActiveTrains().clear();
                                    ctx.getSource().getSender().sendMessage(Component.text("Все составы удалены.", NamedTextColor.YELLOW));
                                    return Command.SINGLE_SUCCESS;
                                }))
                        .build(),
                "Управление советскими метропоездами 81-717"
        );
    }
}
