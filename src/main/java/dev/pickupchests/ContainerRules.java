package dev.pickupchests;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import java.util.HashSet;
import java.util.Set;

/**
 * Decides which storage blocks can be picked up.
 *
 * <p>Vanilla chests (the original name-based list) are always supported. With {@code AllContainers}
 * enabled (the default), any other placeable block that declares Hytale's standard
 * {@link ItemContainerBlock} component is supported too: barrels, crates, and third-party storage
 * blocks that use the vanilla component. Excluded: crafting benches (Pick Up Stations handles those),
 * loot/stash containers that roll a droplist, and anything on the built-in or server deny list.
 *
 * <p>Server owners configure this in {@code mods/MugHeadStudios_PickUpChests/ContainerSupport.json}.
 */
final class ContainerRules {
    /** Loot props and specials that look like storage but are not player containers. */
    static final Set<String> BUILT_IN_BLOCKED = Set.of(
            "Furniture_Ancient_Barrel",
            "Furniture_Village_Crate",
            "Furniture_Ancient_Sack",
            "Throwable_Explosive_Barrel",
            "Furniture_Goblin_Pot_Loot");

    static final BuilderCodec<ContainerRules> CODEC = BuilderCodec
            .builder(ContainerRules.class, ContainerRules::new)
            .append(new KeyedCodec<>("AllContainers", Codec.BOOLEAN),
                    (rules, value) -> rules.allContainers = value, rules -> rules.allContainers).add()
            .append(new KeyedCodec<>("BlockedIds", Codec.STRING_ARRAY),
                    (rules, value) -> rules.blockedIds = value == null ? new String[0] : value,
                    rules -> rules.blockedIds).add()
            .build();

    private static volatile ContainerRules current = new ContainerRules();

    private boolean allContainers = true;
    private String[] blockedIds = new String[0];
    private transient Set<String> blocked;

    ContainerRules() {
    }

    ContainerRules(boolean allContainers, String... blockedIds) {
        this.allContainers = allContainers;
        this.blockedIds = blockedIds;
    }

    static ContainerRules current() {
        return current;
    }

    static void use(ContainerRules rules) {
        current = rules == null ? new ContainerRules() : rules;
    }

    boolean allContainers() {
        return allContainers;
    }

    boolean isBlocked(String id) {
        if (id == null) {
            return false;
        }
        var set = blocked;
        if (set == null) {
            set = new HashSet<>(BUILT_IN_BLOCKED);
            for (var extra : blockedIds) {
                if (extra != null && !extra.isBlank()) {
                    set.add(extra.trim());
                }
            }
            blocked = set;
        }
        return set.contains(id);
    }

    /** True for the original supported chests, matched by item id. */
    static boolean isVanillaChest(String itemId) {
        return itemId != null && itemId.startsWith("Furniture_")
                && (itemId.contains("_Chest_") || itemId.contains("_ChestStolen_"));
    }

    boolean isPickupContainer(BlockType blockType) {
        var item = blockType == null ? null : blockType.getItem();
        if (item == null || !BlockEntity.declaresComponent(blockType, ItemContainerBlock.getComponentType())) {
            return false;
        }
        if (isVanillaChest(item.getId())) {
            return true;
        }
        return allContainers && isGenericContainer(blockType, item);
    }

    boolean isPickupItem(Item item) {
        if (item == null || item.getId().startsWith(FilledChestItems.PREFIX)) {
            return false;
        }
        if (isVanillaChest(item.getId())) {
            return true;
        }
        if (!allContainers || !item.hasBlockType() || item.getBlockId() == null) {
            return false;
        }
        return isPickupContainer(BlockType.getAssetMap().getAsset(item.getBlockId()));
    }

    private boolean isGenericContainer(BlockType blockType, Item item) {
        var itemId = item.getId();
        if (itemId.startsWith(FilledChestItems.PREFIX) || itemId.startsWith("Bench_")
                || blockType.getBench() != null) {
            return false;
        }
        if (isBlocked(itemId) || isBlocked(blockType.getId())) {
            return false;
        }
        var template = blockType.getBlockEntity() == null ? null
                : blockType.getBlockEntity().getComponent(ItemContainerBlock.getComponentType());
        if (template == null || template.getCapacity() <= 0) {
            return false;
        }
        var droplist = template.getDroplist();
        return droplist == null || droplist.isBlank();
    }
}
