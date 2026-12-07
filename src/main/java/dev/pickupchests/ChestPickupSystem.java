package dev.pickupchests;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.BlockPosition;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.block.BlockCarriedEvent;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerInput;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import com.hypixel.hytale.server.core.modules.interaction.event.InteractionChainStartEvent;
import com.hypixel.hytale.server.core.modules.interaction.components.CarriedBlock;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SetBlockSettings;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import com.hypixel.hytale.server.core.util.TargetUtil;
import java.util.Set;
import org.joml.Vector3i;
import org.joml.Vector3dc;

import static dev.pickupchests.PickupNames.name;
import static dev.pickupchests.PickupNames.text;

final class ChestPickupSystem extends EntityEventSystem<EntityStore, InteractionChainStartEvent> {
    static final String NO_SPACE_MESSAGE = "Make room in your hotbar or inventory first.";
    static final String NOT_LOADED_MESSAGE = "That block is not loaded yet. Try again in a moment.";
    static final double PICKUP_RANGE = 5.0;
    static final int PICKUP_BLOCK_FLAGS = SetBlockSettings.NO_DROP_ITEMS | SetBlockSettings.NO_FIRE_ON_BREAK
            | SetBlockSettings.NO_SEND_PARTICLES | SetBlockSettings.NO_SEND_AUDIO;

