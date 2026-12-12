package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Rime Glaze: Stillness as a Beam, Still and Deep. The caster breathes on the floor before them and it glazes into void-ice out to eight blocks, widening
 * as it goes ({@link GlazeCells}); whatever stands on it slides, the caster too, until it cracks away. It changes no block.
 */
public final class RimeGlazeLitany implements LitanyCast
{
    public static final RimeGlazeLitany INSTANCE = new RimeGlazeLitany();

    // The Beam beside the Stillness, Deep off the Stillness's far side and Still down the Beam's end
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(STILLNESS, 1, 0, 0),
            new Placement(BEAM, 0, 0, 1),
            new Placement(STILL, 0, 4, 0),
            new Placement(DEEP, 3, 0, 1)));

    public static final int COST     = 100;
    public static final int COOLDOWN = 160;

    private RimeGlazeLitany()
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
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return caster.onGround() ? null : "floorless";
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        if (BossLitanies.act(level, caster, hand) == null)
            return;
        var glaze = RimeGlaze.lay(level, caster.blockPosition(), caster.getYRot());
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1, 0.6F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 1, 0.7F);
        // The breath frosting over the floor it glazes
        for (var cell : glaze.cells())
        {
            var floor = cell.floor();
            level.sendParticles(ParticleTypes.SNOWFLAKE, floor.getX() + 0.5, floor.getY() + 1.1, floor.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.01);
        }
    }
}
