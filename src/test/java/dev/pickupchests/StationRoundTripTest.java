package dev.pickupchests;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.codec.ExtraInfo;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.components.CarriedBlock;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Arrays;
import org.bson.BsonDocument;
import org.bson.BsonString;

/** Ported from Pick Up Stations: bench tier, upgrades and processing state survive inventory and carry saves. */
final class StationRoundTripTest {
    static final String UPGRADE_ITEM = "Wood_Softwood_Trunk";

    private StationRoundTripTest() {
    }

    static int run() {
        int roundTrips = 0;
        boolean workbench = false;
        for (var block : BlockType.getAssetMap().getAssetMap().values()) {
            if (!ChestPickupSystem.isPickupChest(block) || !ChestPickupSystem.isStation(block)
                    || block.getBlockEntity() == null) {
                continue;
            }
            var item = block.getItem();
            workbench |= item.getId().equals("Bench_WorkBench");
            assert ChestPickupHintSystem.shouldShow(block) : block.getId();
            assert !ChestPickupSystem.isContainerItem(item) : "Stations must not get filled variants: " + block.getId();
            assert Item.getAssetMap().getAsset(FilledChestItems.PREFIX + item.getId()) == null : block.getId();
            var holder = block.getBlockEntity().clone();
            var bench = holder.getComponent(BenchBlock.getComponentType());
            assert bench != null : block.getId();
            boolean processing = holder.getComponent(ProcessingBenchBlock.getComponentType()) != null;
            var upgrades = new ItemStack[]{new ItemStack(UPGRADE_ITEM, 3)
                    .withMetadata("TestMarker", new BsonString("preserve me"))};
            bench.setTierLevel(2);
            bench.setUpgradeItems(upgrades);

            // Same format as a Pick Up Stations 1.1.0 inventory item: native item id + BLOCK_HOLDER.
            var stack = ChestPickupSystem.pack(block.getId(), holder);
            assert stack != null : block.getId();
            assert stack.getQuantity() == 1;
            assert stack.getItemId().equals(item.getId()) : block.getId() + " -> " + stack.getItemId();
            assert BsonDocument.parse(stack.toPacket().metadata).containsKey(ItemStack.Metadata.BLOCK_HOLDER);
            var saved = BsonDocument.parse(ItemStack.CODEC.encode(stack, new ExtraInfo()).asDocument().toJson());
            var savedStack = ItemStack.CODEC.decode(saved, new ExtraInfo());
            assert savedStack.equals(stack) : block.getId();
            var restored = savedStack.getFromMetadataOrNull(ItemStack.Metadata.BLOCK_HOLDER,
                    ChunkStore.REGISTRY.getEntityCodec());
            assert restored != null : block.getId();
            assertBenchState(block.getId() + " inventory", restored.getComponent(BenchBlock.getComponentType()),
                    upgrades);
            assert !processing || restored.getComponent(ProcessingBenchBlock.getComponentType()) != null
                    : "Processing state lost: " + block.getId();

            // Same format as a station carried with Pick Up Stations 1.1.0: a native CarriedBlock.
            var carriedHolder = EntityStore.REGISTRY.newHolder();
            carriedHolder.addComponent(CarriedBlock.getComponentType(), new CarriedBlock(block.getId(), holder, null));
            var savedCarry = BsonDocument.parse(EntityStore.REGISTRY.serialize(carriedHolder).toJson());
            var loadedCarry = EntityStore.REGISTRY.getEntityCodec().decode(savedCarry, new ExtraInfo())
                    .getComponent(CarriedBlock.getComponentType());
            assert ChestCarrySystem.isCarryingChest(loadedCarry) : block.getId();
            assert ChestPickupSystem.noun(loadedCarry).equals(ChestPickupSystem.noun(block)) : block.getId();
            assert !ChestPickupSystem.noun(loadedCarry).equals("station") : block.getId();
            assert loadedCarry.getBlockTypeKey().equals(block.getId());
            assert loadedCarry.getCarriedItemId().equals(item.getId()) : "Must display the original station";
            var carriedItem = Item.getAssetMap().getAsset(loadedCarry.getCarriedItemId());
            assert ChestCarrySystem.PLACE_ROOT.equals(
                    carriedItem.getCarryInteractions().get(InteractionType.Secondary)) : block.getId();
            assertBenchState(block.getId() + " carried",
                    loadedCarry.getHolder().getComponent(BenchBlock.getComponentType()), upgrades);
            assert !processing || loadedCarry.getHolder().getComponent(ProcessingBenchBlock.getComponentType()) != null
                    : "Carried processing state lost: " + block.getId();
            roundTrips++;
        }
        assert workbench : "Workbench must be supported";
        return roundTrips;
    }

    static void assertBenchState(String label, BenchBlock bench, ItemStack[] upgrades) {
        assert bench != null : "Bench state lost: " + label;
        assert bench.getTierLevel() == 2 : "Tier lost: " + label + " = " + bench.getTierLevel();
        assert Arrays.equals(bench.getUpgradeItems(), upgrades)
                : "Upgrade items lost: " + label + " = " + Arrays.toString(bench.getUpgradeItems());
    }
}
