package ru.sovietmetro;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import ru.sovietmetro.command.MetroCommand;
import ru.sovietmetro.gui.CabControlPanelGUI;
import ru.sovietmetro.infra.TrackInfrastructureManager;
import ru.sovietmetro.listener.MetroInteractListener;
import ru.sovietmetro.model.MetroTrain;

import java.util.ArrayList;
import java.util.List;

public final class SovietMetroPlugin extends JavaPlugin {

    private final List<MetroTrain> activeTrains = new ArrayList<>();
    private TrackInfrastructureManager infraManager;
    private CabControlPanelGUI controlPanelGUI;

    @Override
    public void onEnable() {
        this.infraManager = new TrackInfrastructureManager(this);
        this.controlPanelGUI = new CabControlPanelGUI(this);

        getLifecycleManager().registerEventHandler(
                io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents.COMMANDS,
                event -> MetroCommand.register(event.registrar(), this)
        );

        Bukkit.getPluginManager().registerEvents(new MetroInteractListener(this), this);
        Bukkit.getPluginManager().registerEvents(this.controlPanelGUI, this);

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (MetroTrain train : activeTrains) {
                train.tick(infraManager);
            }
            infraManager.tick();
        }, 1L, 1L);

        getLogger().info("SovietMetro v3.0 (81-717 Новогодний + Пульт GUI + Коллизия) запущен!");
    }

    @Override
    public void onDisable() {
        activeTrains.forEach(MetroTrain::remove);
        activeTrains.clear();
        infraManager.removeAll();
    }

    public List<MetroTrain> getActiveTrains() { return activeTrains; }
    public TrackInfrastructureManager getInfraManager() { return infraManager; }
    public CabControlPanelGUI getControlPanelGUI() { return controlPanelGUI; }
}
