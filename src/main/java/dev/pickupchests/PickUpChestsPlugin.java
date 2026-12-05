package dev.pickupchests;

import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.util.Config;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;

public final class PickUpChestsPlugin extends JavaPlugin {
    private final Config<ContainerRules> containerRules;

    public PickUpChestsPlugin(JavaPluginInit init) {
        super(init);
        containerRules = withConfig("ContainerSupport", ContainerRules.CODEC);
    }

    @Override
    protected void setup() {
        ContainerRules.use(containerRules.get());
        // Best effort: writes ContainerSupport.json with current values so server owners can find and edit it.
        containerRules.save();
        ChestPickupSettings.register(getEntityStoreRegistry());
        getEntityStoreRegistry().registerSystem(new ChestPickupSystem());
        getEntityStoreRegistry().registerSystem(new ChestPickupHintSystem());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem.InteractivePickupGuard());
        getEntityStoreRegistry().registerSystem(new ChestCarrySystem.DropGuard());
        getCommandRegistry().registerCommand(new ChestPickupSettingsCommand());
        getEventRegistry().registerGlobal(PlayerReadyEvent.class, FilledChestItems::onPlayerReady);
    }

    @Override
    protected void start() {
        ChestCarrySystem.registerItems();
        FilledChestItems.register();
        ChestPickupInput.register();
        ChestCarrySystem.registerPreviews();
    }
}
