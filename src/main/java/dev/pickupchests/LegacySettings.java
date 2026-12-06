package dev.pickupchests;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

/** Readers for the 1.1.0 settings files, used once to migrate into PickUpSettings.json. */
final class LegacySettings {
    private LegacySettings() {
    }

    /** Pick Up Chests 1.1.0: ContainerSupport.json in this plugin's data folder. */
    static final class ContainerSupport {
        static final BuilderCodec<ContainerSupport> CODEC = BuilderCodec
                .builder(ContainerSupport.class, ContainerSupport::new)
                .append(new KeyedCodec<>("AllContainers", Codec.BOOLEAN),
                        (s, v) -> s.allContainers = v, s -> s.allContainers).add()
                .append(new KeyedCodec<>("BlockedIds", Codec.STRING_ARRAY),
                        (s, v) -> s.blockedIds = v == null ? new String[0] : v, s -> s.blockedIds).add()
                .build();
        boolean allContainers = true;
        String[] blockedIds = new String[0];
    }

    /** Pick Up Stations 1.1.0: StationSupport.json in that plugin's data folder. */
    static final class StationSupport {
        static final BuilderCodec<StationSupport> CODEC = BuilderCodec
                .builder(StationSupport.class, StationSupport::new)
                .append(new KeyedCodec<>("BenchPrefixOnly", Codec.BOOLEAN),
                        (s, v) -> s.benchPrefixOnly = v, s -> s.benchPrefixOnly).add()
                .append(new KeyedCodec<>("BlockedIds", Codec.STRING_ARRAY),
                        (s, v) -> s.blockedIds = v == null ? new String[0] : v, s -> s.blockedIds).add()
                .build();
        boolean benchPrefixOnly;
        String[] blockedIds = new String[0];
    }
}
