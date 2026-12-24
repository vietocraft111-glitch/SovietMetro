package ru.sovietmetro.model;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Shulker;

import java.util.ArrayList;
import java.util.List;

/**
 * Твёрдая физическая коллизия вагона (чтобы игроки НЕ могли проходить сквозь стенки, крышу и закрытые двери).
 * Использует невидимых неподвижных Shulker-сущностей (единственные сущности в ванильном Minecraft
 * с полноценной твёрдой блочной коллизией). При открытии дверей дверные коллайдеры убираются!
 */
public class WagonCollider {

    private static class HitboxPart {
        final double lx, ly, lz;
        final boolean isLeftDoor;
        final boolean isRightDoor;
        Shulker shulker;

        HitboxPart(double x, double y, double z, boolean leftDoor, boolean rightDoor) {
            this.lx = x;
            this.ly = y;
            this.lz = z;
            this.isLeftDoor = leftDoor;
            this.isRightDoor = rightDoor;
        }
    }

    private final List<HitboxPart> parts = new ArrayList<>();
    private boolean leftDoorsOpen = false;
    private boolean rightDoorsOpen = false;
    private Location lastBase;

    public WagonCollider(Location origin) {
        this.lastBase = origin.clone();

        // Боковые стены (простенки между дверями) + торцы
        double[] wallZs = {-8.2, -7.2, -4.5, -3.5, -0.5, 0.5, 3.5, 4.5, 7.5, 8.5};
        for (double wz : wallZs) {
            parts.add(new HitboxPart(-1.55, 1.2, wz, false, false));
            parts.add(new HitboxPart(-1.55, 2.2, wz, false, false));
            parts.add(new HitboxPart(1.55, 1.2, wz, false, false));
            parts.add(new HitboxPart(1.55, 2.2, wz, false, false));
        }

        // Передний и задний торцы
        for (double fx : new double[]{-0.8, 0.0, 0.8}) {
            parts.add(new HitboxPart(fx, 1.2, -8.8, false, false));
            parts.add(new HitboxPart(fx, 2.2, -8.8, false, false));
            parts.add(new HitboxPart(fx, 1.2, 8.8, false, false));
            parts.add(new HitboxPart(fx, 2.2, 8.8, false, false));
        }

        // Дверные проёмы (4 двери на сторону) — активны только когда двери ЗАКРЫТЫ
        double[] doorZs = {-6.0, -2.0, 2.0, 6.0};
        for (double dz : doorZs) {
            parts.add(new HitboxPart(-1.55, 1.2, dz, true, false));
            parts.add(new HitboxPart(1.55, 1.2, dz, false, true));
        }

        syncPositions(origin);
    }

    public void setDoorsOpen(boolean leftSide, boolean open) {
        if (leftSide) this.leftDoorsOpen = open;
        else this.rightDoorsOpen = open;
        syncPositions(lastBase);
    }

    public void syncPositions(Location base) {
        this.lastBase = base.clone();
        World world = base.getWorld();
        if (world == null) return;

        for (HitboxPart part : parts) {
            boolean shouldExist = !(part.isLeftDoor && leftDoorsOpen) && !(part.isRightDoor && rightDoorsOpen);

            if (!shouldExist) {
                if (part.shulker != null) {
                    part.shulker.remove();
                    part.shulker = null;
                }
                continue;
            }

            Location target = relativeOffset(base, part.lx, part.ly, part.lz);
            if (part.shulker == null || !part.shulker.isValid()) {
                part.shulker = world.spawn(target, Shulker.class, s -> {
                    s.setAI(false);
                    s.setInvisible(true);
                    s.setSilent(true);
                    s.setInvulnerable(true);
                    s.setGravity(false);
                    s.setPeek(0.0f);
                    s.setPersistent(false);
                });
            } else {
                part.shulker.teleport(target);
            }
        }
    }

    private Location relativeOffset(Location base, double localX, double localY, double localZ) {
        double rad = Math.toRadians(base.getYaw());
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return base.clone().add(localX * cos - localZ * sin, localY, localX * sin + localZ * cos);
    }

    public void remove() {
        for (HitboxPart part : parts) {
            if (part.shulker != null) {
                part.shulker.remove();
                part.shulker = null;
            }
        }
        parts.clear();
    }
}
