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
     * What one key does: a module of the frame's, or for a Rune Mount or the Assault Staff, the piece whose rune it lets go.
     */
    public record Capability(ArmorModule module, @Nullable Placement mount)
    {
        public static Capability of(ArmorModule module)
        {
            return new Capability(module, null);
        }
    }

    /**
     * The frame's sights, its arc, its pylon and then its Cast runes, the Assault Staff's among them, in the order of their keys. A frame with more than the
     * keys can hold leaves its last runes without one; a Wound mount answers by itself and needs none.
     */
    public static List<Capability> capabilities(ArmorStats stats, List<Placement> mounts)
    {
        return capabilities(stats, mounts, ArmorKeyOrder.EMPTY);
    }

    /**
     * The capabilities on the keys in the order their wearer set them; past the keys' count the last are left without one.
     */
    public static List<Capability> capabilities(ArmorStats stats, List<Placement> mounts, ArmorKeyOrder order)
    {
        var capabilities = order.arrange(all(stats, mounts));
        return capabilities.size() > KEYS ? List.copyOf(capabilities.subList(0, KEYS)) : capabilities;
    }

    /**
     * Every capability the frame has, keyed or not, in the frame's own order.
     */
    public static List<Capability> all(ArmorStats stats, List<Placement> mounts)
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
            if (mount.rune() != null && casts(mount))
                capabilities.add(new Capability(mount.module(), mount));
        return capabilities;
    }

    /**
     * Whether a piece's rune goes on a key: a mount's Cast rune, or any rune of the Assault Staff's, which casts as a staff does with or without the glyph.
     */
    public static boolean casts(Placement mount)
    {
        var trigger = mount.rune() == null ? null : mount.rune().single(GlyphRole.TRIGGER).orElse(null);
        return trigger == Glyph.CAST || mount.module() == ArmorModule.ASSAULT_STAFF && trigger == null;
    }
}
