package dev.pickupchests;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.codec.ExtraInfo;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.block.BlockEntity;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.provider.EmptyChunkStorageProvider;
import com.hypixel.hytale.server.core.universe.world.storage.resources.EmptyResourceStorageProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.VoidWorldGenProvider;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bson.BsonDocument;
import org.joml.Vector3i;

/** Picks up and re-places every base station block in a disposable void world. */
final class StationPlaceTest {
    static int run() {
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
        var name = "pickupchests-station-place-test";
        var world = universe.makeWorld(name, universe.getWorldsPath().resolve(name), config).join();
        try {
            var sectionRef = world.getChunkStore().getChunkSectionReferenceAtBlockAsync(8, 64, 8).join();
            var done = new CompletableFuture<Integer>();
            world.execute(() -> {
                try {
                    var chunks = world.getChunkStore();
                    var blocks = chunks.getStore();
                    blocks.tryRemoveComponent(sectionRef, ChunkStore.REGISTRY.getNonTickingComponentType());
                    var entities = world.getEntityStore().getStore();
                    int trips = 0;
                    for (var block : BlockType.getAssetMap().getAssetMap().values()) {
                        if (!(ChestPickupSystem.isPickupChest(block) && ChestPickupSystem.isStation(block))
                                || !block.getId().equals(block.getItem().getId())) {
                            continue;
                        }
                        var from = new Vector3i(8, 64, 8);
                        var to = new Vector3i(20, 64, 8);
                        int blockId = BlockType.getAssetMap().getIndex(block.getId());
                        assert BlockOperations.setBlock(chunks, sectionRef, from.x, from.y, from.z,
                                blockId, block, 0, 0, 0) : block.getId();
                        var components = blocks.getComponent(sectionRef, BlockComponentSection.getComponentType());
                        var benchRef = BlockEntity.ensureBlockEntity(blocks, sectionRef, components,
                                from.x, from.y, from.z, block, 0);
                        var bench = blocks.getComponent(benchRef, BenchBlock.getComponentType());
                        assert bench != null : block.getId();
                        var upgrades = new ItemStack[]{new ItemStack(StationRoundTripTest.UPGRADE_ITEM, 3)};
                        bench.setTierLevel(2);
                        bench.setUpgradeItems(upgrades);

                        // Mirror ChestPickupSystem: snapshot, detach, then a quiet break without drops.
                        var snapshot = blocks.copyEntity(benchRef);
                        var detached = BlockEntity.takeBlockEntity(blocks, components, from.x, from.y, from.z);
                        assert detached != null : block.getId();
                        BlockHarvestUtils.performBlockBreak(new Vector3i(from), block, null, 1, null, null,
                                ChestPickupSystem.PICKUP_BLOCK_FLAGS, null, sectionRef, entities, blocks);
                        assert blocks.getComponent(sectionRef, BlockSection.getComponentType())
                                .get(from.x, from.y, from.z) == 0 : "Station was not removed: " + block.getId();
                        world.consumeTaskQueue();
                        var drops = new ArrayList<ItemStack>();
                        entities.forEachChunk(ItemComponent.getComponentType(), (chunk, commands) -> {
                            for (int index = 0; index < chunk.size(); index++) {
                                drops.add(chunk.getComponent(index, ItemComponent.getComponentType()).getItemStack());
                                commands.removeEntity(chunk.getReferenceTo(index),
                                        com.hypixel.hytale.component.RemoveReason.REMOVE);
                            }
                        });
                        assert drops.isEmpty() : "Pickup must not drop items: " + block.getId() + " " + drops;

                        var stack = ChestPickupSystem.pack(block.getId(), snapshot);
                        var saved = BsonDocument.parse(ItemStack.CODEC.encode(stack, new ExtraInfo())
                                .asDocument().toJson());
                        var holder = ItemStack.CODEC.decode(saved, new ExtraInfo()).getFromMetadataOrNull(
                                ItemStack.Metadata.BLOCK_HOLDER, ChunkStore.REGISTRY.getEntityCodec());
                        assert holder != null : block.getId();

                        assert BlockOperations.setBlock(chunks, sectionRef, to.x, to.y, to.z,
                                blockId, block, 0, 0, 0) : block.getId();
                        components = blocks.getComponent(sectionRef, BlockComponentSection.getComponentType());
                        BlockEntity.setBlockEntity(blocks, sectionRef, components, to.x, to.y, to.z, block, 0, holder);
                        var placedRef = components.getBlockReference(ChunkUtil.indexBlock(to.x, to.y, to.z));
                        assert placedRef != null && placedRef.isValid() : block.getId();
                        StationRoundTripTest.assertBenchState(block.getId() + " placed",
                                blocks.getComponent(placedRef, BenchBlock.getComponentType()), upgrades);

                        var cleanup = BlockEntity.takeBlockEntity(blocks, components, to.x, to.y, to.z);
                        assert cleanup != null : block.getId();
                        BlockHarvestUtils.performBlockBreak(new Vector3i(to), block, null, 1, null, null,
                                ChestPickupSystem.PICKUP_BLOCK_FLAGS, null, sectionRef, entities, blocks);
                        world.consumeTaskQueue();
                        entities.forEachChunk(ItemComponent.getComponentType(), (chunk, commands) -> {
                            for (int index = 0; index < chunk.size(); index++) {
                                commands.removeEntity(chunk.getReferenceTo(index),
                                        com.hypixel.hytale.component.RemoveReason.REMOVE);
                            }
                        });
                        trips++;
                    }
                    assert trips > 0 : "No base station blocks were tested";
                    done.complete(trips);
                } catch (Throwable error) {
                    done.completeExceptionally(error);
                }
            });
            return done.orTimeout(60, TimeUnit.SECONDS).join();
        } finally {
            universe.removeWorld(name);
        }
    }
}
