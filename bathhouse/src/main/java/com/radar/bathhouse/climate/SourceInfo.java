package com.radar.bathhouse.climate;

import com.radar.bathhouse.stove.ChamberType;
import com.radar.bathhouse.stove.FireboxType;
import com.radar.bathhouse.stove.Flue;
import org.jetbrains.annotations.Nullable;

/**
 * Description of a heat source for the gauge.
 *
 * @param firebox      the stove's firebox, null for single-block appliances
 * @param chamber      what the firebox heats: stones, a boiler, or {@link ChamberType#NONE}
 * @param pipeHeater   an open heater stands on the flue besides
 * @param flue         where its smoke goes
 * @param pull         how well the flue draws: 1, or less if it runs sideways farther than up
 * @param stoneQuality average quality of the stones, 1 (poor) .. 3 (excellent); 0 without stones. Of two heaters, the better one counts
 * @param holds        the room temperature it keeps up, °C
 * @param heating      it warms the room, be it with what is left of its heat
 * @param running      it burns, or has power
 * @param smoky        burns wood without a flue that leads outside: smoke goes into the room
 */
public record SourceInfo(Kind kind, @Nullable FireboxType firebox, ChamberType chamber, boolean pipeHeater, boolean ashPit, Flue.Way flue,
                         double pull, int cladding, int stones, int stoneCapacity, double stoneQuality, double holds, boolean heating,
                         boolean running, boolean smoky) {
    public enum Kind {
        STOVE, STEAM_GENERATOR, WARM_LOUNGER
    }

    public static SourceInfo appliance(Kind kind, double holds, boolean heating, boolean running) {
        return new SourceInfo(kind, null, ChamberType.NONE, false, false, Flue.Way.NONE, 1.0, 0, 0, 0, 0, holds, heating, running, false);
    }

    public boolean woodFired() {
        return firebox != null && firebox.burnsFuel();
    }

    /** An open heater, on the firebox or on its pipe. */
    public boolean openHeater() {
        return chamber == ChamberType.OPEN || pipeHeater;
    }

    /** Stones at least three quarters full and good on average. */
    public boolean goodStones() {
        return goodStones(stones, stoneCapacity, stoneQuality);
    }

    public static boolean goodStones(int stones, int capacity, double quality) {
        return capacity > 0 && stones * 4 >= capacity * 3 && quality >= 2.0;
    }
}
