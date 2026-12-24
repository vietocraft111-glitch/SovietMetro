package ru.sovietmetro;

import org.bukkit.plugin.java.JavaPlugin;
import ru.sovietmetro.command.MetroCommand;
import ru.sovietmetro.model.MetroTrain;

import java.util.ArrayList;
import java.util.List;

public final class SovietMetroPlugin extends JavaPlugin {

    private final List<MetroTrain> activeTrains = new ArrayList<>();

    @Override
    public void onEnable() {
        getLifecycleManager().registerEventHandler(
                io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents.COMMANDS,
                event -> MetroCommand.register(event.registrar(), this)
        );
        getLogger().info("SovietMetro (81-717 Номерной) запущен!");
    }

    @Override
    public void onDisable() {
        activeTrains.forEach(MetroTrain::remove);
        activeTrains.clear();
    }

    public List<MetroTrain> getActiveTrains() {
        return activeTrains;
    }
}
