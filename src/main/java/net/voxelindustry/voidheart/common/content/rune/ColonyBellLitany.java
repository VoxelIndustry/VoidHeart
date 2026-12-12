package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.depths.BuddedBell;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Colony Bell: Suffering as a Ward, Still and Fouled. A small bell of the Colony buds from the staff and drifts by its caster for a while, steering over the
 * foes near them that move or fight and stinging what is under its threads. A caster has one bell at a time: budding another lets the first go.
 */
public final class ColonyBellLitany implements LitanyCast
{
    public static final ColonyBellLitany INSTANCE = new ColonyBellLitany();

    // Fouled under the Suffering, the Ward beside it and Still down the Ward's arm
    //   . S S . .
    //   S S W W W
    //   F . . W L
    //   F F . W L
    //   . F . . L
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(SUFFERING, 0, 0, 0),
            new Placement(WARD, 2, 1, 0),
            new Placement(STILL, 4, 2, 1),
            new Placement(FOULED, 0, 2, 1)));

    public static final int COST     = 120;
    public static final int COOLDOWN = 160;

    private ColonyBellLitany()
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
        var act = BossLitanies.act(level, caster, hand);
        if (act == null)
            return;
        for (var old : level.getEntitiesOfClass(BuddedBell.class, caster.getBoundingBox().inflate(64), bell -> bell.buddedBy(caster)))
            old.discard();
        var at = caster.getEyePosition().add(caster.getLookAngle().scale(1.2)).add(0, 0.3, 0);
        BuddedBell.bud(level, caster, act, at);
        // It swells out of a Suffering glyph
        BossLitanies.drawLine(level, RuneCasting.rgb(SUFFERING), at, at.add(0, 0.4, 0), 0.2, 0.22F, 10);
        level.sendParticles(ParticleTypes.GLOW, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.01);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.COLONY_STING, SoundSource.PLAYERS, 0.8F, 1.4F);
    }
}
