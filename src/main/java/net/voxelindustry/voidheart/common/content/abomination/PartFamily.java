package net.voxelindustry.voidheart.common.content.abomination;

/**
 * A family of parts, taught together by one research. Within it, each part shows at the organ once its reagent has been held.
 */
public enum PartFamily
{
    LIMBS("sinew_and_joint"),
    WEAPONS("tooth_and_talon"),
    CARRIAGE("burden_and_hand"),
    SENSES("watchful_flesh"),
    /** A strain of the Glebe grafted into the body. */
    GROWTH("living_sod");

    private final String research;

    PartFamily(String research)
    {
        this.research = research;
    }

    /** The path of the research that teaches the family, in the mod's namespace. */
    public String research()
    {
        return research;
    }
}
