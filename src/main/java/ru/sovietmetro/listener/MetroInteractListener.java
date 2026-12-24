package ru.sovietmetro.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.sovietmetro.SovietMetroPlugin;
import ru.sovietmetro.model.MetroTrain;
import ru.sovietmetro.model.MetroWagon;

public class MetroInteractListener implements Listener {

    private final SovietMetroPlugin plugin;

    public MetroInteractListener(SovietMetroPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Interaction interaction)) return;
        Player player = event.getPlayer();

        // 1. Проверка турникета
        if (plugin.getInfraManager().tryPayTurnstile(player, interaction.getUniqueId())) return;

        // 2. Посадка в вагон или заправка углём
        ItemStack handItem = player.getInventory().getItemInMainHand();
        for (MetroTrain train : plugin.getActiveTrains()) {
            MetroWagon.Seat seat = train.findSeat(interaction.getUniqueId());
            if (seat == null) continue;

            double fuelVal = switch (handItem.getType()) {
                case COAL -> 15.0;
                case CHARCOAL -> 10.0;
                case COAL_BLOCK -> 100.0;
                default -> 0.0;
            };
            if (fuelVal > 0) {
                if (train.addFuel(fuelVal)) {
                    handItem.setAmount(handItem.getAmount() - 1);
                    player.sendMessage(Component.text("Заправлено углём (+" + (int) fuelVal + "%).", NamedTextColor.GREEN));
                } else {
                    player.sendMessage(Component.text("Бак полон (100%).", NamedTextColor.YELLOW));
                }
                return;
            }

            if (seat.mountAnchor.getPassengers().isEmpty()) {
                seat.mountAnchor.addPassenger(player);
                if (seat.isDriverSeat) {
                    player.sendMessage(Component.text("Вы в кабине машиниста! Открываем пульт управления мышкой...", NamedTextColor.AQUA));
                    plugin.getControlPanelGUI().open(player, train);
                } else {
                    player.sendMessage(Component.text("Вы заняли место в вагоне 81-717.", NamedTextColor.GRAY));
                }
            }
            return;
        }
    }

    @EventHandler
    public void onOpenPanelItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType() != Material.PAPER || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        NamespacedKey model = meta.getItemModel();
        if (model != null && model.equals(new NamespacedKey("sovietmetro", "btn_panel_key"))) {
            event.setCancelled(true);
            for (MetroTrain train : plugin.getActiveTrains()) {
                if (player.equals(train.getDriver())) {
                    plugin.getControlPanelGUI().open(player, train);
                    return;
                }
            }
            if (!plugin.getActiveTrains().isEmpty()) {
                plugin.getControlPanelGUI().open(player, plugin.getActiveTrains().getLast());
            }
        }
    }
}
