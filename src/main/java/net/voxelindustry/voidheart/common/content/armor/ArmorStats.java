package net.voxelindustry.voidheart.common.content.armor;

/**
 * What a frame gives with its working modules in place.
 *
 * @param runeReserve     what its rune mounts and Assault Staff add to the capacity, sized to the runes set in them
 * @param intakes         how many void intakes it breathes charge in through while worn
 * @param ablativePlating the frame pays from its charge for what its wearer would lose past a little health a second
 */
public record ArmorStats(int batteries, boolean nightVision, boolean spectralLens, int exoskeletons, boolean levitation, boolean inertialAnchor,
                         boolean arcConductor, boolean walkingPylon, long runeReserve, int intakes, boolean ablativePlating)
{
    public ArmorStats(int batteries, boolean nightVision, boolean spectralLens, int exoskeletons, boolean levitation, boolean inertialAnchor,
                      boolean arcConductor, boolean walkingPylon, long runeReserve)
    {
        this(batteries, nightVision, spectralLens, exoskeletons, levitation, inertialAnchor, arcConductor, walkingPylon, runeReserve, 0);
    }

    public ArmorStats(int batteries, boolean nightVision, boolean spectralLens, int exoskeletons, boolean levitation, boolean inertialAnchor,
                      boolean arcConductor, boolean walkingPylon, long runeReserve, int intakes)
    {
        this(batteries, nightVision, spectralLens, exoskeletons, levitation, inertialAnchor, arcConductor, walkingPylon, runeReserve, intakes, false);
    }

    public ArmorStats(int batteries, boolean nightVision, boolean spectralLens, int exoskeletons, boolean levitation)
    {
        this(batteries, nightVision, spectralLens, exoskeletons, levitation, false, false, false);
    }

    public ArmorStats(int batteries, boolean nightVision, boolean spectralLens, int exoskeletons, boolean levitation, boolean inertialAnchor,
                      boolean arcConductor, boolean walkingPylon)
    {
        this(batteries, nightVision, spectralLens, exoskeletons, levitation, inertialAnchor, arcConductor, walkingPylon, 0);
    }

    public boolean exoskeleton()
    {
        return exoskeletons > 0;
    }

    public long capacity()
    {
        return sortieCapacity() + moduleReserve();
    }

    /**
     * What the frame and its batteries hold, which the steady drain of a fight spends.
     */
    public long sortieCapacity()
    {
        return ArmorBalance.FRAME_CAPACITY + batteries * ArmorBalance.BATTERY_CAPACITY;
    }

    /**
     * What the active modules add to the capacity for their own use: wings, walking pylon, arc, anchor, plating and the runes on the mounts.
     */
    public long moduleReserve()
    {
        long reserve = runeReserve;
        if (levitation)
            reserve += ArmorBalance.LEVITATION_RESERVE;
        if (walkingPylon)
            reserve += ArmorBalance.WALKING_PYLON_RESERVE;
        if (arcConductor)
            reserve += ArmorBalance.ARC_RESERVE;
        if (inertialAnchor)
            reserve += ArmorBalance.ANCHOR_RESERVE;
        if (ablativePlating)
            reserve += ArmorBalance.PLATING_RESERVE;
        return reserve;
    }

    /**
     * What a fight costs a tick on average, every module working.
     */
    public long fightDrain()
    {
        return fightDrain(UnderFrame.NONE);
    }

    /**
     * What a fight costs a tick on average over this armour, whose helmet may run the sights for less and whose limbs may carry some of the walking.
     */
    public long fightDrain(UnderFrame under)
    {
        long moving = ArmorBalance.FIGHT_DRAIN - ArmorBalance.STANDING_DRAIN;
        long drain = ArmorBalance.STANDING_DRAIN + ArmorBalance.GUARD_FIGHT_DRAIN + Math.round(moving * under.walkShare());
        drain += exoskeletons * ArmorBalance.EXOSKELETON_FIGHT_DRAIN;
        if (nightVision)
            drain += under.nightVisionDrain(ArmorBalance.NIGHT_VISION_DRAIN);
        if (spectralLens)
            drain += under.spectralDrain(ArmorBalance.SPECTRAL_FIGHT_DRAIN);
        return drain;
    }

    /**
     * How many minutes of fighting a full charge lasts, rounded down to the half minute. The active modules' reserves pay for their own use, so they are
     * left out, as that use is.
     */
    public float sortieMinutes()
    {
        return sortieMinutes(UnderFrame.NONE);
    }

    /** How many minutes of fighting a full charge lasts over this armour. */
    public float sortieMinutes(UnderFrame under)
    {
        float minutes = sortieCapacity() / (float) fightDrain(under) / 1200F;
        return (float) Math.floor(minutes * 2) / 2;
    }

    /**
     * How many minutes a full charge keeps the wearer in the air before the frame cuts its wings, rounded down to the half minute. Counted with every
     * fitted sight and walking pylon on, so it never promises more than the frame gives. Zero without wings.
     */
    public float flightMinutes()
    {
        if (!levitation)
            return 0;
        long drain = ArmorBalance.STANDING_DRAIN + exoskeletons * ArmorBalance.EXOSKELETON_DRAIN + ArmorBalance.LEVITATION_DRAIN;
        if (nightVision)
            drain += ArmorBalance.NIGHT_VISION_DRAIN;
        if (spectralLens)
            drain += ArmorBalance.SPECTRAL_DRAIN;
        if (walkingPylon)
            drain += ArmorBalance.WALKING_PYLON_DRAIN;
        // The wings are cut at a share of the whole capacity, and the arc's, the anchor's, the plating's and the runes' reserves are left for their own use, as on a sortie
        long kept = moduleReserve() - ArmorBalance.LEVITATION_RESERVE - (walkingPylon ? ArmorBalance.WALKING_PYLON_RESERVE : 0);
        float minutes = Math.max(0, capacity() * (1 - (float) ArmorBalance.SHED_LEVITATION) - kept) / drain / 1200F;
        return (float) Math.floor(minutes * 2) / 2;
    }

    public float speedBonus()
    {
        return ArmorBalance.FRAME_SPEED + exoskeletons * ArmorBalance.EXOSKELETON_SPEED;
    }

    public float jumpBlocks()
    {
        return exoskeletons == 0 ? ArmorBalance.FRAME_JUMP : ArmorBalance.EXOSKELETON_JUMP + (exoskeletons - 1) * ArmorBalance.EXTRA_EXOSKELETON_JUMP;
    }

    public float hitBonus()
    {
        return exoskeletons * ArmorBalance.EXOSKELETON_HIT;
    }
}
