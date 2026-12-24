package ru.sovietmetro.model;

import io.papermc.paper.entity.TeleportFlag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MetroWagon {

    private static final float MODEL_SCALE = 8.0f;
    private static final float DOOR_OPEN_OFFSET = 0.58f;

    private final boolean headCar;
    private final ItemDisplay bodyDisplay;
    private final ItemDisplay lampsDisplay;
    private final ItemDisplay leftDoorsFront;
    private final ItemDisplay leftDoorsBack;
    private final ItemDisplay rightDoorsFront;
    private final ItemDisplay rightDoorsBack;
    private ItemDisplay headlightsDisplay;
    private ItemDisplay holidayDisplay;

    private TextDisplay destinationSign;
    private TextDisplay routeNumberSign;
    private TextDisplay wagonNumberSign;

    private final WagonCollider collider;

    public static class Seat {
        public final double localX, localY, localZ;
        public final boolean isDriverSeat;
        public final TextDisplay mountAnchor;
        public final Interaction clickBox;

        public Seat(double x, double y, double z, boolean driver, TextDisplay mount, Interaction box) {
            this.localX = x; this.localY = y; this.localZ = z;
            this.isDriverSeat = driver; this.mountAnchor = mount; this.clickBox = box;
        }
    }

    private final List<Seat> seats = new ArrayList<>();
    private Location currentLocation;

    public MetroWagon(Location origin, boolean headCar, String routeNumber, String destination, String wagonNumber) {
        this.headCar = headCar;
        this.currentLocation = origin.clone();
        World world = origin.getWorld();

        this.bodyDisplay = spawnModelPart(world, origin, headCar ? "head_81_717_body" : "middle_81_714_body");
        this.lampsDisplay = spawnModelPart(world, origin, "lamps_on");
        this.lampsDisplay.setBrightness(new Display.Brightness(15, 15));
        this.leftDoorsFront = spawnModelPart(world, origin, "doors_left_front");
        this.leftDoorsBack = spawnModelPart(world, origin, "doors_left_back");
        this.rightDoorsFront = spawnModelPart(world, origin, "doors_right_front");
        this.rightDoorsBack = spawnModelPart(world, origin, "doors_right_back");

        if (headCar) {
            this.headlightsDisplay = spawnModelPart(world, origin, "headlights_on");
            this.headlightsDisplay.setBrightness(new Display.Brightness(15, 15));
            spawnHeadDisplays(world, origin, routeNumber, destination, wagonNumber);
            spawnSeat(world, origin, 0.0, 1.05, -7.6, true);
        }

        double[] seatZs = {-4.0, 0.0, 4.0, 7.2};
        for (double sz : seatZs) {
            spawnSeat(world, origin, -1.15, 0.95, sz, false);
            spawnSeat(world, origin, 1.15, 0.95, sz, false);
        }

        // Твёрдая коллизия стен и закрытых дверей
        this.collider = new WagonCollider(origin);
    }

    private void spawnSeat(World world, Location base, double lx, double ly, double lz, boolean driver) {
        Location seatLoc = relativeOffset(base, lx, ly, lz);
        TextDisplay anchor = world.spawn(seatLoc, TextDisplay.class, td -> {
            td.text(Component.empty());
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.setTeleportDuration(2);
        });
        Interaction box = world.spawn(seatLoc.clone().subtract(0, 0.3, 0), Interaction.class, inter -> {
            inter.setInteractionWidth(driver ? 1.1f : 0.9f);
            inter.setInteractionHeight(1.2f);
            inter.setResponsive(true);
        });
        seats.add(new Seat(lx, ly, lz, driver, anchor, box));
    }

    private ItemDisplay spawnModelPart(World world, Location loc, String modelId) {
        return world.spawn(loc, ItemDisplay.class, display -> {
            applyModel(display, modelId);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTeleportDuration(2);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                    new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE), new AxisAngle4f()
            ));
            display.setViewRange(3.5f);
        });
    }

    private void applyModel(ItemDisplay display, String modelId) {
        if (modelId == null) {
            display.setItemStack(new ItemStack(Material.AIR));
            return;
        }
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(new NamespacedKey("sovietmetro", modelId));
        stack.setItemMeta(meta);
        display.setItemStack(stack);
    }

    public void setInteriorLights(boolean on) {
        applyModel(lampsDisplay, on ? "lamps_on" : "lamps_off");
        lampsDisplay.setBrightness(on ? new Display.Brightness(15, 15) : null);
    }

    public void setHeadlightMode(int mode) {
        if (!headCar || headlightsDisplay == null) return;
        // 0 = OFF, 1 = White 1-4-1, 2 = Red tail lights
        switch (mode) {
            case 1 -> { applyModel(headlightsDisplay, "headlights_on"); headlightsDisplay.setBrightness(new Display.Brightness(15, 15)); }
            case 2 -> { applyModel(headlightsDisplay, "headlights_red"); headlightsDisplay.setBrightness(new Display.Brightness(15, 15)); }
            default -> applyModel(headlightsDisplay, null);
        }
    }

    public void setHolidayDecor(boolean enabled) {
        if (enabled && holidayDisplay == null) {
            holidayDisplay = spawnModelPart(currentLocation.getWorld(), currentLocation,
                    headCar ? "holiday_decor_head" : "holiday_decor_mid");
            holidayDisplay.setBrightness(new Display.Brightness(15, 15));
        } else if (!enabled && holidayDisplay != null) {
            holidayDisplay.remove();
            holidayDisplay = null;
        }
    }

    private void spawnHeadDisplays(World world, Location base, String routeNumber, String destination, String wagonNumber) {
        Location destLoc = relativeOffset(base, 0.0, 2.74, -9.02);
        destLoc.setYaw(base.getYaw() + 180f);
        this.destinationSign = world.spawn(destLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(230, 236, 232, 216));
            td.setShadowed(false);
            td.setTeleportDuration(2);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.45f, 0.45f, 0.45f), new AxisAngle4f()));
        });

        Location routeLoc = relativeOffset(base, 0.88, 1.85, -9.02);
        routeLoc.setYaw(base.getYaw() + 180f);
        this.routeNumberSign = world.spawn(routeLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(210, 24, 28, 34));
            td.setTeleportDuration(2);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
        });

        Location numLoc = relativeOffset(base, 0.0, 0.36, -9.42);
        numLoc.setYaw(base.getYaw() + 180f);
        this.wagonNumberSign = world.spawn(numLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.setTeleportDuration(2);
            td.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.4f, 0.4f, 0.4f), new AxisAngle4f()));
        });

        updateSigns(routeNumber, destination, wagonNumber);
    }

    public void teleportTo(Location newLoc) {
        this.currentLocation = newLoc.clone();
        bodyDisplay.teleport(newLoc);
        lampsDisplay.teleport(newLoc);
        leftDoorsFront.teleport(newLoc);
        leftDoorsBack.teleport(newLoc);
        rightDoorsFront.teleport(newLoc);
        rightDoorsBack.teleport(newLoc);
        if (headlightsDisplay != null) headlightsDisplay.teleport(newLoc);
        if (holidayDisplay != null) holidayDisplay.teleport(newLoc);

        if (headCar) {
            if (destinationSign != null) {
                Location l = relativeOffset(newLoc, 0.0, 2.74, -9.02); l.setYaw(newLoc.getYaw() + 180f);
                destinationSign.teleport(l);
            }
            if (routeNumberSign != null) {
                Location l = relativeOffset(newLoc, 0.88, 1.85, -9.02); l.setYaw(newLoc.getYaw() + 180f);
                routeNumberSign.teleport(l);
            }
            if (wagonNumberSign != null) {
                Location l = relativeOffset(newLoc, 0.0, 0.36, -9.42); l.setYaw(newLoc.getYaw() + 180f);
                wagonNumberSign.teleport(l);
            }
        }

        for (Seat seat : seats) {
            Location sLoc = relativeOffset(newLoc, seat.localX, seat.localY, seat.localZ);
            seat.mountAnchor.teleport(sLoc, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            seat.clickBox.teleport(sLoc.clone().subtract(0, 0.3, 0));
        }

        // Синхронизируем твёрдые коллайдеры
        collider.syncPositions(newLoc);
    }

    public void setDoorsOpen(boolean leftSide, boolean open) {
        float shift = open ? DOOR_OPEN_OFFSET : 0.0f;
        ItemDisplay frontLeaf = leftSide ? leftDoorsFront : rightDoorsFront;
        ItemDisplay backLeaf = leftSide ? leftDoorsBack : rightDoorsBack;
        animateDoorLeaf(frontLeaf, -shift);
        animateDoorLeaf(backLeaf, shift);
        collider.setDoorsOpen(leftSide, open);
    }

    private void animateDoorLeaf(ItemDisplay display, float zOffset) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(16);
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, zOffset), new AxisAngle4f(),
                new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE), new AxisAngle4f()
        ));
    }

    public void updateSigns(String routeNumber, String destination, String wagonNumber) {
        if (!headCar) return;
        if (destinationSign != null && destination != null) {
            destinationSign.text(Component.text(destination.toUpperCase(), NamedTextColor.BLACK, TextDecoration.BOLD));
        }
        if (routeNumberSign != null && routeNumber != null) {
            routeNumberSign.text(Component.text(routeNumber, NamedTextColor.WHITE, TextDecoration.BOLD));
        }
        if (wagonNumberSign != null && wagonNumber != null) {
            wagonNumberSign.text(Component.text(wagonNumber, NamedTextColor.GRAY));
        }
    }

    public Seat findSeatByInteraction(UUID interactionUuid) {
        for (Seat seat : seats) if (seat.clickBox.getUniqueId().equals(interactionUuid)) return seat;
        return null;
    }

    public Player getDriver() {
        for (Seat seat : seats) {
            if (seat.isDriverSeat && !seat.mountAnchor.getPassengers().isEmpty()
                    && seat.mountAnchor.getPassengers().getFirst() instanceof Player p) return p;
        }
        return null;
    }

    public List<Player> getAllPassengers() {
        List<Player> list = new ArrayList<>();
        for (Seat seat : seats) {
            for (var e : seat.mountAnchor.getPassengers()) if (e instanceof Player p) list.add(p);
        }
        return list;
    }

    public Location getCurrentLocation() { return currentLocation; }

    private Location relativeOffset(Location base, double localX, double localY, double localZ) {
        double rad = Math.toRadians(base.getYaw());
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return base.clone().add(localX * cos - localZ * sin, localY, localX * sin + localZ * cos);
    }

    public void remove() {
        bodyDisplay.remove();
        lampsDisplay.remove();
        leftDoorsFront.remove();
        leftDoorsBack.remove();
        rightDoorsFront.remove();
        rightDoorsBack.remove();
        if (headlightsDisplay != null) headlightsDisplay.remove();
        if (holidayDisplay != null) holidayDisplay.remove();
        if (destinationSign != null) destinationSign.remove();
        if (routeNumberSign != null) routeNumberSign.remove();
        if (wagonNumberSign != null) wagonNumberSign.remove();
        for (Seat seat : seats) {
            seat.mountAnchor.eject();
            seat.mountAnchor.remove();
            seat.clickBox.remove();
        }
        seats.clear();
        collider.remove();
    }
}
