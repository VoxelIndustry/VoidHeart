package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.armor.ArcChain;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryFire;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Funerary Flame: Fiery as a Chain, Still and Fouled. The green fire of the mausoleum's wisps leaps from what the caster looks at to the foes around it,
 * further and to more of them than a plain chain, and clings to each for longer than any fire, burning green until it is put out.
 */
public final class FuneraryFlameLitany implements LitanyCast
{
    public static final FuneraryFlameLitany INSTANCE = new FuneraryFlameLitany();

    // Still under the chain's head, the Fiery against its foot and Fouled under the Fiery
    //   C C . . .
    //   S C F F .
    //   S C C F F
    //   S . . O O
    //   . . O O .
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(CHAIN, 0, 0, 0),
            new Placement(FIERY, 2, 1, 0),
            new Placement(STILL, 0, 1, 1),
            new Placement(FOULED, 2, 3, 0)));

    public static final int    COST        = 120;
    public static final int    COOLDOWN    = 60;
    public static final double REACH       = 16;
    public static final double LEAP        = 8;
    public static final int    LINKS       = 6;
    public static final float  DAMAGE      = 4;
    public static final int    BURN_TICKS  = 200;
    public static final int    GREEN       = 0x5CE07A;

    private FuneraryFlameLitany()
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
    public Rune example()
    {
        return ARRANGEMENT;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var sight = BossLitanies.sight(level, caster, REACH);
        var first = sight.creature();
        if (act == null || first == null)
        {
            if (sight.block() != null)
                RuneCasting.markFace(level, FIERY, sight.block());
            return;
        }

        var byId = new HashMap<Integer, LivingEntity>();
        byId.put(first.getId(), first);
        var candidates = new ArrayList<ArcChain.Point>();
        for (var living : level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(LEAP * LINKS), act::foe))
        {
            if (living == first)
                continue;
            byId.put(living.getId(), living);
            candidates.add(RuneCasting.point(living));
        }
        var run = ArcChain.run(RuneCasting.point(first), candidates, LINKS, LEAP, (a, b) -> RuneCasting.clear(level, byId.get(a.id()), byId.get(b.id())));

        var last = caster.getEyePosition().add(caster.getLookAngle().scale(0.6));
        for (var point : run)
        {
            var living = byId.get(point.id());
            var at = living.getBoundingBox().getCenter();
            BossLitanies.drawLine(level, GREEN, last, at, 0.5, 0.14F, 14);
            last = at;
            if (RuneCasting.quenched(act, living))
                continue;
            // Caused by the caster but not dealt by their hand, so the weapon they hold neither colours nor learns from it
            if (living.hurtServer(level, level.damageSources().source(DamageTypes.INDIRECT_MAGIC, null, caster), DAMAGE * RuneBalance.CAST_DAMAGE_SCALE))
                FuneraryFire.ignite(living, BURN_TICKS);
        }
        level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1, 0.8F);
        level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }
}
