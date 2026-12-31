package com.radar.bathhouse.registry;

import com.radar.bathhouse.Bathhouse;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Wooden surfaces: required for steam lodges and ember rooms. */
    public static final TagKey<Block> BATH_WOOD = TagKey.create(Registries.BLOCK, Bathhouse.id("bath_wood"));
    /** Stone, marble-like and tiled surfaces: required for mist baths. */
    public static final TagKey<Block> BATH_STONE = TagKey.create(Registries.BLOCK, Bathhouse.id("bath_stone"));
    /** Marble-like surfaces (calcite, quartz, white concrete…) for a proper mist hall. */
    public static final TagKey<Block> BATH_MARBLE = TagKey.create(Registries.BLOCK, Bathhouse.id("bath_marble"));
    /** Glass leaks heat quickly. */
    public static final TagKey<Block> BATH_GLASS = TagKey.create(Registries.BLOCK, Bathhouse.id("bath_glass"));
    /** Everything that keeps the heat in when it is laid against a wall; as an inner wall it is neither wood nor stone. */
    public static final TagKey<Block> BATH_INSULATION = TagKey.create(Registries.BLOCK, Bathhouse.id("bath_insulation"));
    /** How well: wool best, then hay and the like, then leaves and the like. */
    public static final TagKey<Block> INSULATION_EXCELLENT = TagKey.create(Registries.BLOCK, Bathhouse.id("insulation/excellent"));
    public static final TagKey<Block> INSULATION_GOOD = TagKey.create(Registries.BLOCK, Bathhouse.id("insulation/good"));
    public static final TagKey<Block> INSULATION_FAIR = TagKey.create(Registries.BLOCK, Bathhouse.id("insulation/fair"));

    private static volatile int epoch;

    private ModTags() {
    }

    /** Changes whenever tags are (re)loaded: whatever was remembered about them before is out of date then. */
    public static int epoch() {
        return epoch;
    }

    public static void onTagsLoaded() {
        epoch = epoch + 1;
    }
}
