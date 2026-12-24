package ru.sovietmetro.model;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ru.sovietmetro.infra.TrackInfrastructureManager;
import ru.sovietmetro.track.RailNavigator;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

public class MetroTrain {

    public enum ControllerPos {
        EMERGENCY_BRAKE("ЭКСТР. ТОРМОЗ", -0.045),
        BRAKE("ТОРМОЗ", -0.018),
        COAST("ВЫБЕГ (0)", 0.0),
        DRIVE_1("ХОД-1", 0.008),
        DRIVE_2("ХОД-2", 0.016);

        public final String label;
        public final double accel;
        ControllerPos(String label, double accel) { this.label = label; this.accel = accel; }
    }

    private static final double WAGON_SPACING = 19.2;
    private static final double MAX_SPEED = 0.85;
    private static final double MAX_FUEL = 100.0;

    private final Plugin plugin;
    private final List<MetroWagon> wagons = new ArrayList<>();
    private final LinkedList<Location> pathHistory = new LinkedList<>();

    private ControllerPos controller = ControllerPos.COAST;
    private double speed = 0.0;
    private double fuel = 60.0;
    private boolean leftDoorsOpen = false;
    private boolean rightDoorsOpen = false;
    private boolean interiorLightsOn = true;
    private int headlightMode = 1; // 1=White 1-4-1, 2=Red, 0=Off
    private boolean holidayMode = false;

    private String routeNumber;
    private String destination;
    private int tickCounter = 0;
    private int powerGapCooldown = 0;
    private int stationStopCooldown = 0;

    public MetroTrain(Plugin plugin, Location startLocation, int wagonCount, String routeNumber, String destination) {
        this.plugin = plugin;
        this.routeNumber = routeNumber;
        this.destination = destination;
        int count = Math.max(1, Math.min(wagonCount, 8));
        double yawRad = Math.toRadians(startLocation.getYaw());
        double dirX = -Math.sin(yawRad);
        double dirZ = Math.cos(yawRad);

        int totalSteps = (int) ((count * WAGON_SPACING) / 0.2) + 20;
        for (int s = 0; s < totalSteps; s++) {
            pathHistory.addLast(startLocation.clone().subtract(dirX * (s * 0.2), 0, dirZ * (s * 0.2)));
        }

        for (int i = 0; i < count; i++) {
            boolean isHead = (i == 0 || (i == count - 1 && count > 1));
            Location wLoc = startLocation.clone().subtract(dirX * (i * WAGON_SPACING), 0, dirZ * (i * WAGON_SPACING));
            if (i == count - 1 && count > 1) wLoc.setYaw(startLocation.getYaw() + 180f);
            wagons.add(new MetroWagon(wLoc, isHead, routeNumber, destination, String.format("01 %02d", 32 + i)));
        }
    }

