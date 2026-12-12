package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mycosis.CapMother;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing;
import net.voxelindustry.voidheart.common.content.mycosis.CapSpore;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Cap Mother's Sprouts: Fiery as a Burst, Still and Fouled. The staff throws the Cap Mother's burning spores round where the caster looks; each roots as a
 * sprout that ripens twice as fast as hers and bursts into fire, hurting all near it, its sower too, and setting off the ripe sprouts round it.
 */
public final class CapSproutsLitany implements LitanyCast
{
    public static final CapSproutsLitany INSTANCE = new CapSproutsLitany();

    // The burst under the Fiery's foot, Fouled beside the Fiery and Still under the burst's arm
    //   F F . O .
    //   . F F O O
    //   . B . . O
    //   B B B . .
    //   . B S S S
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(FIERY, 0, 0, 0),
            new Placement(BURST, 0, 2, 0),
            new Placement(STILL, 2, 4, 0),
            new Placement(FOULED, 3, 0, 1)));

    public static final int    COST         = 120;
    public static final int    COOLDOWN     = 100;
    public static final double REACH        = 16;
    public static final int    FEWEST       = 3;
    public static final int    MOST         = 5;
    /** How far round the spot the spores land. */
    public static final double LAND_NEAR    = 0.8;
    public static final double LAND_FAR     = 2.5;
    /** Ticks from rooting to bursting, against the Cap Mother's {@link CapSowing#BURST_AT}. */
    public static final int    BURSTS_AFTER = 80;
    public static final float  DAMAGE       = 6;
    public static final float  BURN_SECONDS = 3;
    public static final int    FOULED_RGB   = 0x5C8A3A;

    private CapSproutsLitany()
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

    private static @Nullable Vec3 spot(ServerLevel level, Player caster)
    {
        var sight = BossLitanies.sight(level, caster, REACH);
        var at = sight.creature() != null ? sight.creature().position() : sight.point();
        return CapMother.floorNear(level, at.x, at.y, at.z);
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return spot(level, caster) == null ? "floorless" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var spot = spot(level, caster);
        if (act == null || spot == null)
            return;
        var random = level.getRandom();
        var from = caster.getEyePosition().add(caster.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        int count = FEWEST + random.nextInt(MOST - FEWEST + 1);
        double turn = random.nextDouble();
        float pace = (float) CapSowing.BURST_AT / BURSTS_AFTER;
        for (int i = 0; i < count; i++)
        {
            double angle = (i + turn) / count * Mth.TWO_PI;
            double reach = LAND_NEAR + random.nextDouble() * (LAND_FAR - LAND_NEAR);
            var landing = CapMother.floorNear(level, spot.x + Math.cos(angle) * reach, spot.y, spot.z + Math.sin(angle) * reach);
            if (landing == null)
                continue;
            level.addFreshEntity(new CapSpore(level, caster, from, landing).whenRooted(sprout ->
            {
                sprout.sowByLitany(pace, living ->
                {
                    if (!act.reaches(living) || RuneCasting.quenched(act, living))
                        return;
                    act.hurt(living, sprout, DAMAGE);
                    act.ignite(living, BURN_SECONDS);
                });
                BossLitanies.drawLine(level, FOULED_RGB, sprout.position().add(0, 0.2, 0), sprout.position().add(0, 0.6, 0), 0.2, 0.08F, 12);
            }));
        }
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, from.x, from.y, from.z, 16, 0.2, 0.1, 0.2, 0.04);
        level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 6, 0.15, 0.1, 0.15, 0.02);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), VoidHeartSounds.CAP_SPORE_ROOT, SoundSource.PLAYERS, 1, 0.7F);
    }
}
