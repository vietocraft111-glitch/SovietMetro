package ru.sovietmetro.model;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

public class MetroTrain {

    // Расстояние между центрами сцепленных вагонов (18 блоков вагон + 1.2 блока сцепка)
    private static final double WAGON_SPACING = 19.2;

    private final List<MetroWagon> wagons = new ArrayList<>();

    public MetroTrain(Location startLocation, int wagonCount, String routeNumber, String destination) {
        int count = Math.max(1, Math.min(wagonCount, 8));
        double yawRad = Math.toRadians(startLocation.getYaw());
        double dirX = -Math.sin(yawRad);
        double dirZ = Math.cos(yawRad);

        for (int i = 0; i < count; i++) {
            boolean isFrontHead = (i == 0);
            boolean isRearHead = (i == count - 1 && count > 1);

            Location wagonLoc = startLocation.clone().subtract(dirX * (i * WAGON_SPACING), 0, dirZ * (i * WAGON_SPACING));
            if (isRearHead) {
                // Хвостовой вагон развёрнут кабиной назад
                wagonLoc.setYaw(startLocation.getYaw() + 180f);
            }

            String boardNum = String.format("01 %02d", 32 + i);
            wagons.add(new MetroWagon(wagonLoc, isFrontHead || isRearHead, routeNumber, destination, boardNum));
        }
    }

    public void setDoors(String side, boolean open) {
        for (int i = 0; i < wagons.size(); i++) {
            MetroWagon wagon = wagons.get(i);
            boolean isRearReversed = (i == wagons.size() - 1 && wagons.size() > 1);
            boolean left = side.equalsIgnoreCase("left") || side.equalsIgnoreCase("both");
            boolean right = side.equalsIgnoreCase("right") || side.equalsIgnoreCase("both");

            if (left) wagon.setDoorsOpen(!isRearReversed, open);
            if (right) wagon.setDoorsOpen(isRearReversed, open);
        }
    }

    public void updateSign(String routeNumber, String destination) {
        for (MetroWagon wagon : wagons) {
            wagon.updateSigns(routeNumber, destination, null);
        }
    }

    public void remove() {
        wagons.forEach(MetroWagon::remove);
        wagons.clear();
    }
}
