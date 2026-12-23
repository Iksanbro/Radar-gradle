package com.radar.bathhouse.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** The game draws every line of a tooltip as it is, however long; the sentences of this mod are wrapped here. */
public final class Tooltips {
    private static final int LINE_LENGTH = 44;

    private Tooltips() {
    }

    public static void add(List<Component> tooltip, ChatFormatting color, String key, Object... args) {
        StringBuilder line = new StringBuilder();
        for (String word : Component.translatable(key, args).getString().split(" ")) {
            boolean dash = word.equals("—"); // never starts a line
            if (!line.isEmpty()) {
                if (line.length() + 1 + word.length() > LINE_LENGTH && !dash) {
                    tooltip.add(Component.literal(line.toString()).withStyle(color));
                    line.setLength(0);
                } else {
                    line.append(' ');
                }
            }
            line.append(word);
        }
        tooltip.add(Component.literal(line.toString()).withStyle(color));
    }
}
