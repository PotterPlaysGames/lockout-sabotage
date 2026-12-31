package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.network.chat.Component;

import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

/** The settings that can be changed in the game, and what each one allows. */
public enum Setting {
    GOALS_PER_SABOTAGE("goals_per_sabotage", Kind.NUMBER, 1, 12,
            config -> config.goalsPerSabotage, (config, value) -> config.goalsPerSabotage = value),
    /** 0 means no limit. */
    MAX_SABOTAGES("max_sabotages", Kind.NUMBER, 0, 12,
            config -> config.maxSabotagesPerTeam, (config, value) -> config.maxSabotagesPerTeam = value),
    SECONDS_TO_CHOOSE("seconds_to_choose", Kind.NUMBER, 5, 60,
            config -> config.secondsToChoose, (config, value) -> config.secondsToChoose = value),
    CHOICES("choices", Kind.NUMBER, 1, SabotageConfig.MAX_CHOICES,
            config -> config.choices, (config, value) -> config.choices = value),
    /** The position in the {@link Target} enum. */
    TARGET("target", Kind.CHOICE, 0, Target.values().length - 1,
            config -> config.target.ordinal(), (config, value) -> config.target = Target.values()[value]),
    /** 1 for on, 0 for off. */
    AVOID_CLASHES("avoid_clashes", Kind.SWITCH, 0, 1,
            config -> config.avoidClashes ? 1 : 0, (config, value) -> config.avoidClashes = value == 1),
    MYSTERY_BOX("mystery_box", Kind.SWITCH, 0, 1,
            config -> config.mysteryBox ? 1 : 0, (config, value) -> config.mysteryBox = value == 1),
    /** The position in the {@link Escape} enum. */
    ESCAPE("escape", Kind.CHOICE, 0, Escape.values().length - 1,
            config -> config.escape.ordinal(), (config, value) -> config.escape = Escape.values()[value]),
    /** In percent. 0 means never. */
    HIDDEN_SQUARE_CHANCE("hidden_square_chance", Kind.NUMBER, 0, 100,
            config -> config.hiddenSquareChance, (config, value) -> config.hiddenSquareChance = value),
    /** Shown next to the Vampire handicap. */
    VAMPIRE_KILLS("vampire_kills", Kind.SWITCH, 0, 1,
            config -> config.vampireKills ? 1 : 0, (config, value) -> config.vampireKills = value == 1),
    /** For Bingo's Inventory mode. */
    STEALING("stealing", Kind.SWITCH, 0, 1,
            config -> config.stealing ? 1 : 0, (config, value) -> config.stealing = value == 1),
    /** For Bingo's Replace Goals. */
    HIDDEN_SQUARE_RETURNS("hidden_square_returns", Kind.SWITCH, 0, 1,
            config -> config.hiddenSquareReturns ? 1 : 0, (config, value) -> config.hiddenSquareReturns = value == 1),
    /** The position in the {@link WorkDifficulty} enum. */
    WORK_DIFFICULTY("work_difficulty", Kind.CHOICE, 0, WorkDifficulty.values().length - 1,
            config -> config.workDifficulty.ordinal(),
            (config, value) -> config.workDifficulty = WorkDifficulty.values()[value]),
    /** For playing without Lockout, or alone. */
    LINE_BONUS("line_bonus", Kind.SWITCH, 0, 1,
            config -> config.lineBonus ? 1 : 0, (config, value) -> config.lineBonus = value == 1),
    /** For Bingo's Hidden Items mode. */
    SECRET_HANDICAPS("secret_handicaps", Kind.SWITCH, 0, 1,
            config -> config.secretHandicaps ? 1 : 0, (config, value) -> config.secretHandicaps = value == 1),
    /** For Bingo's Consume Items mode. */
    SINGLE_USE("single_use", Kind.SWITCH, 0, 1,
            config -> config.singleUse ? 1 : 0, (config, value) -> config.singleUse = value == 1),
    /** The position in the {@link WhenToPlay} enum. New settings go below it, because older versions go by the order. */
    SABOTAGES("sabotages", Kind.CHOICE, 0, WhenToPlay.values().length - 1,
            config -> config.sabotages.ordinal(), (config, value) -> config.sabotages = WhenToPlay.values()[value]);

    public enum Kind {
        /** On or off. */
        SWITCH,
        /** One of a few named options. */
        CHOICE,
        NUMBER
    }