    ChestPickupSystem() {
        super(InteractionChainStartEvent.class);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(PlayerRef.getComponentType(), MovementStatesComponent.getComponentType());
    }

    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return RootDependency.lastSet();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commands, InteractionChainStartEvent event) {
        if (event.isCancelled()) {
            return;
        }
        var playerRef = chunk.getReferenceTo(index);
        var player = chunk.getComponent(index, PlayerRef.getComponentType());
        var carried = commands.getComponent(playerRef, CarriedBlock.getComponentType());
        var settings = ChestPickupSettings.get(commands, playerRef);
        var movement = chunk.getComponent(index, MovementStatesComponent.getComponentType());
        boolean crouching = ChestPickupInput.isCrouching(movement,
                commands.getComponent(playerRef, PlayerInput.getComponentType()));
        if (carried != null) {
            if (ChestCarrySystem.isCarryingChest(carried)
                    && ChestCarrySystem.blocksInteraction(event.getType(), event.getRootInteractionId(),
                            crouching)) {
                reject(event, player, text("Put down the ", name(carried),
                        " before using your hands or picking up anything else."));
            }
            return;
        }
        if (!isPickupGesture(event.getType(), crouching, settings)) {
            return;
        }
        // Target metadata is populated after this event; the click target is already in the chain data.
        var data = event.getChain().getChainData();
        var target = data != null && data.blockPosition != null
                ? pickupTarget(data.blockPosition, TargetUtil.getLook(playerRef, commands).getPosition())
                : TargetUtil.getTargetBlock(playerRef, PICKUP_RANGE, commands);
        if (target == null) {
            return;
        }
        var world = store.getExternalData().getWorld();
        var chunks = world.getChunkStore();
        var blocks = chunks.getStore();
        var position = new Vector3i(target);
        var sectionRef = chunks.getChunkSectionReferenceAtBlock(position.x, position.y, position.z);
        if (sectionRef == null || !sectionRef.isValid()) {
            reject(event, player, Message.raw(NOT_LOADED_MESSAGE));
            return;
        }
        var section = blocks.getComponent(sectionRef, BlockSection.getComponentType());
        var blockType = BlockType.getAssetMap().getAsset(section.get(position.x, position.y, position.z));
        if (!isPickupChest(blockType, settings)) {
            // Not cancelled: the normal interaction (opening it) still happens. Say why it was not lifted.
            var refusal = refusal(blockType, settings);
            if (refusal != null) {
                player.sendMessage(refusal);
            }
            return;
        }
        event.setCancelled(true);
        // Commit sequentially: queued component additions are invisible to other chains in this tick.
        commands.run(next -> pickup(next, playerRef, event, position, blockType));
    }

    private static void pickup(Store<EntityStore> commands, Ref<EntityStore> playerRef,
                               InteractionChainStartEvent event, Vector3i position, BlockType targeted) {
        if (!playerRef.isValid()) {
            return;
        }
        var player = commands.getComponent(playerRef, PlayerRef.getComponentType());
        var carried = commands.getComponent(playerRef, CarriedBlock.getComponentType());
        if (carried != null) {
            reject(event, player, text("Put down the ", name(carried), " before picking up anything else."));
            return;
        }
        var settings = ChestPickupSettings.get(commands, playerRef);
        var world = commands.getExternalData().getWorld();
        var chunks = world.getChunkStore();
        var blocks = chunks.getStore();
        var sectionRef = chunks.getChunkSectionReferenceAtBlock(position.x, position.y, position.z);
        if (sectionRef == null || !sectionRef.isValid()) {
            reject(event, player, Message.raw(NOT_LOADED_MESSAGE));
            return;
        }
        var section = blocks.getComponent(sectionRef, BlockSection.getComponentType());
        var blockType = BlockType.getAssetMap().getAsset(section.get(position.x, position.y, position.z));
        boolean same = blockType != null && targeted != null && blockType.getId().equals(targeted.getId());
        if (!same || !isPickupChest(blockType, settings)) {
            var refusal = same ? refusal(blockType, settings) : null;
            reject(event, player, refusal != null ? refusal : text("The ", name(targeted),
                    " changed while you were picking it up. Nothing was picked up; please try again."));
            return;
        }
        int filler = section.getFiller(position.x, position.y, position.z);
        position.sub(FillerBlockUtil.unpackX(filler), FillerBlockUtil.unpackY(filler),
                FillerBlockUtil.unpackZ(filler));
        sectionRef = chunks.getChunkSectionReferenceAtBlock(position.x, position.y, position.z);
        if (sectionRef == null || !sectionRef.isValid()) {
            reject(event, player, Message.raw(NOT_LOADED_MESSAGE));
            return;
        }
        section = blocks.getComponent(sectionRef, BlockSection.getComponentType());
        var components = blocks.getComponent(sectionRef, BlockComponentSection.getComponentType());
        if (components == null) {
            reject(event, player, text("The ", name(blockType), "'s block data is not loaded yet. Try again in a moment."));
            return;
        }
        int blockIndex = ChunkUtil.indexBlock(position.x, position.y, position.z);
        var blockRef = components.getBlockReference(blockIndex);
        var storedHolder = components.getBlockHolder(blockIndex);
        boolean station = isStation(blockType);
        var liveData = blockRef != null && blockRef.isValid()
                ? blockData(blocks.getComponent(blockRef, ItemContainerBlock.getComponentType()),
                        blocks.getComponent(blockRef, BenchBlock.getComponentType()), station)
                : storedHolder == null ? null
                : blockData(storedHolder.getComponent(ItemContainerBlock.getComponentType()),
                        storedHolder.getComponent(BenchBlock.getComponentType()), station);
        if (liveData == null) {
            reject(event, player, text("The ", name(blockType), " can't be picked up: its saved "
                    + (station ? "workstation" : "storage") + " data is missing or not loaded."));
            return;
        }
        if (!openWindows(liveData).isEmpty()) {
            reject(event, player, text("The ", name(blockType),
                    " is open. Close it (everyone using it must close it) before picking it up."));
            return;
        }
        if (!world.getGameplayConfig().getWorldConfig().isBlockBreakingAllowed(blockType)) {
            reject(event, player, text("You can't pick up that ", name(blockType),
                    " here: block breaking is turned off in this world."));
            return;
        }

        int originalBlock = section.get(position.x, position.y, position.z);
        int rotation = section.getRotationIndex(position.x, position.y, position.z);
        var removal = checkRemovable(commands, playerRef, chunks, event.getContext().getHeldItem(),
                position, blockType, section, components);
        if (removal != Removal.ALLOWED) {
            reject(event, player, removal == Removal.TAKEN
                    ? text("Another mod removed the ", name(blockType), " before Pick Up Chests & Stuff could lift it,"
                            + " so this mod did not pick it up. Check your hands, hotbar and the ground for it.")
                    : text("You can't pick up that ", name(blockType), " here: it is protected."
                            + " A claim, protected area or another mod refused to let it be removed."));
            return;
        }

        if (section.get(position.x, position.y, position.z) != originalBlock
                || !java.util.Objects.equals(blockRef, components.getBlockReference(blockIndex))
                || storedHolder != components.getBlockHolder(blockIndex)
                || !openWindows(liveData).isEmpty()
                || commands.getComponent(playerRef, CarriedBlock.getComponentType()) != null) {
            reject(event, player, text("The ", name(blockType),
                    " changed while you were picking it up. Nothing was picked up; please try again."));
            return;
        }
        Holder<ChunkStore> snapshot = blockRef != null && blockRef.isValid()
                ? blocks.copyEntity(blockRef) : components.copyBlockHolder(blockIndex);
        var snapshotData = snapshot == null ? null
                : blockData(snapshot.getComponent(ItemContainerBlock.getComponentType()),
                        snapshot.getComponent(BenchBlock.getComponentType()), station);
        if (snapshotData == null) {
            reject(event, player, text("The ", name(blockType),
                    "'s contents changed while you were picking it up. Nothing was picked up; please try again."));
            return;
        }
        if (snapshotData instanceof ItemContainerBlock container) {
            container.setStayOpenWhenEmpty(false);
        }
        ItemContainer inventory = null;
        ItemStack packed = null;
        short slot = -1;
        if (settings.carryInHands()) {
            blocks.invoke(snapshot, new BlockCarriedEvent(playerRef));
            commands.addComponent(playerRef, CarriedBlock.getComponentType(),
                    new CarriedBlock(blockType.getId(), snapshot, null));
        } else {
            packed = pack(blockType.getId(), snapshot);
            if (packed == null) {
                reject(event, player, text("The ", name(blockType), " can't be stored as an inventory item."
                        + " Choose Carry in hands in /pickupchests to move it."));
                return;
            }
            inventory = InventoryComponent.getCombined(commands, playerRef, InventoryComponent.HOTBAR_FIRST);
            slot = findEmptySlot(inventory, packed);
            if (slot < 0) {
                reject(event, player, text("Make room in your hotbar or inventory to pick up the ", name(blockType), "."));
                return;
            }
            if (!inventory.setItemStackForSlot(slot, packed).succeeded()) {
                reject(event, player, text("The ", name(blockType),
                        " could not be added to your inventory. Nothing was picked up."));
                return;
            }
        }

        event.setCancelled(true);
        Holder<ChunkStore> detached = null;
        try {
            // UNLOAD detaches the container without spilling its contents.
            detached = BlockEntity.takeBlockEntity(blocks, components, position.x, position.y, position.z);
            BlockHarvestUtils.performBlockBreak(playerRef, event.getContext().getHeldItem(), position,
                    PICKUP_BLOCK_FLAGS, sectionRef, commands, blocks);
        } finally {
            if (section.get(position.x, position.y, position.z) == originalBlock) {
                if (detached != null) {
                    BlockEntity.setBlockEntity(blocks, sectionRef, components,
                            position.x, position.y, position.z, blockType, rotation, detached);
                }
                if (settings.carryInHands()) {
                    commands.tryRemoveComponent(playerRef, CarriedBlock.getComponentType());
                } else if (!inventory.removeItemStackFromSlot(slot, packed, 1).succeeded()) {
                    throw new IllegalStateException("Could not roll back pickup inventory transaction");
                }
            }
        }
        if (section.get(position.x, position.y, position.z) == originalBlock) {
            reject(event, player, text("The ", name(blockType), " could not be removed: a claim, protected area"
                    + " or another mod stopped it. Nothing was picked up."));
            return;
        }
        if (settings.carryInHands()) {
            ChestCarrySystem.guardPickups(commands, playerRef);
            player.sendMessage(text("Carrying the ", name(blockType),
                    ". Release crouch and use Secondary to place it before picking up anything else."));
        } else {
            player.sendMessage(text("Picked up the ", name(blockType),
                    station ? " with its stored state." : " with its contents.",
                    " Place it like a normal block."));
        }
    }


    enum Removal { ALLOWED, PROTECTED, TAKEN }

    /**
     * Asks protection (claims, no-break zones, other mods) whether this block may be removed, the way a
     * normal break does: one cancellable {@link com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent}.
     * <p>
     * 1.2.0 also sent a synthetic "use block" event (UseBlockEvent.Pre) first. Other carry mods treat
     * crouch + use as their own pickup gesture, so on that fake event they lifted or emptied the block and
     * cancelled it; this mod then said "You cannot pick up that ... here" with the block already gone.
     * Lifting is a break, not a use, so only the break event is sent, as Hytale's CarryBlock interaction does.
     * TAKEN means a listener cancelled the break but the block was removed or replaced anyway.
     */
    static Removal checkRemovable(Store<EntityStore> entities, Ref<EntityStore> actor, ChunkStore chunks,
                                  ItemStack heldItem, Vector3i position, BlockType blockType,
                                  BlockSection section, BlockComponentSection components) {
        int originalBlock = section.get(position.x, position.y, position.z);
        int blockIndex = ChunkUtil.indexBlock(position.x, position.y, position.z);
        var blockRef = components.getBlockReference(blockIndex);
        var storedHolder = components.getBlockHolder(blockIndex);
        var breakEvent = BlockEventCompat.breakBlock(chunks, heldItem, new Vector3i(position), blockType);
        entities.invoke(actor, breakEvent);
        if (!breakEvent.isCancelled() && position.equals(breakEvent.getTargetBlock())) {
            return Removal.ALLOWED;
        }
        boolean gone = section.get(position.x, position.y, position.z) != originalBlock
                || !java.util.Objects.equals(blockRef, components.getBlockReference(blockIndex))
                || storedHolder != components.getBlockHolder(blockIndex);
        return gone ? Removal.TAKEN : Removal.PROTECTED;
    }

    /** Stations use the bench component; everything else uses the item container. */
    static boolean isStation(BlockType blockType) {
        var kind = PickupRules.classify(blockType);
        return kind != null && kind.isStation();
    }

    private static Object blockData(ItemContainerBlock container, BenchBlock bench, boolean station) {
        return station ? bench : container;
    }

    static java.util.Map<?, ?> openWindows(Object data) {
        if (data instanceof BenchBlock bench) {
            return bench.getWindows();
        }
        return ((ItemContainerBlock) data).getWindows();
    }

    /** Specific type word for hints and logs: "chest", "barrel", "workbench", "furnace". */
    static String noun(BlockType blockType) {
        return PickupNames.typeWord(blockType);
    }

    static String noun(CarriedBlock carried) {
        return noun(PickupNames.carriedType(carried));
    }

    static String noun(String itemId) {
        var word = PickupNames.typeWord(itemId);
        if (word != null) {
            return word;
        }
        var item = itemId == null ? null : Item.getAssetMap().getAsset(itemId);
        var kind = PickupRules.classify(item);
        return kind != null && kind.isStation() ? "workstation" : "container";
    }

    /**
     * Why a block this mod knows about cannot be picked up right now, or null when it can (or is not
     * handled by this mod at all, including stations left to the separate Pick Up Stations mod).
     */
    static Message refusal(BlockType blockType, ChestPickupSettings settings) {
        var kind = blockType == null ? null : PickupRules.classify(blockType);
        if (!PickupRules.isKnown(kind)) {
            return null;
        }
        var rules = PickupRules.current();
        if (!rules.configured(kind)) {
            return text("You can't pick up that ", name(blockType), ": ", PickupNames.category(kind),
                    " are turned off in this server's pickup settings.");
        }
        var item = blockType.getItem();
        if (rules.isBlocked(blockType.getId()) || (item != null && rules.isBlocked(item.getId()))) {
            return text("You can't pick up that ", name(blockType), ": it is on this server's blocked list.");
        }
        if (settings != null && !settings.enabled(kind)) {
            return text("You can't pick up that ", name(blockType), ": you turned off ",
                    PickupNames.category(kind), " in /pickupchests.");
        }
        return null;
    }

    static String titled(String noun) {
        if (noun == null || noun.isEmpty()) {
            return "Container";
        }
        return Character.toUpperCase(noun.charAt(0)) + noun.substring(1);
    }

    /** Original vanilla-chest name rule. */
    static boolean isChest(String itemId) {
        return PickupRules.isVanillaChest(itemId);
    }

    /** Can be picked up now: classified, its toggle on, not blocked, not left to Pick Up Stations. */
    static boolean isPickupChest(BlockType blockType) {
        return blockType != null && PickupRules.current().canPickUp(blockType);
    }

    /** Applies personal choices in addition to the server's pickup rules. */
    static boolean isPickupChest(BlockType blockType, ChestPickupSettings settings) {
        return isPickupChest(blockType) && settings.enabled(PickupRules.classify(blockType));
    }

    /** Handled by this mod regardless of toggles (carry guards, carry/preview variants). */
    static boolean isKnownBlock(BlockType blockType) {
        return PickupRules.isKnown(PickupRules.classify(blockType));
    }

    /** Item form of a handled block (used to register carry and preview variants). */
    static boolean isPickupItem(Item item) {
        if (item == null || item.getId().startsWith(FilledChestItems.PREFIX)) {
            return false;
        }
        return isChest(item.getId()) || PickupRules.isKnown(PickupRules.classify(item));
    }

    /** Item form of a handled container (chests, barrels, storage); these get filled-item variants. */
    static boolean isContainerItem(Item item) {
        if (item == null || item.getId().startsWith(FilledChestItems.PREFIX)) {
            return false;
        }
        var kind = PickupRules.classify(item);
        return kind != null ? !kind.isStation() : isChest(item.getId());
    }

    static boolean isContainerItemId(String itemId) {
        return itemId != null && isContainerItem(Item.getAssetMap().getAsset(itemId));
    }

    static boolean isPickupGesture(InteractionType type, boolean crouching, ChestPickupSettings settings) {
        return type == settings.interactionType() && crouching;
    }

    static Vector3i pickupTarget(BlockPosition target, Vector3dc eye) {
        double dx = Math.max(Math.max(target.x - eye.x(), eye.x() - (target.x + 1.0)), 0.0);
        double dy = Math.max(Math.max(target.y - eye.y(), eye.y() - (target.y + 1.0)), 0.0);
        double dz = Math.max(Math.max(target.z - eye.z(), eye.z() - (target.z + 1.0)), 0.0);
        return dx * dx + dy * dy + dz * dz <= PICKUP_RANGE * PICKUP_RANGE
                ? new Vector3i(target.x, target.y, target.z) : null;
    }

    static ItemStack pack(String blockId, Holder<ChunkStore> holder) {
        var stack = new CarriedBlock(blockId, holder, null).toItemStack();
        return stack == null ? null : FilledChestItems.decorate(stack, holder);
    }

    static short findEmptySlot(ItemContainer inventory, ItemStack stack) {
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            if (ItemStack.isEmpty(inventory.getItemStack(slot))
                    && inventory.canAddItemStackToSlot(slot, stack, true, true)) {
                return slot;
            }
        }
        return -1;
    }

    private static void reject(InteractionChainStartEvent event, PlayerRef player, Message message) {
        event.setCancelled(true);
        player.sendMessage(message);
    }
}
