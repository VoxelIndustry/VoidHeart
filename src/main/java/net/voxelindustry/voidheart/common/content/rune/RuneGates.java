package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The research a carrier waits on before a rune may be set in it, beyond knowing its glyphs: a glyph read off a wall can be known early, but it is laid in
 * the world or set into gear only once the player has learned how.
 */
public final class RuneGates
{
    /** Graving a rune on a block face, alone or as a complex. */
    public static final Identifier GRAVEN_FACES   = Identifier.fromNamespaceAndPath(MODID, "graven_faces");
    /** Setting a slate into a weapon or armor piece. */
    public static final Identifier INSCRIBED_ARMS = Identifier.fromNamespaceAndPath(MODID, "inscribed_arms");

    private RuneGates()
    {
    }

    public static boolean passes(ServerPlayer player, Identifier research)
    {
        return Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), research);
    }
}
