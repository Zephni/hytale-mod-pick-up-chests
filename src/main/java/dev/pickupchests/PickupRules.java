package dev.pickupchests;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.server.core.asset.AssetModule;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import java.util.HashSet;
import java.util.Set;

/**
 * Server rules for what can be picked up, read from {@code PickUpSettings.json} in the plugin data folder.
 *
 * <p>A block is classified as one {@link PickupKind}:
 * <ul>
 *   <li>declares {@link BenchBlock}: a station (vanilla or modded);</li>
 *   <li>declares {@link ItemContainerBlock} and matches the original chest names: a vanilla chest;</li>
 *   <li>other {@link ItemContainerBlock} blocks without a droplist, not benches, not on the deny list:
 *       vanilla or modded storage.</li>
 * </ul>
 * "Vanilla" means the block or its item comes from Hytale's base asset pack, captured once at start
 * before this mod registers its own item variants.
 *
 * <p>Carry, filled-item and preview variants are registered for every classified block regardless of the
 * toggles, so turning a toggle off never orphans items that were already picked up. The toggles and
 * {@code BlockedIds} only control what can be picked up.
 */
final class PickupRules {
    static final int SETTINGS_VERSION = 1;

    /**
     * Loot props, encounter objectives and puzzle pieces that look like storage or stations but are not
     * player blocks: the Goblin coffer (locked loot objective) and the Goblin Lab tinkering bench (a powered
     * dungeon puzzle bench).
     */
    static final Set<String> BUILT_IN_BLOCKED = Set.of(
            "Furniture_Ancient_Barrel",
            "Furniture_Village_Crate",
            "Furniture_Ancient_Sack",
            "Throwable_Explosive_Barrel",
            "Furniture_Goblin_Pot_Loot",
            "Furniture_Goblin_Coffer",
            "GoblinLab_Tinkering_Bench");

    static final BuilderCodec<PickupRules> CODEC = BuilderCodec
            .builder(PickupRules.class, PickupRules::new)
            .append(new KeyedCodec<>("VanillaChests", Codec.BOOLEAN),
                    (r, v) -> r.vanillaChests = v, r -> r.vanillaChests).add()
            .append(new KeyedCodec<>("VanillaStorage", Codec.BOOLEAN),
                    (r, v) -> r.vanillaStorage = v, r -> r.vanillaStorage).add()
            .append(new KeyedCodec<>("ModStorage", Codec.BOOLEAN),
                    (r, v) -> r.modStorage = v, r -> r.modStorage).add()
            .append(new KeyedCodec<>("VanillaStations", Codec.BOOLEAN),
                    (r, v) -> r.vanillaStations = v, r -> r.vanillaStations).add()
            .append(new KeyedCodec<>("ModStations", Codec.BOOLEAN),
                    (r, v) -> r.modStations = v, r -> r.modStations).add()
            .append(new KeyedCodec<>("BlockedIds", Codec.STRING_ARRAY),
                    (r, v) -> r.blockedIds = v == null ? new String[0] : v, r -> r.blockedIds).add()
            .append(new KeyedCodec<>("SettingsVersion", Codec.INTEGER),
                    (r, v) -> r.settingsVersion = v == null ? 0 : v, r -> r.settingsVersion).add()
            .build();

    private static volatile PickupRules current = new PickupRules();
    /** True when the separate Pick Up Stations mod is installed; stations are then left to it. */
    private static volatile boolean stationsDelegated;
    /** Block and item ids from Hytale's base asset pack; null until captured (everything counts as vanilla). */
    private static volatile Set<String> vanillaIds;

    private boolean vanillaChests = true;
    private boolean vanillaStorage = true;
    private boolean modStorage = true;
    private boolean vanillaStations = true;
    private boolean modStations = true;
    private String[] blockedIds = new String[0];
    private int settingsVersion;
    private transient Set<String> blocked;

    PickupRules() {
    }

    /** Test/explicit constructor: toggles in {@link PickupKind} order, then extra blocked ids. */
    PickupRules(boolean vanillaChests, boolean vanillaStorage, boolean modStorage,
                boolean vanillaStations, boolean modStations, String... blockedIds) {
        this.vanillaChests = vanillaChests;
        this.vanillaStorage = vanillaStorage;
        this.modStorage = modStorage;
        this.vanillaStations = vanillaStations;
        this.modStations = modStations;
        this.blockedIds = blockedIds;
        this.settingsVersion = SETTINGS_VERSION;
    }

    static PickupRules current() {
        return current;
    }

