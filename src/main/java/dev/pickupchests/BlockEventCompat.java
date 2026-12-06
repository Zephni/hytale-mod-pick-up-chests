package dev.pickupchests;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.joml.Vector3i;

/**
 * Builds block events on both Hytale 0.7.x and 0.8.x.
 * 0.8 added a leading ChunkGrid argument to the UseBlockEvent.Pre and BreakBlockEvent constructors;
 * the world's ChunkStore is the main ChunkGrid there. The constructor is resolved once per class.
 */
final class BlockEventCompat {
    private static final String CHUNK_GRID = "com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid";
    private static final Constructor USE_PRE = resolve(UseBlockEvent.Pre.class,
            InteractionType.class, InteractionContext.class, Vector3i.class, BlockType.class);
    private static final Constructor BREAK = resolve(BreakBlockEvent.class,
            ItemStack.class, Vector3i.class, BlockType.class);

    private BlockEventCompat() {
    }

    static UseBlockEvent.Pre usePre(ChunkStore chunks, InteractionType type, InteractionContext context,
                                    Vector3i target, BlockType blockType) {
        return (UseBlockEvent.Pre) USE_PRE.create(chunks, type, context, target, blockType);
    }

    static BreakBlockEvent breakBlock(ChunkStore chunks, ItemStack heldItem, Vector3i target, BlockType blockType) {
        return (BreakBlockEvent) BREAK.create(chunks, heldItem, target, blockType);
    }

    /** True when the running server uses the 0.8+ constructors. */
    static boolean usesChunkGrid() {
        return USE_PRE.withChunkGrid() && BREAK.withChunkGrid();
    }

    private static Constructor resolve(Class<?> owner, Class<?>... legacyParameters) {
        var lookup = MethodHandles.publicLookup();
        try {
            Class<?> chunkGrid = Class.forName(CHUNK_GRID, false, owner.getClassLoader());
            var parameters = new Class<?>[legacyParameters.length + 1];
            parameters[0] = chunkGrid;
            System.arraycopy(legacyParameters, 0, parameters, 1, legacyParameters.length);
            return new Constructor(lookup.findConstructor(owner, MethodType.methodType(void.class, parameters)), true);
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException modernMissing) {
            try {
                return new Constructor(lookup.findConstructor(owner,
                        MethodType.methodType(void.class, legacyParameters)), false);
            } catch (NoSuchMethodException | IllegalAccessException legacyMissing) {
                var failure = new IllegalStateException("Unsupported Hytale server: no known "
                        + owner.getSimpleName() + " constructor", legacyMissing);
                failure.addSuppressed(modernMissing);
                throw failure;
            }
        }
    }

    private record Constructor(MethodHandle handle, boolean withChunkGrid) {
        Object create(ChunkStore chunks, Object... legacyArguments) {
            try {
                if (!withChunkGrid) {
                    return handle.invokeWithArguments(legacyArguments);
                }
                var arguments = new Object[legacyArguments.length + 1];
                arguments[0] = chunks;
                System.arraycopy(legacyArguments, 0, arguments, 1, legacyArguments.length);
                return handle.invokeWithArguments(arguments);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }
    }
}