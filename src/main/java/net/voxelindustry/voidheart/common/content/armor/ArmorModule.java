package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * A piece set in one of the frame's grids. Batteries fit any grid, so every cell given to one is a cell taken from a capability.
 *
 * @param restsOn the module this one must touch along an edge to be set, and to work
 * @param limit   how many a frame takes; one for a unique module
 */
public enum ArmorModule implements StringRepresentable
{
    BATTERY_CELL(ComponentShape.of("##", "##"), EnumSet.allOf(ArmorGridKind.class), null, false, 0xD4415E),
    NIGHT_VISION(ComponentShape.of("##"), EnumSet.of(ArmorGridKind.HELM), null, true, 0x36C5B0),
    SPECTRAL_LENS(ComponentShape.of("##", "#."), EnumSet.of(ArmorGridKind.HELM), "night_vision", true, 0xD6C9F5),
    // Stacks: each one fitted adds its boost again, as far as the limbs have room
    EXOSKELETON_POWER(ComponentShape.of("##", "##", "##"), EnumSet.of(ArmorGridKind.LIMBS), null, false, 0xE8C46A),
    // Two shoulder blades and the spine between them, sitting above the socket
    LEVITATION(ComponentShape.of("#.#", "###"), EnumSet.of(ArmorGridKind.CORE), null, true, 0xE4D8FF),
    // A weight in the soles: two cells, small enough to share the limbs with exoskeleton power
    INERTIAL_ANCHOR(ComponentShape.of("##"), EnumSet.of(ArmorGridKind.LIMBS), null, true, 0x7FB8FF),
    // A zigzag down the arm, as the arc runs
    ARC_CONDUCTOR(ComponentShape.of("#.", "##", ".#"), EnumSet.of(ArmorGridKind.LIMBS), null, true, 0xC9B2FF),
    // A pylon's bundle in miniature: a crown of three over its stem
    WALKING_PYLON(ComponentShape.of("###", ".#."), EnumSet.of(ArmorGridKind.CORE), null, true, 0x9EECFF),
    // A slate clamped to the chest, as wide as a battery, so every rune is uptime given up
    RUNE_MOUNT(ComponentShape.of("##", "##"), EnumSet.of(ArmorGridKind.CORE), null, 2, 0xE27FB5),
    // A flak cannon that takes the arm's place: its barrels along the top, its breech dropping to the shoulder
    ASSAULT_STAFF(ComponentShape.of("###", "#.."), EnumSet.of(ArmorGridKind.LIMBS), null, true, 0xF0A35E),
    // A gill down the ribs that breathes the void in as charge; each one fitted breathes again, taking room a battery or an active module would have
    VOID_INTAKE(ComponentShape.of("#", "#"), EnumSet.of(ArmorGridKind.CORE), null, ArmorBalance.INTAKE_LIMIT, 0x8F6BFF),
    // Plates hung over the chest and shoulders, as wide as a battery, so the charge it spends on blows is charge it doesn't hold
    ABLATIVE_PLATING(ComponentShape.of("##", "##"), EnumSet.of(ArmorGridKind.CORE), null, true, 0x9A86B0);

    public static final Codec<ArmorModule> CODEC = StringRepresentable.fromEnum(ArmorModule::values);

    private final ComponentShape     shape;
    private final Set<ArmorGridKind> grids;
    private final @Nullable String   restsOn;
    private final int                limit;
    private final int                rgb;

    ArmorModule(ComponentShape shape, Set<ArmorGridKind> grids, @Nullable String restsOn, boolean unique, int rgb)
    {
        this(shape, grids, restsOn, unique ? 1 : Integer.MAX_VALUE, rgb);
    }

    ArmorModule(ComponentShape shape, Set<ArmorGridKind> grids, @Nullable String restsOn, int limit, int rgb)
    {
        this.shape = shape;
        this.grids = grids;
        this.restsOn = restsOn;
        this.limit = limit;
        this.rgb = rgb;
    }

    public ComponentShape shape()
    {
        return shape;
    }

    public boolean fits(ArmorGridKind grid)
    {
        return grids.contains(grid);
    }

    public Set<ArmorGridKind> grids()
    {
        return grids;
    }

    /**
     * The module this one has to touch, named rather than held so the enum can refer forward and back.
     */
    public @Nullable ArmorModule restsOn()
    {
        return restsOn == null ? null : valueOf(restsOn.toUpperCase(Locale.ROOT));
    }

    public boolean unique()
    {
        return limit == 1;
    }

    /**
     * How many a frame takes at most.
     */
    public int limit()
    {
        return limit;
    }

    /**
     * Whether a frame takes more than one, but not without end.
     */
    public boolean limited()
    {
        return limit > 1 && limit < Integer.MAX_VALUE;
    }

    /**
     * The colour of what the piece gives, shared by its pieces in the grid and its tooltip.
     */
    public int rgb()
    {
        return rgb;
    }

    /**
     * Whether a slate is set in this module at the Graving Table, its rune kept on the frame with it.
     */
    public boolean holdsSlate()
    {
        return this == RUNE_MOUNT || this == ASSAULT_STAFF;
    }

    public String itemName()
    {
        return "armor_" + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
