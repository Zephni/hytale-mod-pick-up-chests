package dev.pickupchests;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.modules.i18n.I18nModule;
import com.hypixel.hytale.server.core.modules.interaction.components.CarriedBlock;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Player-facing names for the blocks this mod handles. Messages name the actual block: its in-game display
 * name when the game has a translation for it (the client shows it in the player's language), otherwise a
 * specific type word taken from the item id ("barrel", "workbench", "furnace"), never "station/chest".
 */
final class PickupNames {
    /** Workstations whose name is not "<word> bench". Keys are the part after {@code Bench_}. */
    private static final Map<String, String> STATION_WORDS = Map.ofEntries(
            Map.entry("workbench", "workbench"),
            Map.entry("furnace", "furnace"),
            Map.entry("campfire", "campfire"),
            Map.entry("loom", "loom"),
            Map.entry("tannery", "tannery"),
            Map.entry("trough", "trough"),
            Map.entry("armory", "armory"),
            Map.entry("anvil", "anvil"),
            Map.entry("builders", "builder's bench"));

    /** Storage words, checked against each part of the id in this order. */
    private static final List<String> STORAGE_WORDS = List.of(
            "chest", "barrel", "crate", "sack", "basket", "coffin", "cabinet", "wardrobe", "drawers",
            "drawer", "dresser", "cupboard", "locker", "bookshelf", "shelf", "safe", "vault", "trunk",
            "urn", "pot", "jar", "box", "bin", "bag");

    private PickupNames() {
    }

    /** Display name of a block as a chat message part. */
    static Message name(BlockType blockType) {
        var item = blockType == null ? null : blockType.getItem();
        if (item != null && hasTranslation(item.getTranslationKey())) {
            return Message.translation(item.getTranslationKey());
        }
        return Message.raw(typeWord(blockType));
    }

    static Message name(CarriedBlock carried) {
        return name(carriedType(carried));
    }

    static BlockType carriedType(CarriedBlock carried) {
        return carried == null || carried.getBlockTypeKey() == null ? null
                : BlockType.getAssetMap().getAsset(carried.getBlockTypeKey());
    }

    /** English text of a message built here, for logs and tests (translations resolved in en-US). */
    static String plain(Message message) {
        var text = new StringBuilder();
        if (message.getRawText() != null) {
            text.append(message.getRawText());
        } else if (message.getMessageId() != null) {
            var resolved = lookup(message.getMessageId());
            text.append(resolved == null ? message.getMessageId() : resolved);
        }
        for (var child : message.getChildren()) {
            text.append(plain(child));
        }
        return text.toString();
    }

    /** Specific lower-case type word for a block ("chest", "barrel", "workbench"). */
    static String typeWord(BlockType blockType) {
        if (blockType == null) {
            return "block";
        }
        var item = blockType.getItem();
        var word = typeWord(item != null ? item.getId() : blockType.getId());
        if (word != null) {
            return word;
        }
        var kind = PickupRules.classify(blockType);
        return kind != null && kind.isStation() ? "workstation" : "container";
    }

    /** Type word for an item or block id; null when the id has no recognisable word. */
    static String typeWord(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        if (id.startsWith(FilledChestItems.PREFIX)) {
            id = id.substring(FilledChestItems.PREFIX.length());
        }
        if (id.startsWith("Bench_")) {
            var rest = id.substring("Bench_".length());
            var first = rest.split("_")[0];
            var special = STATION_WORDS.get(first.toLowerCase(Locale.ROOT));
            if (special != null) {
                return special;
            }
            var words = splitCamel(first);
            return words.isEmpty() ? "workbench" : words + " bench";
        }
        var parts = id.split("_");
        for (var word : STORAGE_WORDS) {
            for (var part : parts) {
                var lower = part.toLowerCase(Locale.ROOT);
                if (lower.equals(word) || (word.equals("chest") && lower.startsWith("chest"))) {
                    return word;
                }
            }
        }
        for (var part : parts) {
            var lower = part.toLowerCase(Locale.ROOT);
            if (lower.equals("workbench")) {
                return "workbench";
            }
            if (STATION_WORDS.containsKey(lower)) {
                return STATION_WORDS.get(lower);
            }
            if (lower.equals("bench") || lower.equals("table") || lower.equals("station")) {
                // e.g. Furniture_Tinkering_Bench -> "tinkering bench"
                int at = java.util.Arrays.asList(parts).indexOf(part);
                return at > 0 ? splitCamel(parts[at - 1]) + " " + lower : lower;
            }
        }
        return null;
    }

    private static String splitCamel(String text) {
        return text.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT).trim();
    }

    private static boolean hasTranslation(String key) {
        return lookup(key) != null;
    }

    private static String lookup(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        try {
            var i18n = I18nModule.get();
            return i18n == null ? null : i18n.getMessage(I18nModule.DEFAULT_LANGUAGE, key);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** Settings label for a pickup type, as shown in /pickupchests ("vanilla stations"). */
    static String category(PickupKind kind) {
        return switch (kind) {
            case VANILLA_CHEST -> "vanilla chests";
            case VANILLA_STORAGE -> "vanilla storage";
            case MOD_STORAGE -> "mod storage";
            case VANILLA_STATION -> "vanilla stations";
            case MOD_STATION -> "mod stations";
        };
    }

    /** Joins strings and message parts into one chat message. */
    static Message text(Object... parts) {
        var messages = new Message[parts.length];
        for (int i = 0; i < parts.length; i++) {
            messages[i] = parts[i] instanceof Message message ? message : Message.raw(String.valueOf(parts[i]));
        }
        return Message.join(messages);
    }
}