    /**
     * Everything that can make a setting do nothing.
     *
     * @param choices      the value of {@link #CHOICES}
     * @param hiddenSquare the value of {@link #HIDDEN_SQUARE_CHANCE}
     * @param vampires     whether the Vampire handicap can be picked
     * @param stacking     whether Handicap lets players have more than one
     * @param modes        which of Bingo's modes are on
     * @param inventory    whether Bingo's Inventory mode is on
     * @param replaceGoals whether Bingo's Replace Goals is on
     * @param workItOff    whether {@link #ESCAPE} is set to {@link Escape#WORK_IT_OFF}
     */
    public record Situation(int choices, int hiddenSquare, boolean vampires, boolean stacking, BingoModes modes,
                            boolean inventory, boolean replaceGoals, boolean workItOff) {
    }

    private static final String TEXTS = "lockoutsabotage.settings.";
    public static final String VAMPIRE = "vampire";

    public final String id;
    public final Kind kind;
    public final int min;
    public final int max;
    private final ToIntFunction<SabotageConfig> getter;
    private final ObjIntConsumer<SabotageConfig> setter;

    Setting(String id, Kind kind, int min, int max, ToIntFunction<SabotageConfig> getter, ObjIntConsumer<SabotageConfig> setter) {
        this.id = id;
        this.kind = kind;
        this.min = min;
        this.max = max;
        this.getter = getter;
        this.setter = setter;
    }

    /** @return null if there is no such setting */
    public static Setting byId(String id) {
        for (Setting setting : values()) {
            if (setting.id.equals(id)) {
                return setting;
            }
        }
        return null;
    }

    /** False if another setting makes this one do nothing, so there is no point in changing it. */
    public boolean isUseful(Situation now) {
        return switch (this) {
            case MYSTERY_BOX -> now.choices() > 1; // it takes the place of the last choice, so there has to be another
            case AVOID_CLASHES -> now.stacking();
            case VAMPIRE_KILLS -> now.vampires();
            case STEALING -> now.inventory() && (now.modes().lockout() || now.modes().alone());
            case HIDDEN_SQUARE_RETURNS -> now.replaceGoals() && now.hiddenSquare() > 0;
            case WORK_DIFFICULTY -> now.workItOff();
            // Replace Goals takes squares away as soon as they are scored, so a line is never full
            case LINE_BONUS -> (!now.modes().lockout() || now.modes().alone()) && !now.replaceGoals();
            case SECRET_HANDICAPS -> now.modes().hiddenItems();
            case SINGLE_USE -> now.modes().consumeItems();
            default -> true;
        };
    }

    /** The next value for a button. Numbers stop at both ends, anything else goes round. */
    public int step(int value, boolean up) {
        if (kind != Kind.NUMBER) {
            return value == max ? min : value + 1;
        }
        if (this == MAX_SABOTAGES) {
            // "No limit" is stored as 0, but belongs after the highest number
            int position = Math.clamp((value == 0 ? max + 1 : value) + (up ? 1 : -1), 1, max + 1);
            return position > max ? 0 : position;
        }
        int size = this == HIDDEN_SQUARE_CHANCE ? 10 : 1;
        int next = up ? (value / size + 1) * size : (int) (Math.ceil((double) value / size) - 1) * size;
        return Math.clamp(next, min, max);
    }

    public Component displayName() {
        return Component.translatable(TEXTS + id);
    }

    public Component displayValue(int value) {
        if (kind == Kind.CHOICE) {
            return Component.translatable(TEXTS + id + "." + value);
        }
        if (value == 0 && (this == MAX_SABOTAGES || this == HIDDEN_SQUARE_CHANCE)) {
            return Component.translatable(TEXTS + id + ".none");
        }
        if (value == 1 && this == GOALS_PER_SABOTAGE) {
            return Component.translatable(TEXTS + id + ".one");
        }
        return Component.translatable(TEXTS + id + ".value", value);
    }

    /** What it does, or why it does nothing right now. */
    public Component tip(Situation now) {
        return Component.translatable(TEXTS + id + (isUseful(now) ? ".tip" : ".blocked.tip"));
    }

    public int get(SabotageConfig config) {
        return getter.applyAsInt(config);
    }

    /** @return false if the value is not allowed */
    public boolean set(SabotageConfig config, int value) {
        if (value < min || value > max) {
            return false;
        }
        setter.accept(config, value);
        return true;
    }
}
