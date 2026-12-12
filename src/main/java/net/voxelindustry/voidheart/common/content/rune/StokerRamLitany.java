package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Stoker's Ram: Fiery as a Touch, Searing and Deep. Its caster braces a moment, steam hissing off them, then charges along the ground the way they face,
 * throwing and burning whatever they meet, and stops short at a wall.
 */
public final class StokerRamLitany implements LitanyCast
{
    public static final StokerRamLitany INSTANCE = new StokerRamLitany();

    // The Touch beside the Fiery, Searing off the Touch's end and Deep under the Fiery
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(FIERY, 0, 0, 0),
            new Placement(TOUCH, 2, 0, 0),
            new Placement(SEARING, 3, 0, 2),
            new Placement(DEEP, 0, 2, 0)));

    public static final int    COST     = 100;
    public static final int    COOLDOWN = 100;
    /** Ticks it braces, ticks it charges and how far it goes in them. */
    public static final int    BRACES   = 6;
    public static final int    CHARGES  = 8;
    public static final double DISTANCE = 6;
    public static final float  DAMAGE   = 8;
    public static final float  BURNS    = 4;
    /** How hard it throws what it meets along its way. */
    public static final double THROW    = 1.1;

    private StokerRamLitany()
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
        return caster.onGround() ? null : "airborne";
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        if (act == null)
            return;
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
        LitanyWorks.start(new Ram(level, act, caster));
    }

    private static final class Ram implements LitanyWorks.Work
    {
        private final ServerLevel       level;
        private final RuneAct           act;
        private final Player            caster;
        private final Set<LivingEntity> struck = new HashSet<>();
        private       Vec3              way    = Vec3.ZERO;
        private       int               age;

        Ram(ServerLevel level, RuneAct act, Player caster)
        {
            this.level = level;
            this.act = act;
            this.caster = caster;
        }

        @Override
        public boolean tick()
        {
            if (!caster.isAlive() || caster.isRemoved() || caster.level() != level)
                return false;
            age++;
            if (age <= BRACES)
            {
                // Steam hissing off them as they brace
                if (age % 2 == 0)
                    level.sendParticles(ParticleTypes.CLOUD, caster.getX(), caster.getY() + 0.6, caster.getZ(), 3, 0.3, 0.3, 0.3, 0.02);
                if (age < BRACES)
                    return true;
                var look = caster.getLookAngle();
                way = new Vec3(look.x, 0, look.z);
                way = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, caster.getYRot()) : way.normalize();
                level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.2F, 0.5F);
                level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 0.6F);
            }
            int charging = age - BRACES;
            // Stopped short by a wall
            if (charging > 1 && caster.horizontalCollision)
            {
                level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.5F);
                stop();
                return false;
            }
            double speed = DISTANCE / CHARGES;
            caster.setDeltaMovement(way.x * speed, Math.min(0, caster.getDeltaMovement().y), way.z * speed);
            caster.syncVelocity = true;
            level.sendParticles(ParticleTypes.FLAME, caster.getX(), caster.getY() + 0.3, caster.getZ(), 4, 0.25, 0.2, 0.25, 0.01);
            level.sendParticles(ParticleTypes.LAVA, caster.getX(), caster.getY() + 0.2, caster.getZ(), 1, 0.2, 0.1, 0.2, 0);
            var reach = caster.getBoundingBox().inflate(0.4, 0, 0.4).expandTowards(way.scale(0.8));
            for (var hit : level.getEntitiesOfClass(LivingEntity.class, reach, entity -> entity != caster && act.reaches(entity) && !struck.contains(entity)))
            {
                struck.add(hit);
                if (!act.lands(hit, caster, DAMAGE))
                    continue;
                act.ignite(hit, BURNS);
                if (!RuneAct.boss(hit))
                    act.push(hit, way, THROW);
                level.playSound(null, hit.getX(), hit.getY(), hit.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1, 0.7F);
            }
            if (charging + 1 >= CHARGES)
            {
                stop();
                return false;
            }
            return true;
        }

        private void stop()
        {
            // Pulls up rather than sliding on
            caster.setDeltaMovement(caster.getDeltaMovement().multiply(0.2, 1, 0.2));
            caster.syncVelocity = true;
        }
    }
}
