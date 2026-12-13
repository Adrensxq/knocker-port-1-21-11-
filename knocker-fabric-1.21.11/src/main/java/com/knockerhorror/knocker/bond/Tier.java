package com.knockerhorror.knocker.bond;

/** Уровни привязанности: 0 Незнакомец, 1 Наблюдение, 2 Близость, 3 Одержимость. */
public final class Tier {
    private Tier() {}

    public static final int MAX_BOND = 500;
    public static final String[] COLORS = {"§7", "§6", "§d", "§4"};
    public static final String[] NAMES = {"Незнакомец", "Наблюдение", "Близость", "Одержимость"};
    public static final String[] LABELS = {
            "Незнакомец. Он ещё не знает тебя.",
            "Наблюдение. Он тебя заметил.",
            "Близость. Он что-то к тебе чувствует.",
            "Одержимость. Он никогда тебя не отпустит."
    };

    public static int of(int bond) {
        if (bond >= 400) return 3;
        if (bond >= 250) return 2;
        if (bond >= 100) return 1;
        return 0;
    }

    public static String color(int tier) { return COLORS[Math.max(0, Math.min(3, tier))]; }
}
