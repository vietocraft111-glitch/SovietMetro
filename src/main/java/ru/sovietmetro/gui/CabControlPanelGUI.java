package ru.sovietmetro.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.sovietmetro.SovietMetroPlugin;
import ru.sovietmetro.model.MetroTrain;

import java.util.List;

/**
 * Интерактивный пульт управления машиниста (управление мышкой и курсором в GUI-панели).
 * Использует кастомные иконки кнопок и текстуру пульта из ресурспака SovietMetro.
 */
public class CabControlPanelGUI implements Listener {

    private static final String TITLE_MARKER = "Пульт 81-717";
    private final SovietMetroPlugin plugin;

    public CabControlPanelGUI(SovietMetroPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, MetroTrain train) {
        // Префикс ресурспака () отрисовывает текстуру советского пульта поверх окна GUI
        Component title = Component.text("", NamedTextColor.WHITE)
                .append(Component.text(TITLE_MARKER + " [" + train.getSpeedKmh() + " км/ч]", NamedTextColor.DARK_GRAY));
        Inventory inv = Bukkit.createInventory(null, 54, title);
        populate(inv, train);
        player.openInventory(inv);
    }

    private void populate(Inventory inv, MetroTrain train) {
        inv.clear();
        // Левая секция — КОНТРОЛЛЕР МАШИНИСТА
        inv.setItem(10, btn("btn_drive2", "▲▲ ХОД-2 (Макс. разгон)", NamedTextColor.GREEN,
                train.getController() == MetroTrain.ControllerPos.DRIVE_2 ? "● АКТИВНО" : "Нажмите для переключения"));
        inv.setItem(19, btn("btn_drive1", "▲ ХОД-1 (Плавный ход)", NamedTextColor.GREEN,
                train.getController() == MetroTrain.ControllerPos.DRIVE_1 ? "● АКТИВНО" : "Нажмите для переключения"));
        inv.setItem(28, btn("btn_coast", "● ВЫБЕГ (0)", NamedTextColor.GRAY,
                train.getController() == MetroTrain.ControllerPos.COAST ? "● АКТИВНО" : "Движение по инерции"));
        inv.setItem(37, btn("btn_brake", "▼ ТОРМОЗ", NamedTextColor.GOLD,
                train.getController() == MetroTrain.ControllerPos.BRAKE ? "● АКТИВНО" : "Плавное торможение"));
        inv.setItem(46, btn("btn_stop", "✖ СТОП-КРАН (Аварийный)", NamedTextColor.RED,
                "Экстренное торможение с искрами!"));

        // Центральная секция — ДВЕРИ И СВЕТ
        inv.setItem(13, btn("btn_doors_l", "◄ Левые двери: " + (train.isLeftDoorsOpen() ? "ОТКР" : "ЗАКР"),
                NamedTextColor.AQUA, "Клик мышкой — открыть / закрыть"));
        inv.setItem(14, btn("btn_doors_r", "Правые двери: " + (train.isRightDoorsOpen() ? "ОТКР" : "ЗАКР") + " ►",
                NamedTextColor.AQUA, "Клик мышкой — открыть / закрыть"));
        inv.setItem(22, btn("btn_lights", "☀ Фары: " + train.getHeadlightModeLabel(),
                NamedTextColor.YELLOW, "Переключить: Белые 1-4-1 / Красные / Выкл"));
        inv.setItem(23, btn("btn_lights", "💡 Свет в салоне: " + (train.isInteriorLightsOn() ? "ВКЛ" : "ВЫКЛ"),
                NamedTextColor.YELLOW, "Включить или погасить лампы салона"));

        // Правая секция — ИНФОРМАТОР, ГУДОК, НОВЫЙ ГОД И ТОПЛИВО
        inv.setItem(16, btn("btn_announcer", "📢 Информатор АСНП", NamedTextColor.LIGHT_PURPLE,
                "Объявить: «Осторожно, двери закрываются!»"));
        inv.setItem(25, btn("btn_horn", "📯 Гудок (Тифон)", NamedTextColor.GOLD,
                "Подать двухтональный звуковой сигнал"));
        inv.setItem(34, btn("btn_holiday", "🎄 Новогодний состав: " + (train.isHolidayMode() ? "ВКЛ" : "ВЫКЛ"),
                NamedTextColor.GREEN, "Гирлянды, ёлочка в кабине и поздравление!"));
        inv.setItem(43, btn("btn_fuel", "⛽ Уголь в баке: " + train.getFuelPercent() + "%",
                train.getFuelPercent() < 20 ? NamedTextColor.RED : NamedTextColor.GRAY,
                "Кликните, чтобы подкинуть 1 уголь из инвентаря"));
    }

    private ItemStack btn(String modelId, String name, NamedTextColor color, String loreLine) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(new NamespacedKey("sovietmetro", modelId));
        meta.displayName(Component.text(name, color, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text(loreLine, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onPanelClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String plainTitle = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(event.getView().title());
        if (!plainTitle.contains(TITLE_MARKER)) return;

        event.setCancelled(true);
        MetroTrain train = findTrainForDriver(player);
        if (train == null) {
            player.closeInventory();
            return;
        }

        int slot = event.getRawSlot();
        switch (slot) {
            case 10 -> train.setController(MetroTrain.ControllerPos.DRIVE_2);
            case 19 -> train.setController(MetroTrain.ControllerPos.DRIVE_1);
            case 28 -> train.setController(MetroTrain.ControllerPos.COAST);
            case 37 -> train.setController(MetroTrain.ControllerPos.BRAKE);
            case 46 -> train.triggerEmergencyBrake();
            case 13 -> train.toggleDoorsWithWarning("left");
            case 14 -> train.toggleDoorsWithWarning("right");
            case 22 -> train.cycleHeadlights();
            case 23 -> train.toggleInteriorLights();
            case 16 -> train.playAnnouncerManual();
            case 25 -> train.honkHorn();
            case 34 -> train.setHolidayMode(!train.isHolidayMode());
            case 43 -> {
                if (player.getInventory().contains(Material.COAL)) {
                    player.getInventory().removeItem(new ItemStack(Material.COAL, 1));
                    train.addFuel(15.0);
                } else {
                    player.sendMessage(Component.text("В инвентаре нет угля!", NamedTextColor.RED));
                }
            }
            default -> { return; }
        }
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
        populate(event.getInventory(), train);
    }

    private MetroTrain findTrainForDriver(Player player) {
        for (MetroTrain train : plugin.getActiveTrains()) {
            if (player.equals(train.getDriver())) return train;
        }
        return plugin.getActiveTrains().isEmpty() ? null : plugin.getActiveTrains().getLast();
    }
}
