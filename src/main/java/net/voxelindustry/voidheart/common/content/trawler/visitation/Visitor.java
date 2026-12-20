package net.voxelindustry.voidheart.common.content.trawler.visitation;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;

import java.util.Arrays;
import java.util.List;

/**
 * Each kind of creature a visitation brings: its power's head, or one of its followers, the shallowest bubble it comes to, how often it is drawn and
 * how many come together. Pure, so it is unit tested; {@link Visitations#type} turns one into its entity.
 */
public enum Visitor implements StringRepresentable
{
    GLUTTON("glutton", Visitation.FLESH, true, 1, 0, 1),
    LESSER_SHOGGOTH("lesser_shoggoth", Visitation.FLESH, false, 1, 10, 1),
    GYRE("gyre", Visitation.BROOD, true, 1, 0, 1),
    EYE_MAW("eye_maw", Visitation.BROOD, false, 1, 10, 3),
    LARGE_EYE_MAW("large_eye_maw", Visitation.BROOD, false, 3, 4, 1),
    VOTARY("votary", Visitation.VEILED, true, 1, 0, 1),
    FALLEN_GUARD("fallen_guard", Visitation.VEILED, false, 1, 10, 1),
    FALLEN_HALLEBARDIER("fallen_hallebardier", Visitation.VEILED, false, 2, 6, 1),
    FALLEN_KNIGHT("fallen_knight", Visitation.VEILED, false, 3, 3, 1),
    USHER("usher", Visitation.DARK, true, 1, 0, 1),
    WRAITH("wraith", Visitation.DARK, false, 1, 10, 1),
    WRAITH_SCARAB("wraith_scarab", Visitation.DARK, false, 2, 6, 2),
    WRAITH_BEAST("wraith_beast", Visitation.DARK, false, 3, 2, 1);

    public static final Codec<Visitor> CODEC = StringRepresentable.fromEnum(Visitor::values);

    private final String name;
    public final Visitation power;
    public final boolean head;
    /** The shallowest bubble it comes to. */
    public final int depth;
    public final int weight;
    /** How many come together, a flock's members each counting as a follower. */
    public final int group;

    Visitor(String name, Visitation power, boolean head, int depth, int weight, int group)
    {
        this.name = name;
        this.power = power;
        this.head = head;
        this.depth = depth;
        this.weight = weight;
        this.group = group;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }

    public static List<Visitor> followersOf(Visitation power)
    {
        return Arrays.stream(values()).filter(visitor -> visitor.power == power && !visitor.head).toList();
    }

    /** A head is one of its kind as it stands, never made more of. */
    public boolean canBeElite()
    {
        return !head;
    }

    /** @return the traits it may be gifted as an elite */
    public List<EliteAffix> gifts()
    {
        return EliteAffix.GIFTS;
    }
}
