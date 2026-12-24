package com.radar.bathhouse.board;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * What stands on a bath board at the moment.
 *
 * @param number of this page, from 0 on
 * @param count  of all pages
 */
public record BoardPage(Component title, List<Line> lines, int number, int count) {
    public static final BoardPage BLANK = new BoardPage(CommonComponents.EMPTY, List.of(), 0, 0);

    public static final Codec<BoardPage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("title").forGetter(BoardPage::title),
            Line.CODEC.listOf().fieldOf("lines").forGetter(BoardPage::lines),
            Codec.INT.fieldOf("number").forGetter(BoardPage::number),
            Codec.INT.fieldOf("count").forGetter(BoardPage::count)
    ).apply(instance, BoardPage::new));

    /** Something at the left edge and what belongs to it at the right edge; or a sentence, which may take several rows. */
    public record Line(Component left, Component right) {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ComponentSerialization.CODEC.fieldOf("left").forGetter(Line::left),
                ComponentSerialization.CODEC.optionalFieldOf("right", CommonComponents.EMPTY).forGetter(Line::right)
        ).apply(instance, Line::new));

        public static Line sentence(Component text) {
            return new Line(text, CommonComponents.EMPTY);
        }

        public boolean isSentence() {
            return right.equals(CommonComponents.EMPTY);
        }
    }

    /** Pages of a steam lodge that is still too dry, to show what a board looks like where there is no bath to write about. */
    public static List<BoardPage> samples() {
        return BoardWriter.samples();
    }

    public boolean isBlank() {
        return count == 0;
    }

    /** Whether this is the same page, whatever the numbers on it are by now. */
    public boolean isSamePage(BoardPage other) {
        return number == other.number && count == other.count && title.getString().equals(other.title.getString());
    }
}
