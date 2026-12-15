package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The Apostle's Court, taught by a keep's Apostle: an Offering as a Burst, Clear and Wrung. Three false doubles of the caster step out of them and walk off,
 * one ahead and one to either side, and the foes near them hunting the caster, or idle, turn on them for a few seconds. A struck double puffs into cloth and
 * ash; none harms anything.
 */
public final class ApostlesCourtLitany implements LitanyCast
{
    public static final ApostlesCourtLitany INSTANCE = new ApostlesCourtLitany();

    // The Burst in the corner, the Offering under it, Clear beside the Burst and Wrung at the Offering's foot
    //   . B C C C
    //   B B B C C
    //   O B O . .
    //   O O O W .
    //   . . W W W
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(OFFERING, 0, 2, 0),
            new Placement(BURST, 0, 0, 0),
            new Placement(CLEAR, 2, 0, 1),
            new Placement(WRUNG, 2, 3, 0)));

    public static final int     COST     = 110;
    public static final int     COOLDOWN = 300;
    /** The headings the doubles walk off at, in degrees from where the caster looks. */
    public static final float[] HEADINGS = {-70, 0, 70};

    private ApostlesCourtLitany()
    {
    }

    @Override
    public int cost(Level level)
    {
        return COST;
    }

    @Override
    public int demand()
    {
        return COST;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var center = caster.getBoundingBox().getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.lightGray().defaultBlockState()), center.x, center.y, center.z,
                30, 0.5, 0.7, 0.5, 0.1);
        level.sendParticles(ParticleTypes.WHITE_ASH, center.x, center.y, center.z, 50, 0.6, 0.8, 0.6, 0.02);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.PLAYERS, 1, 1.1F);
        for (float heading : HEADINGS)
            CourtDouble.throwOut(level, caster, caster.getYRot() + heading);
    }
}