    static void use(PickupRules rules) {
        current = rules == null ? new PickupRules() : rules;
    }

    static boolean stationsDelegated() {
        return stationsDelegated;
    }

    static void setStationsDelegated(boolean delegated) {
        stationsDelegated = delegated;
    }

    /**
     * Records which block and item ids come from Hytale's base asset pack. Call before registering any
     * item or block variants. Returns a short description for the log.
     */
    static String captureOrigins() {
        try {
            var base = AssetModule.get().getBaseAssetPack();
            if (base == null) {
                vanillaIds = null;
                return "base asset pack not found; treating every block as vanilla";
            }
            var ids = new HashSet<String>(BlockType.getAssetMap().getKeysForPack(base.getName()));
            int blocks = ids.size();
            ids.addAll(Item.getAssetMap().getKeysForPack(base.getName()));
            if (blocks == 0) {
                vanillaIds = null;
                return "base asset pack '" + base.getName() + "' lists no blocks; treating every block as vanilla";
            }
            vanillaIds = Set.copyOf(ids);
            return "base asset pack '" + base.getName() + "' has " + blocks + " blocks";
        } catch (RuntimeException error) {
            vanillaIds = null;
            return "could not read the base asset pack (" + error + "); treating every block as vanilla";
        }
    }

    static boolean isVanilla(BlockType blockType) {
        var ids = vanillaIds;
        if (ids == null) {
            return true;
        }
        var item = blockType.getItem();
        return ids.contains(blockType.getId()) || (item != null && ids.contains(item.getId()));
    }

    /** True for the original supported chests, matched by item id. */
    static boolean isVanillaChest(String itemId) {
        return itemId != null && itemId.startsWith("Furniture_")
                && (itemId.contains("_Chest_") || itemId.contains("_ChestStolen_"));
    }

    /** What kind of pick-up-able block this is, ignoring toggles and the deny list; null if none. */
    static PickupKind classify(BlockType blockType) {
        var item = blockType == null ? null : blockType.getItem();
        if (item == null || item.getId().startsWith(FilledChestItems.PREFIX)) {
            return null;
        }
        if (BlockEntity.declaresComponent(blockType, BenchBlock.getComponentType())) {
            if (BUILT_IN_BLOCKED.contains(item.getId()) || BUILT_IN_BLOCKED.contains(blockType.getId())) {
                return null;
            }
            return isVanilla(blockType) ? PickupKind.VANILLA_STATION : PickupKind.MOD_STATION;
        }
        if (!BlockEntity.declaresComponent(blockType, ItemContainerBlock.getComponentType())) {
            return null;
        }
        if (isVanillaChest(item.getId())) {
            return PickupKind.VANILLA_CHEST;
        }
        if (item.getId().startsWith("Bench_") || blockType.getBench() != null
                || BUILT_IN_BLOCKED.contains(item.getId()) || BUILT_IN_BLOCKED.contains(blockType.getId())) {
            return null;
        }
        var template = blockType.getBlockEntity().getComponent(ItemContainerBlock.getComponentType());
        if (template == null || template.getCapacity() <= 0) {
            return null;
        }
        var droplist = template.getDroplist();
        if (droplist != null && !droplist.isBlank()) {
            return null;
        }
        if (hasLootState(blockType) || hasLootState(BlockType.getAssetMap().getAsset(item.getBlockId()))) {
            return null;
        }
        return isVanilla(blockType) ? PickupKind.VANILLA_STORAGE : PickupKind.MOD_STORAGE;
    }

    /**
     * True when any state of this block rolls a droplist, like the Goblin coffer encounter objective, whose
     * locked loot states fill it from a loot table. Those are loot props, not player storage.
     */
    static boolean hasLootState(BlockType blockType) {
        var state = blockType == null ? null : blockType.getState();
        if (state == null) {
            return false;
        }
        for (var name : state.getStateNames()) {
            var stateBlock = blockType.getBlockForState(name);
            if (stateBlock == null || stateBlock == blockType || stateBlock.getBlockEntity() == null) {
                continue;
            }
            var stateTemplate = stateBlock.getBlockEntity().getComponent(ItemContainerBlock.getComponentType());
            var stateDroplist = stateTemplate == null ? null : stateTemplate.getDroplist();
            if (stateDroplist != null && !stateDroplist.isBlank()) {
                return true;
            }
        }
        return false;
    }

    static PickupKind classify(Item item) {
        if (item == null || item.getId().startsWith(FilledChestItems.PREFIX)
                || !item.hasBlockType() || item.getBlockId() == null) {
            return null;
        }
        return classify(BlockType.getAssetMap().getAsset(item.getBlockId()));
    }

