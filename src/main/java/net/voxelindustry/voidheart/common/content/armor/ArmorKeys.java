package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the worn frame's keys after its racks' do, apart from the game.
 */
public final class ArmorKeys
{
    /** The keys after the racks', up to the hotbar's last. */
    public static final int KEYS = 9 - ArmorBalance.RACKS;

    private ArmorKeys()
    {
    }

    /**
     * What one key does: a module of the frame's, or for a Rune Mount, the mount whose Cast rune it lets go.
     */
    public record Capability(ArmorModule module, @Nullable Placement mount)
    {
        public static Capability of(ArmorModule module)
        {
            return new Capability(module, null);
        }
    }

    /**
     * The frame's sights, its arc, its pylon and then its Cast runes, in the order of their keys. A frame with more than the keys can hold leaves its last
     * runes without one; a Wound mount answers by itself and needs none.
     */
    public static List<Capability> capabilities(ArmorStats stats, List<Placement> mounts)
    {
        var capabilities = new ArrayList<Capability>();
        if (stats.nightVision())
            capabilities.add(Capability.of(ArmorModule.NIGHT_VISION));
        if (stats.spectralLens())
            capabilities.add(Capability.of(ArmorModule.SPECTRAL_LENS));
        if (stats.arcConductor())
            capabilities.add(Capability.of(ArmorModule.ARC_CONDUCTOR));
        if (stats.walkingPylon())
            capabilities.add(Capability.of(ArmorModule.WALKING_PYLON));
        for (var mount : mounts)
            if (mount.rune() != null && mount.rune().single(GlyphRole.TRIGGER).orElse(null) == Glyph.CAST)
                capabilities.add(new Capability(ArmorModule.RUNE_MOUNT, mount));
        return capabilities.size() > KEYS ? List.copyOf(capabilities.subList(0, KEYS)) : capabilities;
    }
}
