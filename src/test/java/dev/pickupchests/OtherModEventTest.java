package dev.pickupchests;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Archetype;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.storage.provider.EmptyChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.resources.EmptyResourceStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.VoidWorldGenProvider;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.joml.Vector3i;

/**
 * Regression test for the 1.2.0 report "Whenever I try to pick up a bench or chest, it says 'You cannot pick
 * that ... up here' and container disappears". Another carry mod lifted the block when this mod sent it a
 * synthetic use event. The pickup's protection check must only send the break event, report protection when
 * a listener refuses, and report "taken" (never pick up a second copy) when a listener removes the block.
 */
final class OtherModEventTest {
    enum BreakMode { ALLOW, CANCEL, CANCEL_AND_TAKE }

    static final AtomicInteger USE_EVENTS = new AtomicInteger();
    static final AtomicInteger BREAK_EVENTS = new AtomicInteger();
    static volatile BreakMode breakMode = BreakMode.ALLOW;
    static volatile boolean active;
    private static volatile Store<ChunkStore> blocks;
    private static volatile BlockComponentSection components;

    private OtherModEventTest() {
    }

    /** Behaves like a crouch + use carry mod (for example [AR4's] Carry Chest): counts every use event. */
    static final class CarryModOnUse extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {
        CarryModOnUse() {
            super(UseBlockEvent.Pre.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Archetype.empty();
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                           CommandBuffer<EntityStore> commands, UseBlockEvent.Pre event) {
            if (active) {
                USE_EVENTS.incrementAndGet();
                event.setCancelled(true);
            }
        }
    }

    /** A claim/protection mod, or a mod that takes the block itself and cancels the break. */
    static final class ProtectionOnBreak extends EntityEventSystem<EntityStore, BreakBlockEvent> {
        ProtectionOnBreak() {
            super(BreakBlockEvent.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Archetype.empty();
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                           CommandBuffer<EntityStore> commands, BreakBlockEvent event) {
            if (!active) {
                return;
            }
            BREAK_EVENTS.incrementAndGet();
            var mode = breakMode;
            if (mode == BreakMode.CANCEL_AND_TAKE) {
                var target = event.getTargetBlock();
                BlockEntity.takeBlockEntity(blocks, components, target.x, target.y, target.z);
            }
            if (mode != BreakMode.ALLOW) {
                event.setCancelled(true);
            }
        }
    }

    static void run() {
        var config = new WorldConfig();
        config.setWorldGenProvider(new VoidWorldGenProvider());
        config.setChunkStorageProvider(new EmptyChunkStorageProvider());
        config.setResourceStorageProvider(new EmptyResourceStorageProvider());
        config.setSavingConfig(false);
        config.setSavingPlayers(false);
        config.setCanSaveChunks(false);
        config.setSpawningNPC(false);
        config.setIsSpawnMarkersEnabled(false);
        config.setTicking(false);
        var universe = Universe.get();
        var name = "pickupchests-other-mod-test";
        var world = universe.makeWorld(name, universe.getWorldsPath().resolve(name), config).join();
        try {
            var sectionRef = world.getChunkStore().getChunkSectionReferenceAtBlockAsync(8, 64, 8).join();
            var done = new CompletableFuture<Void>();
            world.execute(() -> {
                try {
                    var chunks = world.getChunkStore();
                    blocks = chunks.getStore();
                    blocks.tryRemoveComponent(sectionRef, ChunkStore.REGISTRY.getNonTickingComponentType());
                    var entities = world.getEntityStore().getStore();
                    var actor = entities.addEntity(EntityStore.REGISTRY.newHolder(), AddReason.SPAWN);
                    var chest = BlockType.getAssetMap().getAsset("Furniture_Crude_Chest_Small");
                    int chestId = BlockType.getAssetMap().getIndex(chest.getId());
                    for (var mode : BreakMode.values()) {
                        // One chest per mode, side by side in the same section.
                        int x = 8 + mode.ordinal();
                        var position = new Vector3i(x, 64, 8);
                        assert BlockOperations.setBlock(chunks, sectionRef, x, 64, 8, chestId, chest, 0, 0, 0);
                        var section = blocks.getComponent(sectionRef, BlockSection.getComponentType());
                        components = blocks.getComponent(sectionRef, BlockComponentSection.getComponentType());
                        var containerRef = BlockEntity.ensureBlockEntity(blocks, sectionRef, components,
                                x, 64, 8, chest, 0);
                        var payload = new ItemStack("Wood_Softwood_Trunk", 7);
                        assert blocks.getComponent(containerRef, ItemContainerBlock.getComponentType())
                                .getItemContainer().setItemStackForSlot((short) 0, payload).succeeded();
                        USE_EVENTS.set(0);
                        BREAK_EVENTS.set(0);
                        breakMode = mode;
                        active = true;
                        ChestPickupSystem.Removal result;
                        try {
                            result = ChestPickupSystem.checkRemovable(entities, actor, chunks, null,
                                    new Vector3i(position), chest, section, components);
                        } finally {
                            active = false;
                        }
                        assert USE_EVENTS.get() == 0
                                : "Pickup must not send a use event; other carry mods act on it (" + mode + ")";
                        assert BREAK_EVENTS.get() == 1 : "Exactly one protection check per pickup: " + mode;
                        var expected = switch (mode) {
                            case ALLOW -> ChestPickupSystem.Removal.ALLOWED;
                            case CANCEL -> ChestPickupSystem.Removal.PROTECTED;
                            case CANCEL_AND_TAKE -> ChestPickupSystem.Removal.TAKEN;
                        };
                        assert result == expected : mode + " gave " + result;
                        if (mode != BreakMode.CANCEL_AND_TAKE) {
                            // Nothing was touched: block and contents are still in the world.
                            assert section.get(x, 64, 8) == chestId : "Chest removed by the check: " + mode;
                            var ref = components.getBlockReference(
                                    com.hypixel.hytale.math.util.ChunkUtil.indexBlock(x, 64, 8));
                            assert ref != null && ref.isValid() : mode.toString();
                            assert payload.equals(blocks.getComponent(ref, ItemContainerBlock.getComponentType())
                                    .getItemContainer().getItemStack((short) 0)) : "Contents changed: " + mode;
                        }
                    }
                    entities.removeEntity(actor, RemoveReason.REMOVE);
                    done.complete(null);
                } catch (Throwable error) {
                    done.completeExceptionally(error);
                }
            });
            done.orTimeout(30, TimeUnit.SECONDS).join();
        } finally {
            universe.removeWorld(name);
        }
    }
}
