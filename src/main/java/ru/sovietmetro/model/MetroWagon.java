package ru.sovietmetro.model;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public class MetroWagon {

    // Масштаб x8, т.к. JSON-модель сжата в 1/8 для соответствия лимиту [-16, 32]
    private static final float MODEL_SCALE = 8.0f;
    // Смещение створки двери при открытии (в блоках)
    private static final float DOOR_OPEN_OFFSET = 0.58f;

    private final boolean headCar;
    private final ItemDisplay bodyDisplay;
    private final ItemDisplay leftDoorsFront;
    private final ItemDisplay leftDoorsBack;
    private final ItemDisplay rightDoorsFront;
    private final ItemDisplay rightDoorsBack;

    // Динамические таблички (TextDisplay)
    private TextDisplay destinationSign;
    private TextDisplay routeNumberSign;
    private TextDisplay wagonNumberSign;

    public MetroWagon(Location origin, boolean headCar, String routeNumber, String destination, String wagonNumber) {
        this.headCar = headCar;
        World world = origin.getWorld();

        String bodyModel = headCar ? "head_81_717_body" : "middle_81_714_body";
        this.bodyDisplay = spawnModelPart(world, origin, bodyModel);
        this.leftDoorsFront = spawnModelPart(world, origin, "doors_left_front");
        this.leftDoorsBack = spawnModelPart(world, origin, "doors_left_back");
        this.rightDoorsFront = spawnModelPart(world, origin, "doors_right_front");
        this.rightDoorsBack = spawnModelPart(world, origin, "doors_right_back");

        if (headCar) {
            spawnHeadDisplays(world, origin, routeNumber, destination, wagonNumber);
        }
    }

    private ItemDisplay spawnModelPart(World world, Location loc, String modelId) {
        return world.spawn(loc, ItemDisplay.class, display -> {
            ItemStack stack = new ItemStack(Material.PAPER);
            ItemMeta meta = stack.getItemMeta();
            // В Paper 26.1.2 / MC 1.21.4+ используется компонент item_model
            meta.setItemModel(new NamespacedKey("sovietmetro", modelId));
            stack.setItemMeta(meta);

            display.setItemStack(stack);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            display.setViewRange(3.0f);
        });
    }

    private void spawnHeadDisplays(World world, Location base, String routeNumber, String destination, String wagonNumber) {
        // 1. Маршрутоуказатель (например, "АЛМА-АТИНСКАЯ")
        Location destLoc = relativeOffset(base, 0.0, 2.74, -9.02);
        destLoc.setYaw(base.getYaw() + 180f);
        this.destinationSign = world.spawn(destLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(230, 236, 232, 216));
            td.setShadowed(false);
            td.setBrightness(new Display.Brightness(15, 15));
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(),
                    new Vector3f(0.45f, 0.45f, 0.45f),
                    new AxisAngle4f()
            ));
        });

        // 2. Номер маршрута в правом стекле кабины (например, "17")
        Location routeLoc = relativeOffset(base, 0.88, 1.85, -9.02);
        routeLoc.setYaw(base.getYaw() + 180f);
        this.routeNumberSign = world.spawn(routeLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(210, 24, 28, 34));
            td.setBrightness(new Display.Brightness(15, 15));
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(),
                    new Vector3f(0.55f, 0.55f, 0.55f),
                    new AxisAngle4f()
            ));
        });

        // 3. Бортовой номер на сцепке (например, "01 32")
        Location numLoc = relativeOffset(base, 0.0, 0.36, -9.42);
        numLoc.setYaw(base.getYaw() + 180f);
        this.wagonNumberSign = world.spawn(numLoc, TextDisplay.class, td -> {
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(),
                    new Vector3f(0.4f, 0.4f, 0.4f),
                    new AxisAngle4f()
            ));
        });

        updateSigns(routeNumber, destination, wagonNumber);
    }

    public void updateSigns(String routeNumber, String destination, String wagonNumber) {
        if (!headCar) return;
        if (destinationSign != null) {
            destinationSign.text(Component.text(destination.toUpperCase(), NamedTextColor.BLACK, TextDecoration.BOLD));
        }
        if (routeNumberSign != null) {
            routeNumberSign.text(Component.text(routeNumber, NamedTextColor.WHITE, TextDecoration.BOLD));
        }
        if (wagonNumberSign != null && wagonNumber != null) {
            wagonNumberSign.text(Component.text(wagonNumber, NamedTextColor.GRAY));
        }
    }

    /**
     * Плавная анимация открытия/закрытия дверей с помощью встроенной интерполяции Display-сущностей.
     */
    public void setDoorsOpen(boolean leftSide, boolean open) {
        float shift = open ? DOOR_OPEN_OFFSET : 0.0f;
        ItemDisplay frontLeaf = leftSide ? leftDoorsFront : rightDoorsFront;
        ItemDisplay backLeaf = leftSide ? leftDoorsBack : rightDoorsBack;

        animateDoorLeaf(frontLeaf, -shift);
        animateDoorLeaf(backLeaf, shift);
    }

    private void animateDoorLeaf(ItemDisplay display, float zOffset) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(16); // ~0.8 секунды плавного хода пневматики
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, zOffset),
                new AxisAngle4f(0f, 0f, 1f, 0f),
                new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE),
                new AxisAngle4f(0f, 0f, 1f, 0f)
        ));
    }

    private Location relativeOffset(Location base, double localX, double localY, double localZ) {
        double rad = Math.toRadians(base.getYaw());
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double dx = localX * cos - localZ * sin;
        double dz = localX * sin + localZ * cos;
        return base.clone().add(dx, localY, dz);
    }

    public void remove() {
        bodyDisplay.remove();
        leftDoorsFront.remove();
        leftDoorsBack.remove();
        rightDoorsFront.remove();
        rightDoorsBack.remove();
        if (destinationSign != null) destinationSign.remove();
        if (routeNumberSign != null) routeNumberSign.remove();
        if (wagonNumberSign != null) wagonNumberSign.remove();
    }
}
