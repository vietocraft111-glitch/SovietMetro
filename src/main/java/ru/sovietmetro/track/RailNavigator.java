package ru.sovietmetro.track;

import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

public class RailNavigator {

    public static boolean isRail(Block block) {
        return Tag.RAILS.isTagged(block.getType());
    }

    public static Location stepAlongRails(Location current, double distanceBlocks, boolean reverse) {
        World world = current.getWorld();
        if (world == null || Math.abs(distanceBlocks) < 0.0001) return current.clone();

        double rad = Math.toRadians(current.getYaw());
        Vector forward = new Vector(-Math.sin(rad), 0, Math.cos(rad)).normalize();
        if (reverse) forward.multiply(-1);

        Location candidate = current.clone().add(forward.clone().multiply(distanceBlocks));
        Block targetRail = findNearbyRail(candidate);
        if (targetRail != null) {
            return snapToRailCenter(candidate, targetRail, forward, reverse);
        }

        Vector leftDir = new Vector(forward.getZ(), 0, -forward.getX()).normalize();
        Vector rightDir = new Vector(-forward.getZ(), 0, forward.getX()).normalize();

        Block leftRail = findNearbyRail(current.clone().add(leftDir.clone().multiply(0.9)));
        if (leftRail != null) {
            return snapToRailCenter(current.clone().add(leftDir.clone().multiply(distanceBlocks)), leftRail, leftDir, reverse);
        }

        Block rightRail = findNearbyRail(current.clone().add(rightDir.clone().multiply(0.9)));
        if (rightRail != null) {
            return snapToRailCenter(current.clone().add(rightDir.clone().multiply(distanceBlocks)), rightRail, rightDir, reverse);
        }
        return null;
    }

    private static Block findNearbyRail(Location loc) {
        World world = loc.getWorld();
        for (int dy : new int[]{0, 1, -1}) {
            Block b = world.getBlockAt(loc.getBlockX(), loc.getBlockY() + dy, loc.getBlockZ());
            if (isRail(b)) return b;
        }
        return null;
    }

    private static Location snapToRailCenter(Location moved, Block railBlock, Vector moveDir, boolean reverse) {
        double nx = moved.getX() + (railBlock.getX() + 0.5 - moved.getX()) * 0.25;
        double nz = moved.getZ() + (railBlock.getZ() + 0.5 - moved.getZ()) * 0.25;
        double ny = moved.getY() + (railBlock.getY() - moved.getY()) * 0.35;

        Location result = new Location(moved.getWorld(), nx, ny, nz);
        Vector facing = reverse ? moveDir.clone().multiply(-1) : moveDir;
        float targetYaw = (float) Math.toDegrees(Math.atan2(-facing.getX(), facing.getZ()));
        float delta = targetYaw - moved.getYaw();
        while (delta > 180f) delta -= 360f;
        while (delta < -180f) delta += 360f;
        result.setYaw(moved.getYaw() + delta * 0.22f);
        result.setPitch(0f);
        return result;
    }
}
