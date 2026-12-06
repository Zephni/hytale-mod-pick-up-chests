package dev.pickupchests;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.ComponentRegistryProxy;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

final class ChestPickupSettings implements Component<EntityStore> {
    static final BuilderCodec<ChestPickupSettings> CODEC = BuilderCodec
            .builder(ChestPickupSettings.class, ChestPickupSettings::new)
            .append(new KeyedCodec<>("CarryInHands", Codec.BOOLEAN),
                    (settings, value) -> settings.carryInHands = value, settings -> settings.carryInHands).add()
            .append(new KeyedCodec<>("SecondaryAction", Codec.BOOLEAN),
                    (settings, value) -> settings.secondaryAction = value, settings -> settings.secondaryAction).add()
            .append(new KeyedCodec<>("VanillaChests", Codec.BOOLEAN),
                    (settings, value) -> settings.vanillaChests = value, settings -> settings.vanillaChests).add()
            .append(new KeyedCodec<>("VanillaStorage", Codec.BOOLEAN),
                    (settings, value) -> settings.vanillaStorage = value, settings -> settings.vanillaStorage).add()
            .append(new KeyedCodec<>("ModStorage", Codec.BOOLEAN),
                    (settings, value) -> settings.modStorage = value, settings -> settings.modStorage).add()
            .append(new KeyedCodec<>("VanillaStations", Codec.BOOLEAN),
                    (settings, value) -> settings.vanillaStations = value, settings -> settings.vanillaStations).add()
            .append(new KeyedCodec<>("ModStations", Codec.BOOLEAN),
                    (settings, value) -> settings.modStations = value, settings -> settings.modStations).add()
            .build();
    private static final ChestPickupSettings DEFAULT = new ChestPickupSettings();
    private static ComponentType<EntityStore, ChestPickupSettings> componentType;
    private boolean carryInHands = true;
    private boolean secondaryAction;
    private boolean vanillaChests = true;
    private boolean vanillaStorage = true;
    private boolean modStorage = true;
    private boolean vanillaStations = true;
    private boolean modStations = true;

    ChestPickupSettings() {
    }

    ChestPickupSettings(boolean carryInHands, boolean secondaryAction) {
        this.carryInHands = carryInHands;
        this.secondaryAction = secondaryAction;
    }

    static void register(ComponentRegistryProxy<EntityStore> registry) {
        componentType = registry.registerComponent(ChestPickupSettings.class, "PickUpChestsSettings", CODEC);
    }

    static ComponentType<EntityStore, ChestPickupSettings> getComponentType() {
        return componentType;
    }

    static ChestPickupSettings get(ComponentAccessor<EntityStore> accessor, Ref<EntityStore> ref) {
        var settings = accessor.getComponent(ref, componentType);
        return settings == null ? DEFAULT : settings;
    }

    boolean carryInHands() {
        return carryInHands;
    }

    boolean secondaryAction() {
        return secondaryAction;
    }

    /** Returns the player's preference, independently of server restrictions. */
    boolean enabled(PickupKind kind) {
        return switch (kind) {
            case VANILLA_CHEST -> vanillaChests;
            case VANILLA_STORAGE -> vanillaStorage;
            case MOD_STORAGE -> modStorage;
            case VANILLA_STATION -> vanillaStations;
            case MOD_STATION -> modStations;
        };
    }

    /** Returns a copy with one personal pickup type toggled. */
    ChestPickupSettings toggle(PickupKind kind) {
        var next = clone();
        switch (kind) {
            case VANILLA_CHEST -> next.vanillaChests = !vanillaChests;
            case VANILLA_STORAGE -> next.vanillaStorage = !vanillaStorage;
            case MOD_STORAGE -> next.modStorage = !modStorage;
            case VANILLA_STATION -> next.vanillaStations = !vanillaStations;
            case MOD_STATION -> next.modStations = !modStations;
        }
        return next;
    }

    /** Returns a copy with the selected pickup controls. */
    ChestPickupSettings withControls(boolean carry, boolean secondary) {
        var next = clone();
        next.carryInHands = carry;
        next.secondaryAction = secondary;
        return next;
    }

    InteractionType interactionType() {
        return secondaryAction ? InteractionType.Secondary : InteractionType.Use;
    }

    String bindingKey() {
        return secondaryAction ? "SecondaryItemAction" : "BlockInteractAction";
    }

    @Override
    public ChestPickupSettings clone() {
        var copy = new ChestPickupSettings(carryInHands, secondaryAction);
        copy.vanillaChests = vanillaChests;
        copy.vanillaStorage = vanillaStorage;
        copy.modStorage = modStorage;
        copy.vanillaStations = vanillaStations;
        copy.modStations = modStations;
        return copy;
    }
}