    public void tick(TrackInfrastructureManager infra) {
        tickCounter++;
        if (powerGapCooldown > 0) powerGapCooldown--;
        if (stationStopCooldown > 0) stationStopCooldown--;
        if (wagons.isEmpty()) return;

        boolean doorsAnyOpen = leftDoorsOpen || rightDoorsOpen;
        if (controller == ControllerPos.DRIVE_1 || controller == ControllerPos.DRIVE_2) {
            if (doorsAnyOpen) {
                controller = ControllerPos.COAST;
                notifyDriver(Component.text("Блокировка тяги: закройте двери перед отправлением!", NamedTextColor.RED));
            } else if (fuel <= 0.01) {
                controller = ControllerPos.COAST;
                notifyDriver(Component.text("Закончился уголь! Заправьте состав.", NamedTextColor.RED));
            } else {
                speed = Math.min(MAX_SPEED, speed + controller.accel);
                fuel = Math.max(0.0, fuel - (controller == ControllerPos.DRIVE_2 ? 0.032 : 0.016));
            }
        } else if (controller == ControllerPos.BRAKE || controller == ControllerPos.EMERGENCY_BRAKE) {
            speed = Math.max(0.0, speed + controller.accel);
            if (speed == 0.0) controller = ControllerPos.COAST;
        } else {
            speed = Math.max(0.0, speed - 0.0025);
        }

        if (speed > 0.001) {
            Location headLoc = wagons.getFirst().getCurrentLocation();

            // Проверка красного светофора АЛС-АРС (Автостоп!)
            if (infra.isRedSignalNear(headLoc) && controller != ControllerPos.EMERGENCY_BRAKE) {
                triggerEmergencyBrake();
                notifyDriver(Component.text("⛔ АВТОСТОП АЛС-АРС: проезд на красный сигнал светофора!", NamedTextColor.RED, TextDecoration.BOLD));
            }

            // Проверка токораздела (Золотой блок под рельсами — легендарное мигание света в Номерном!)
            if (powerGapCooldown == 0 && headLoc.clone().subtract(0, 1, 0).getBlock().getType() == Material.GOLD_BLOCK) {
                triggerPowerGapFlicker();
            }

            // Проверка станции (плавная автоостановка и открытие дверей)
            if (stationStopCooldown == 0) {
                var station = infra.findStationNear(headLoc);
                if (station != null && speed < 0.45) {
                    stationStopCooldown = 300;
                    speed = 0.0;
                    controller = ControllerPos.COAST;
                    setDoors(station.platformSide(), true);
                    broadcastToPassengers(Component.text("«Станция " + station.name() + ". Осторожно, при выходе из вагона не забывайте свои вещи!»", NamedTextColor.AQUA));
                }
            }

            Location nextHead = RailNavigator.stepAlongRails(headLoc, speed, false);
            if (nextHead == null) {
                speed = 0.0;
                controller = ControllerPos.COAST;
                playAtHead(Sound.BLOCK_ANVIL_LAND, 0.7f, 0.8f);
                notifyDriver(Component.text("Тупик! Рельсы закончились.", NamedTextColor.RED));
            } else {
                pathHistory.addFirst(nextHead);
                int maxHist = (int) ((wagons.size() * WAGON_SPACING) / 0.15) + 100;
                while (pathHistory.size() > maxHist) pathHistory.removeLast();

                for (int i = 0; i < wagons.size(); i++) {
                    Location target = sampleHistoryAtDistance(i * WAGON_SPACING);
                    if (i == wagons.size() - 1 && wagons.size() > 1) {
                        target = target.clone();
                        target.setYaw(target.getYaw() + 180f);
                    }
                    wagons.get(i).teleportTo(target);
                }
            }
        }

        handleSoundsAndParticles();
        if (tickCounter % 4 == 0) updateDriverHud();
    }

