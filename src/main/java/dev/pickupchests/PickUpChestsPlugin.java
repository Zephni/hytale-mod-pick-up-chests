package dev.pickupchests;

import com.hypixel.hytale.common.plugin.PluginIdentifier;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import com.hypixel.hytale.server.core.plugin.PluginState;
import com.hypixel.hytale.server.core.permissions.PermissionsModule;
import com.hypixel.hytale.server.core.util.Config;
import java.nio.file.Files;
import java.nio.file.Path;

/** Pick Up Chests &amp; Stuff: chests, barrels, other storage and workstations, each switchable. */
public final class PickUpChestsPlugin extends JavaPlugin {
    /** The separate Pick Up Stations mod. When it is installed, stations are left to it. */
    static final PluginIdentifier STATIONS_MOD = new PluginIdentifier("MugHeadStudios", "PickUpStations");

    private final Config<PickupRules> settings;

    public PickUpChestsPlugin(JavaPluginInit init) {
        super(init);
        settings = withConfig("PickUpSettings", PickupRules.CODEC);
    }

    @Override
    protected void setup() {
        var rules = settings.get();
        if (rules == null) {
            rules = new PickupRules();
        }
        if (rules.settingsVersion() < PickupRules.SETTINGS_VERSION) {
            migrateLegacySettings(rules);
            rules.markMigrated();
        }
        settings.save().join();
        PickupRules.use(rules.copy());
        PickupRules.setStationsDelegated(isStationsModInstalled());
        PermissionsModule.registerPermission(ChestPickupSettingsCommand.SERVER_SETTINGS_PERMISSION);

        ChestPickupSettings.register(getEntityStoreRegistry());
        getEntityStoreRegistry().registerSystem(new ChestPickupSystem());
        getEntityStoreRegistry().registerSystem(new ChestPickupHintSystem());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem.InteractivePickupGuard());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem.DropGuard());
        getCommandRegistry().registerCommand(new ChestPickupSettingsCommand(this));
        getEventRegistry().registerGlobal(PlayerReadyEvent.class, FilledChestItems::onPlayerReady);
    }

    /** Saves and applies one server-wide switch without losing concurrent changes. */
    synchronized void toggleServerSetting(PickupKind kind) {
        var previous = PickupRules.current();
        var next = previous.toggle(kind);
        var saved = settings.get();
        saved.copyFrom(next);
        try {
            settings.save().join();
        } catch (RuntimeException error) {
            saved.copyFrom(previous);
            throw error;
        }
        PickupRules.use(next);
        getLogger().atInfo().log("Pick Up Chests & Stuff settings: " + next.describe());
    }

    @Override
    protected void start() {
        PickupRules.setStationsDelegated(isStationsModInstalled());
        if (PickupRules.stationsDelegated()) {
            getLogger().atWarning().log("The separate Pick Up Stations mod is installed, so Pick Up Chests & Stuff "
                    + "will not pick up workstations; Pick Up Stations handles them. Remove Pick Up Stations to "
                    + "use the station toggles in PickUpSettings.json instead.");
        }
        // Must run before any item/block variants are registered below.
        getLogger().atInfo().log("Pick Up Chests & Stuff: " + PickupRules.captureOrigins());
        getLogger().atInfo().log("Pick Up Chests & Stuff settings: " + PickupRules.current().describe());
        ChestCarrySystem.registerItems();
        FilledChestItems.register();
        ChestPickupInput.register();
        ChestCarrySystem.registerPreviews();
    }

    private boolean isStationsModInstalled() {
        try {
            var plugin = PluginManager.get().getPlugin(STATIONS_MOD);
            if (plugin == null || plugin == this) {
                return false;
            }
            var state = plugin.getState();
            return state != PluginState.DISABLED && state != PluginState.FAILED && state != PluginState.SHUTDOWN;
        } catch (RuntimeException error) {
            getLogger().atWarning().log("Could not check for the Pick Up Stations mod: " + error);
            return false;
        }
    }

    /** One-time import of the 1.1.0 ContainerSupport.json and Pick Up Stations' StationSupport.json. */
    private void migrateLegacySettings(PickupRules rules) {
        var dataDirectory = getDataDirectory();
        var container = readLegacy(dataDirectory, "ContainerSupport", LegacySettings.ContainerSupport.CODEC);
        if (container != null) {
            rules.applyLegacyContainerSupport(container);
            getLogger().atInfo().log("Imported ContainerSupport.json into PickUpSettings.json");
        }
        var name = dataDirectory.getFileName() == null ? "" : dataDirectory.getFileName().toString();
        if (name.contains("PickUpChests")) {
            var stationsDirectory = dataDirectory.resolveSibling(name.replace("PickUpChests", "PickUpStations"));
            var station = readLegacy(stationsDirectory, "StationSupport", LegacySettings.StationSupport.CODEC);
            if (station != null) {
                rules.applyLegacyStationSupport(station);
                getLogger().atInfo().log("Imported Pick Up Stations' StationSupport.json into PickUpSettings.json");
            }
        }
    }

    private <T> T readLegacy(Path directory, String name,
                             com.hypixel.hytale.codec.builder.BuilderCodec<T> codec) {
        try {
            if (directory == null || !Files.isRegularFile(directory.resolve(name + ".json"))) {
                return null;
            }
            return new Config<>(directory, name, codec).load().join();
        } catch (RuntimeException error) {
            getLogger().atWarning().log("Could not read legacy " + name + ".json: " + error);
            return null;
        }
    }
}
