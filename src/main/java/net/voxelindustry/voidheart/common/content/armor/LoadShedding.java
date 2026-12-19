package net.voxelindustry.voidheart.common.content.armor;

/**
 * How a frame running low keeps itself going: it cuts what it powers one piece at a time, in a fixed order, until it has nothing left to cut and goes limp.
 * The stage follows the charge alone. A worn frame's charge only falls but for what its void intakes breathe in, which never wake a cut module until
 * they have banked enough to keep it awake a while ({@link VoidIntake#released}), so a module once cut stays cut until the frame charges on its base again
 * or its intakes catch up.
 */
public final class LoadShedding
{
    public enum Stage
    {
        FULL,
        /** Everything still runs, but the frame lets its wearer know. */
        LOW,
        /** The wings go first, since flying drinks the most; a wearer in the air sinks as their lift fades. */
        NO_LEVITATION,
        /** Then the walking pylon, whose field others draw on, then the arc conductor and the runes on the frame's mounts. */
        NO_PYLON,
        NO_ARC,
        NO_SPECTRAL,
        NO_NIGHT_VISION,
        NO_EXOSKELETON,
        /** The socketed apparatus stops refilling its shield from the frame. */
        NO_REGEN,
        /** Empty: every module off, the joints locked. */
        LIMP;

        public boolean keeps(ArmorModule module)
        {
            return switch (module)
            {
                case SPECTRAL_LENS -> compareTo(NO_SPECTRAL) < 0;
                case NIGHT_VISION -> compareTo(NO_NIGHT_VISION) < 0;
                case EXOSKELETON_POWER -> compareTo(NO_EXOSKELETON) < 0;
                case LEVITATION -> compareTo(NO_LEVITATION) < 0;
                case WALKING_PYLON -> compareTo(NO_PYLON) < 0;
                case ARC_CONDUCTOR, RUNE_MOUNT, ASSAULT_STAFF -> compareTo(NO_ARC) < 0;
                // The anchor sits in the legs' own power, and goes with it, as the plating does with the joints it hangs from
                case INERTIAL_ANCHOR, ABLATIVE_PLATING -> compareTo(NO_EXOSKELETON) < 0;
                // The batteries and intakes hold and gather charge rather than spend it, so there is nothing to save by cutting them
                case BATTERY_CELL, VOID_INTAKE -> true;
            };
        }

        public boolean regen()
        {
            return compareTo(NO_REGEN) < 0;
        }

        public boolean limp()
        {
            return this == LIMP;
        }

        /**
         * Whether the frame has started cutting, or warning that it will.
         */
        public boolean low()
        {
            return this != FULL;
        }
    }

    private LoadShedding()
    {
    }

    public static Stage stage(long charge, long capacity)
    {
        if (charge <= 0)
            return Stage.LIMP;
        if (capacity <= 0)
            return Stage.FULL;
        double fill = charge / (double) capacity;
        if (fill < ArmorBalance.SHED_REGEN)
            return Stage.NO_REGEN;
        if (fill < ArmorBalance.SHED_EXOSKELETON)
            return Stage.NO_EXOSKELETON;
        if (fill < ArmorBalance.SHED_NIGHT_VISION)
            return Stage.NO_NIGHT_VISION;
        if (fill < ArmorBalance.SHED_SPECTRAL)
            return Stage.NO_SPECTRAL;
        if (fill < ArmorBalance.SHED_ARC)
            return Stage.NO_ARC;
        if (fill < ArmorBalance.SHED_PYLON)
            return Stage.NO_PYLON;
        if (fill < ArmorBalance.SHED_LEVITATION)
            return Stage.NO_LEVITATION;
        if (fill < ArmorBalance.LOW)
            return Stage.LOW;
        return Stage.FULL;
    }
}
