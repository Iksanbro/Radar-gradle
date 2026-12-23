package com.radar.bathhouse.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What every player can set for themselves. */
final class ClientConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.DoubleValue HAZE;
    static final ModConfigSpec.BooleanValue FOG;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        HAZE = b.comment("How many puffs of smoke and steam hang in the air of a room. 0 = none, 1 = normal.")
                .defineInRange("haze", 1.0, 0.0, 2.0);
        FOG = b.comment("Whether one sees less far inside a room full of smoke or steam.")
                .define("fog", true);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
