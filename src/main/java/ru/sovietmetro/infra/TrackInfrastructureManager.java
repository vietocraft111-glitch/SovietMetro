package ru.sovietmetro.infra;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import ru.sovietmetro.SovietMetroPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Специальная инфраструктура метро:
 * - Контактный рельс (жёлтый короб с ударом тока)
 * - Станционные маркеры (автоторможение и открытие дверей)
 * - Тоннельные светофоры АЛС-АРС (автостоп на красный)
 * - Советские турникеты (пропуск за "5 копеек" — золотой самородок)
 */
public class TrackInfrastructureManager {

    public record StationMarker(Location location, String name, String platformSide) {}

    public static class TunnelSignal {
        public final Location location;
        public final ItemDisplay display;
        public boolean red;
        public TunnelSignal(Location loc, ItemDisplay d, boolean red) {
            this.location = loc; this.display = d; this.red = red;
        }
    }

    public static class Turnstile {
        public final Location location;
        public final ItemDisplay display;
        public final Interaction clickBox;
        public int openTicks = 0;
        public Turnstile(Location loc, ItemDisplay d, Interaction box) {
            this.location = loc; this.display = d; this.clickBox = box;
        }
    }

    private final SovietMetroPlugin plugin;
    private final List<Location> contactRails = new ArrayList<>();
    private final List<ItemDisplay> staticDisplays = new ArrayList<>();
    private final List<StationMarker> stations = new ArrayList<>();
    private final List<TunnelSignal> signals = new ArrayList<>();
    private final List<Turnstile> turnstiles = new ArrayList<>();
    private int tick = 0;

    public TrackInfrastructureManager(SovietMetroPlugin plugin) {
        this.plugin = plugin;
    }

    public void placeContactRail(Location loc) {
        contactRails.add(loc.clone());
        staticDisplays.add(spawnInfraModel(loc, "metro_contact_rail", 1.0f));
    }

    public void addStation(Location loc, String name, String side) {
        stations.add(new StationMarker(loc.clone(), name, side));
    }

    public void placeSignal(Location loc, boolean startRed) {
        ItemDisplay d = spawnInfraModel(loc, startRed ? "signal_red" : "signal_green", 1.2f);
        signals.add(new TunnelSignal(loc.clone(), d, startRed));
    }

    public void toggleNearestSignal(Location loc) {
        for (TunnelSignal s : signals) {
            if (s.location.distanceSquared(loc) < 25) {
                s.red = !s.red;
                setDisplayModel(s.display, s.red ? "signal_red" : "signal_green");
            }
        }
    }

    public void placeTurnstile(Location loc) {
        ItemDisplay d = spawnInfraModel(loc, "turnstile_closed", 1.0f);
        Interaction box = loc.getWorld().spawn(loc.clone().add(0, 0.5, 0), Interaction.class, i -> {
            i.setInteractionWidth(1.4f);
            i.setInteractionHeight(1.4f);
            i.setResponsive(true);
        });
        turnstiles.add(new Turnstile(loc.clone(), d, box));
    }

    public boolean tryPayTurnstile(Player player, UUID interactionId) {
        for (Turnstile t : turnstiles) {
            if (!t.clickBox.getUniqueId().equals(interactionId)) continue;
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType() == Material.GOLD_NUGGET) {
                hand.setAmount(hand.getAmount() - 1);
                t.openTicks = 60; // Открыт на 3 секунды
                setDisplayModel(t.display, "turnstile_open");
                player.playSound(t.location, Sound.BLOCK_NOTE_BLOCK_BELL, 0.9f, 1.6f);
                player.sendMessage(Component.text("Оплачено (5 копеек). Проходите!", NamedTextColor.GREEN));
            } else {
                player.playSound(t.location, Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.6f);
                player.sendMessage(Component.text("Опустите 5 копеек (Золотой самородок) в турникет!", NamedTextColor.RED));
            }
            return true;
        }
        return false;
    }

    public void tick() {
        tick++;
        // 1. Проверка удара током от контактного рельса
        if (tick % 10 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                for (Location cr : contactRails) {
                    if (cr.getWorld().equals(p.getWorld()) && cr.distanceSquared(p.getLocation()) < 0.85) {
                        p.damage(4.0);
                        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 0.5, 0), 15, 0.3, 0.3, 0.3, 0.1);
                        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.3f, 2.0f);
                        p.sendActionBar(Component.text("⚡ ОПАСНО! КОНТАКТНЫЙ РЕЛЬС 825В!", NamedTextColor.RED));
                    }
                }
            }
        }

        // 2. Обновление турникетов (автозакрытие + защита от «зайцев»)
        for (Turnstile t : turnstiles) {
            if (t.openTicks > 0) {
                t.openTicks--;
                if (t.openTicks == 0) {
                    setDisplayModel(t.display, "turnstile_closed");
                }
            } else if (tick % 4 == 0) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (t.location.getWorld().equals(p.getWorld()) && t.location.distanceSquared(p.getLocation()) < 0.65) {
                        Vector push = p.getLocation().toVector().subtract(t.location.toVector()).normalize().multiply(0.5);
                        push.setY(0.15);
                        p.setVelocity(push);
                        p.playSound(t.location, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.8f);
                        p.sendActionBar(Component.text("⛔ Проход запрещён! Опустите 5 копеек (Золотой самородок)", NamedTextColor.RED));
                    }
                }
            }
        }
    }

    public StationMarker findStationNear(Location loc) {
        for (StationMarker s : stations) {
            if (s.location().getWorld().equals(loc.getWorld()) && s.location().distanceSquared(loc) < 4.5) {
                return s;
            }
        }
        return null;
    }

    public boolean isRedSignalNear(Location loc) {
        for (TunnelSignal s : signals) {
            if (s.red && s.location.getWorld().equals(loc.getWorld()) && s.location.distanceSquared(loc) < 6.0) {
                return true;
            }
        }
        return false;
    }

    private ItemDisplay spawnInfraModel(Location loc, String modelId, float scale) {
        World w = loc.getWorld();
        return w.spawn(loc, ItemDisplay.class, d -> {
            setDisplayModel(d, modelId);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(
                    new Vector3f(0f, 0.5f, 0f), new AxisAngle4f(),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()
            ));
        });
    }

    private void setDisplayModel(ItemDisplay d, String modelId) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(new NamespacedKey("sovietmetro", modelId));
        stack.setItemMeta(meta);
        d.setItemStack(stack);
    }

    public void removeAll() {
        staticDisplays.forEach(ItemDisplay::remove);
        staticDisplays.clear();
        signals.forEach(s -> s.display.remove());
        signals.clear();
        turnstiles.forEach(t -> { t.display.remove(); t.clickBox.remove(); });
        turnstiles.clear();
        contactRails.clear();
        stations.clear();
    }
}
