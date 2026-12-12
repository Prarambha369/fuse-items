package dev.prarambha.fuseitems.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FusionMathTest {
    @Test
    void combinesDamageSpeedAndSharedDurability() {
        FusionMath.Stats result = FusionMath.combine(
                new FusionMath.Stats(8, 2, 250),
                new FusionMath.Stats(16, 5, 400),
                20);

        assertEquals(new FusionMath.Stats(20, 5, 650), result);
        assertEquals(0, FusionMath.combine(
                new FusionMath.Stats(0, 0, 0),
                new FusionMath.Stats(0, 0, 0),
                20).durability());
    }

    @Test
    void secondPartUseActionWins() {
        assertEquals(new FusionMath.UseSelection(true, FusionMath.UseAction.BOW),
                FusionMath.useAction(FusionMath.UseAction.BLOCK, FusionMath.UseAction.BOW));
        assertEquals(new FusionMath.UseSelection(false, FusionMath.UseAction.BLOCK),
                FusionMath.useAction(FusionMath.UseAction.BLOCK, FusionMath.UseAction.NONE));
    }

    @Test
    void splitReturnsBothPartsWithBoundedDamage() {
        assertEquals(new FusionMath.SplitDurability(25, 16), FusionMath.split(40, 12, 3, 100, 200));
        assertEquals(new FusionMath.SplitDurability(9, 9), FusionMath.split(999, 2, 3, 10, 10));
        assertEquals(new FusionMath.SplitDurability(0, 0), FusionMath.split(0, 0, 0, 0, 0));
    }
}
