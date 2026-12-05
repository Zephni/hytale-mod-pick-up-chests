package dev.pickupchests;

/** The kinds of block Pick Up Chests & Stuff can lift. Each one has its own server toggle. */
enum PickupKind {
    /** Vanilla furniture chests (the original 1.0 list), single, double and stolen Goblin chests. */
    VANILLA_CHEST("chest", false),
    /** Barrels, crates and other vanilla blocks that use Hytale's standard item container. */
    VANILLA_STORAGE("container", false),
    /** Storage added by other mods that uses Hytale's standard item container. */
    MOD_STORAGE("container", false),
    /** Vanilla workbenches and crafting stations (Hytale's bench component). */
    VANILLA_STATION("station", true),
    /** Workstations added by other mods that use Hytale's bench component. */
    MOD_STATION("station", true);

    private final String noun;
    private final boolean station;

    PickupKind(String noun, boolean station) {
        this.noun = noun;
        this.station = station;
    }

    /** Player-facing word for messages and hints. */
    String noun() {
        return noun;
    }

    boolean isStation() {
        return station;
    }
}