    /** Handled by this mod at all (variants registered, carry guards apply). Ignores toggles. */
    static boolean isKnown(PickupKind kind) {
        return kind != null && !(kind.isStation() && stationsDelegated);
    }

    boolean enabled(PickupKind kind) {
        if (!isKnown(kind)) {
            return false;
        }
        return configured(kind);
    }

    /** Returns the configured switch even when stations are delegated to another mod. */
    boolean configured(PickupKind kind) {
        return switch (kind) {
            case VANILLA_CHEST -> vanillaChests;
            case VANILLA_STORAGE -> vanillaStorage;
            case MOD_STORAGE -> modStorage;
            case VANILLA_STATION -> vanillaStations;
            case MOD_STATION -> modStations;
        };
    }

    /** Returns a copy with one server-wide pickup type toggled. */
    PickupRules toggle(PickupKind kind) {
        var copy = copy();
        switch (kind) {
            case VANILLA_CHEST -> copy.vanillaChests = !vanillaChests;
            case VANILLA_STORAGE -> copy.vanillaStorage = !vanillaStorage;
            case MOD_STORAGE -> copy.modStorage = !modStorage;
            case VANILLA_STATION -> copy.vanillaStations = !vanillaStations;
            case MOD_STATION -> copy.modStations = !modStations;
        }
        return copy;
    }

    /** Copies the saved rules without sharing mutable blocked-id data. */
    PickupRules copy() {
        var copy = new PickupRules(vanillaChests, vanillaStorage, modStorage,
                vanillaStations, modStations, blockedIds.clone());
        copy.settingsVersion = settingsVersion;
        return copy;
    }

    /** Updates the configuration object before saving a new rule snapshot. */
    void copyFrom(PickupRules other) {
        vanillaChests = other.vanillaChests;
        vanillaStorage = other.vanillaStorage;
        modStorage = other.modStorage;
        vanillaStations = other.vanillaStations;
        modStations = other.modStations;
        blockedIds = other.blockedIds.clone();
        settingsVersion = other.settingsVersion;
        blocked = null;
    }

    /** Can a player pick this block up right now (toggles and deny list applied)? */
    boolean canPickUp(BlockType blockType) {
        var kind = classify(blockType);
        return enabled(kind) && !isBlocked(blockType.getId()) && !isBlocked(blockType.getItem().getId());
    }

    boolean isBlocked(String id) {
        if (id == null) {
            return false;
        }
        var set = blocked;
        if (set == null) {
            set = new HashSet<>();
            for (var extra : blockedIds) {
                if (extra != null && !extra.isBlank()) {
                    set.add(extra.trim());
                }
            }
            blocked = set;
        }
        return set.contains(id);
    }

    int settingsVersion() {
        return settingsVersion;
    }

    String[] blockedIds() {
        return blockedIds.clone();
    }

    /** 1.1.0 ContainerSupport.json: AllContainers=false meant chests only. */
    void applyLegacyContainerSupport(LegacySettings.ContainerSupport legacy) {
        if (legacy == null) {
            return;
        }
        if (!legacy.allContainers) {
            vanillaStorage = false;
            modStorage = false;
        }
        addBlocked(legacy.blockedIds);
    }

    /** Pick Up Stations 1.1.0 StationSupport.json: BenchPrefixOnly=true meant vanilla-style stations only. */
    void applyLegacyStationSupport(LegacySettings.StationSupport legacy) {
        if (legacy == null) {
            return;
        }
        if (legacy.benchPrefixOnly) {
            modStations = false;
        }
        addBlocked(legacy.blockedIds);
    }

    void markMigrated() {
        settingsVersion = SETTINGS_VERSION;
    }

    private void addBlocked(String[] extra) {
        if (extra == null || extra.length == 0) {
            return;
        }
        var merged = new java.util.LinkedHashSet<String>(java.util.Arrays.asList(blockedIds));
        for (var id : extra) {
            if (id != null && !id.isBlank()) {
                merged.add(id.trim());
            }
        }
        blockedIds = merged.toArray(String[]::new);
        blocked = null;
    }

    String describe() {
        return "VanillaChests=" + vanillaChests + ", VanillaStorage=" + vanillaStorage + ", ModStorage=" + modStorage
                + ", VanillaStations=" + vanillaStations + ", ModStations=" + modStations
                + ", BlockedIds=" + java.util.Arrays.toString(blockedIds)
                + (stationsDelegated ? " (stations left to the Pick Up Stations mod)" : "");
    }
}