    private void triggerPowerGapFlicker() {
        powerGapCooldown = 80;
        if (!interiorLightsOn) return;
        playAtHead(Sound.BLOCK_LEVER_CLICK, 0.9f, 0.6f);
        wagons.forEach(w -> w.setInteriorLights(false));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (interiorLightsOn) {
                wagons.forEach(w -> w.setInteriorLights(true));
                playAtHead(Sound.BLOCK_LEVER_CLICK, 0.8f, 1.3f);
            }
        }, 12L);
    }

    private void handleSoundsAndParticles() {
        if (holidayMode && tickCounter % 8 == 0) {
            Location loc = wagons.getFirst().getCurrentLocation();
            if (loc.getWorld() != null) {
                loc.getWorld().spawnParticle(Particle.SNOWFLAKE, loc.clone().add(0, 3.8, 0), 6, 1.5, 0.3, 4.0, 0.02);
            }
        }
        if (speed <= 0.01) return;

        if (tickCounter % 12 == 0) {
            playAtHead(Sound.ENTITY_MINECART_RIDING, 0.45f, (float) Math.min(2.0, 0.55 + speed * 1.4));
        }
        int clackInterval = Math.max(6, (int) (18 - speed * 14));
        if (tickCounter % clackInterval == 0) {
            playAtHead(Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.25f, 0.6f);
        }
        if (controller == ControllerPos.BRAKE || controller == ControllerPos.EMERGENCY_BRAKE) {
            if (tickCounter % 5 == 0) playAtHead(Sound.BLOCK_GRINDSTONE_USE, 0.4f, (float) (1.2 + speed * 0.8));
            if (controller == ControllerPos.EMERGENCY_BRAKE) {
                Location loc = wagons.getFirst().getCurrentLocation();
                World w = loc.getWorld();
                if (w != null) {
                    w.spawnParticle(Particle.CRIT, loc.clone().add(0, 0.3, 0), 12, 0.8, 0.1, 0.8, 0.15);
                    w.spawnParticle(Particle.FLAME, loc.clone().add(0, 0.2, 0), 4, 0.6, 0.1, 0.6, 0.02);
                }
            }
        }
    }

    private void updateDriverHud() {
        Player driver = getDriver();
        if (driver == null) return;
        String doorText = (leftDoorsOpen || rightDoorsOpen) ? "ОТКР" : "ЗАКР";
        Component hud = Component.text("[" + controller.label + "] ", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text("| " + getSpeedKmh() + " км/ч ", NamedTextColor.AQUA))
                .append(Component.text("| Уголь: " + getFuelPercent() + "% ", fuel < 20 ? NamedTextColor.RED : NamedTextColor.GREEN))
                .append(Component.text("| Двери: " + doorText, (leftDoorsOpen || rightDoorsOpen) ? NamedTextColor.YELLOW : NamedTextColor.GRAY));
        driver.sendActionBar(hud);
    }

    public void toggleDoorsWithWarning(String side) {
        boolean currentlyOpen = side.equalsIgnoreCase("left") ? leftDoorsOpen : rightDoorsOpen;
        if (!currentlyOpen) {
            setDoors(side, true);
        } else {
            // Предупреждающий сигнал ОДЗ за 1.5 секунды до закрытия!
            playAnnouncerManual();
            playAtHead(Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.8f);
            Bukkit.getScheduler().runTaskLater(plugin, () -> setDoors(side, false), 30L);
        }
    }

    public void setDoors(String side, boolean open) {
        if (open && speed > 0.02) {
            notifyDriver(Component.text("Нельзя открывать двери на ходу!", NamedTextColor.RED));
            return;
        }
        boolean left = side.equalsIgnoreCase("left") || side.equalsIgnoreCase("both");
        boolean right = side.equalsIgnoreCase("right") || side.equalsIgnoreCase("both");
        if (left) leftDoorsOpen = open;
        if (right) rightDoorsOpen = open;

        playAtHead(Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, open ? 1.4f : 1.1f);
        for (int i = 0; i < wagons.size(); i++) {
            boolean rev = (i == wagons.size() - 1 && wagons.size() > 1);
            if (left) wagons.get(i).setDoorsOpen(!rev, open);
            if (right) wagons.get(i).setDoorsOpen(rev, open);
        }
    }

    public void playAnnouncerManual() {
        playAtHead(Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, holidayMode ? 1.5f : 1.1f);
        if (holidayMode) {
            broadcastToPassengers(Component.text("🎄 «С Новым Годом! Осторожно, двери закрываются! Следующая станция — " + destination + "»", NamedTextColor.GREEN));
        } else {
            broadcastToPassengers(Component.text("«Осторожно, двери закрываются! Следующая станция — " + destination + "»", NamedTextColor.GOLD));
        }
    }

    public void setHolidayMode(boolean enabled) {
        this.holidayMode = enabled;
        wagons.forEach(w -> {
            w.setHolidayDecor(enabled);
            w.updateSigns(routeNumber, enabled ? "★ С НОВЫМ ГОДОМ! ★" : destination, null);
        });
        playAtHead(Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
    }

    public void cycleHeadlights() {
        headlightMode = (headlightMode + 1) % 3;
        wagons.forEach(w -> w.setHeadlightMode(headlightMode));
    }

    public void toggleInteriorLights() {
        interiorLightsOn = !interiorLightsOn;
        wagons.forEach(w -> w.setInteriorLights(interiorLightsOn));
    }

    public void setController(ControllerPos pos) {
        this.controller = pos;
        playAtHead(Sound.BLOCK_LEVER_CLICK, 0.8f, 1.1f);
        updateDriverHud();
    }

    public void triggerEmergencyBrake() {
        controller = ControllerPos.EMERGENCY_BRAKE;
        playAtHead(Sound.BLOCK_FIRE_EXTINGUISH, 1.0f, 0.7f);
        broadcastToPassengers(Component.text("⚠ СОРВАН СТОП-КРАН! Экстренное торможение!", NamedTextColor.RED, TextDecoration.BOLD));
    }

    public void honkHorn() {
        playAtHead(Sound.ITEM_GOAT_HORN_SOUND_0, 1.5f, 0.75f);
        playAtHead(Sound.ITEM_GOAT_HORN_SOUND_2, 1.2f, 0.65f);
    }

    public boolean addFuel(double amount) {
        if (fuel >= MAX_FUEL) return false;
        fuel = Math.min(MAX_FUEL, fuel + amount);
        playAtHead(Sound.ITEM_FIRECHARGE_USE, 0.7f, 1.2f);
        updateDriverHud();
        return true;
    }

    public void updateSign(String route, String dest) {
        this.routeNumber = route;
        this.destination = dest;
        wagons.forEach(w -> w.updateSigns(route, holidayMode ? "★ С НОВЫМ ГОДОМ! ★" : dest, null));
    }

    private Location sampleHistoryAtDistance(double targetDist) {
        if (targetDist <= 0.01 || pathHistory.size() < 2) return pathHistory.getFirst().clone();
        double acc = 0.0;
        Location prev = pathHistory.getFirst();
        for (Location pt : pathHistory) {
            acc += prev.distance(pt);
            if (acc >= targetDist) return pt.clone();
            prev = pt;
        }
        return pathHistory.getLast().clone();
    }

    public MetroWagon.Seat findSeat(UUID id) {
        for (MetroWagon w : wagons) {
            var s = w.findSeatByInteraction(id);
            if (s != null) return s;
        }
        return null;
    }

    public Player getDriver() {
        for (MetroWagon w : wagons) { Player d = w.getDriver(); if (d != null) return d; }
        return null;
    }

    public ControllerPos getController() { return controller; }
    public int getSpeedKmh() { return (int) Math.round(speed * 72.0); }
    public int getFuelPercent() { return (int) Math.ceil(fuel); }
    public boolean isLeftDoorsOpen() { return leftDoorsOpen; }
    public boolean isRightDoorsOpen() { return rightDoorsOpen; }
    public boolean isInteriorLightsOn() { return interiorLightsOn; }
    public boolean isHolidayMode() { return holidayMode; }
    public String getHeadlightModeLabel() {
        return switch (headlightMode) { case 1 -> "Белые (1-4-1)"; case 2 -> "Красные"; default -> "ВЫКЛ"; };
    }

    private void notifyDriver(Component msg) { Player d = getDriver(); if (d != null) d.sendMessage(msg); }
    private void broadcastToPassengers(Component msg) {
        for (MetroWagon w : wagons) for (Player p : w.getAllPassengers()) p.sendMessage(msg);
    }
    private void playAtHead(Sound sound, float vol, float pitch) {
        if (wagons.isEmpty()) return;
        Location loc = wagons.getFirst().getCurrentLocation();
        if (loc.getWorld() != null) loc.getWorld().playSound(loc, sound, vol, pitch);
    }

    public void remove() {
        wagons.forEach(MetroWagon::remove);
        wagons.clear();
        pathHistory.clear();
    }
}
