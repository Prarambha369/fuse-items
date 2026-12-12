package dev.prarambha.fuseitems.logic;

public final class FusionMath {
    public enum UseAction {
        NONE, EAT, DRINK, BLOCK, BOW, SPEAR, CROSSBOW, SPYGLASS, TOOT_HORN, BRUSH, BUNDLE
    }

    public record Stats(double attackDamage, double miningSpeed, int durability) {
    }

    public record SplitDurability(int firstDamage, int secondDamage) {
    }

    public record UseSelection(boolean second, UseAction action) {
    }

    private FusionMath() {
    }

    public static Stats combine(Stats first, Stats second, double damageCap) {
        return new Stats(Math.min(damageCap, first.attackDamage + second.attackDamage),
                Math.max(first.miningSpeed, second.miningSpeed),
                Math.max(0, first.durability) + Math.max(0, second.durability));
    }

    public static UseSelection useAction(UseAction first, UseAction second) {
        return second == UseAction.NONE ? new UseSelection(false, first) : new UseSelection(true, second);
    }

    public static SplitDurability split(int fusedDamage, int firstMaxDamage, int secondMaxDamage) {
        int sharedPenalty = Math.max(1, fusedDamage / 2 + 1);
        return new SplitDurability(Math.min(Math.max(0, firstMaxDamage - 1), sharedPenalty),
                Math.min(Math.max(0, secondMaxDamage - 1), sharedPenalty));
    }
}
