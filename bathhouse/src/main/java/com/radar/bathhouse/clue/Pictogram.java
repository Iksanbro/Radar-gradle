package com.radar.bathhouse.clue;

import com.radar.bathhouse.Bathhouse;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Small pictures that a text can have in it: letters of a font of their own, {@code bathhouse:pictograms}. They take the
 * colour of the text. The order is that of the pictures in textures/font/pictograms.png, see tools/gen_textures.py.
 */
public enum Pictogram {
    THERMOMETER, DROP, SMOKE, WALL, FIRE, STONES, ASH, FLUE,
    DOOR, WINDOW, CLOCK, GUEST, BROOM, LADLE, MITT, STAR,
    TICK, CROSS, ARROW, SKULL, FLOWER, BENCH, SNOW, ROOM,
    SIGNAL, LOG, DOT, HOURGLASS;

    public static final ResourceLocation FONT = Bathhouse.id("pictograms");
    /** Private characters: no other font draws anything for them. */
    private static final char FIRST = '\uE000';

    public MutableComponent component() {
        return Component.literal(String.valueOf((char) (FIRST + ordinal()))).withStyle(style -> style.withFont(FONT));
    }
}
