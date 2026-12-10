package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Ferryman, whose gift was the tide. It holds a long oar upright, blade high, and sweeps it down and round in a wide low arc that throws whoever it
 * strikes away, and sends a current of the tide down its hall that draws whoever stands in it toward it.
 */
public class Ferryman extends Pilgrim
{
    public static final byte SWEEP   = 1;
    public static final byte CURRENT = 2;

    public static final float  OAR_DAMAGE = 12;
    /** How hard the oar throws whoever it strikes away from it, and up. */
    public static final double THROW      = 1.5;
    public static final double THROW_UP   = 0.45;
    /** How likely it turns to its other move rather than repeating the last. */
    private static final float SWITCH     = 0.7F;
    /** How long its hand stays raised once the current runs. */
    private static final int   AFTER      = 12;
    /** With its pattern grown, a second current runs this far round from the first, in radians, when nobody else is there to send it at. */
    private static final double SECOND_AWAY = 0.7;
    /** Surf thrown off the blade along its arc, each tick of a swing. */
    private static final int    SPRAY       = 10;
    private static final int    FOAM        = 0xD4D8F4;
    private static final int    DARK        = 0x0B0A14;

    private byte              lastMove = CURRENT;
    private final Set<UUID>   struck = new HashSet<>();
    private int               lastSwing = -1;

    public Ferryman(EntityType<? extends Ferryman> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.FERRYMAN;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    @Override
    public boolean pointsWhile(byte move)
    {
        return move == CURRENT;
    }

    /** How many swings a sweep of its oar has with its pattern grown so far: a second, back the other way, from its third step. */
    public static int swings(int broken)
    {
        return PilgrimRunes.step(broken) >= 2 ? 2 : 1;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        byte other = lastMove == SWEEP ? CURRENT : SWEEP;
        lastMove = random.nextFloat() < SWITCH ? other : lastMove;
        // Its oar only reaches so far, so it draws the far off in first
        if (lastMove == SWEEP && distanceTo(target) > FerrymanPattern.REACH + 4)
            lastMove = CURRENT;
        struck.clear();
        lastSwing = -1;
        return lastMove;
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        if (move == CURRENT)
        {
            if (ticks == 1)
                currents(level, target);
            return ticks >= TELEGRAPH + AFTER;
        }
        int swings = swings(broken());
        if (ticks == TELEGRAPH)
            level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.8F);
        float bearing = FerrymanPattern.swingBearing(ticks, swings);
        if (!Float.isNaN(bearing))
        {
            int swing = FerrymanPattern.swingAt(ticks, swings);
            if (swing != lastSwing)
            {
                // Each swing strikes afresh, and a second sounds as it starts
                struck.clear();
                if (lastSwing >= 0)
                    level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.9F);
                lastSwing = swing;
            }
            float before = FerrymanPattern.swingBearing(Math.max(ticks - 1, TELEGRAPH), swings);
            if (Float.isNaN(before) || FerrymanPattern.swingAt(ticks - 1, swings) != swing)
                before = bearing;
            strike(level, before, bearing);
            spray(level, bearing);
        }
        return ticks >= FerrymanPattern.sweepTicks(swings);
    }

    /** Players its blade passed this tick, between two bearings, within its reach and under its sweep, each once a swing. */
    private void strike(ServerLevel level, float from, float to)
    {
        double reach = FerrymanPattern.REACH;
        double below = getY() - FerrymanPattern.SWEEP_BELOW, above = getY() + FerrymanPattern.SWEEP_ABOVE;
        var source = level.damageSources().mobAttack(this);
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach + 1, 3, reach + 1)))
        {
            if (player.isSpectator() || player.isCreative() || !player.isAlive() || struck.contains(player.getUUID()))
                continue;
            double dx = player.getX() - getX();
            double dz = player.getZ() - getZ();
            if (dx * dx + dz * dz > reach * reach || player.getY() > above || player.getY() + player.getBbHeight() < below)
                continue;
            if (!FerrymanPattern.between(FerrymanPattern.bearing(dx, dz, getYRot()), from, to))
                continue;
            struck.add(player.getUUID());
            player.hurtServer(level, source, OAR_DAMAGE);
            var away = new Vec3(dx, 0, dz).normalize();
            player.push(new Vec3(away.x * THROW, THROW_UP, away.z * THROW));
            player.syncVelocity = true;
        }
    }

    /** Surf off the blade where it passes, pale foam and the dark it was dipped in. */
    private void spray(ServerLevel level, float bearing)
    {
        double reach = FerrymanPattern.REACH;
        double radians = getYRot() * Mth.DEG_TO_RAD;
        // Ahead and to the right of where it faces, as the bearing has them
        double aheadX = -Math.sin(radians), aheadZ = Math.cos(radians);
        double rightX = -Math.cos(radians), rightZ = -Math.sin(radians);
        double dirX = aheadX * Math.cos(bearing) + rightX * Math.sin(bearing);
        double dirZ = aheadZ * Math.cos(bearing) + rightZ * Math.sin(bearing);
        double y = getY() - FerrymanPattern.SWEEP_BELOW / 2;
        var foam = new DustParticleOptions(FOAM, 1.4F);
        var dark = new DustParticleOptions(DARK, 1.6F);
        for (int i = 0; i < SPRAY; i++)
        {
            double along = reach * (0.45 + 0.55 * random.nextDouble());
            level.sendParticles(i % 3 == 0 ? dark : foam, getX() + dirX * along, y + random.nextDouble() * 0.8, getZ() + dirZ * along, 1,
                    0.15, 0.15, 0.15, 0.05);
        }
    }

    /** Sends its current down its hall at whoever it fights, and with its pattern grown a second at another of them or beside the first. */
    private void currents(ServerLevel level, @Nullable LivingEntity target)
    {
        var citadel = citadel();
        if (citadel == null || target == null)
            return;
        int step = PilgrimRunes.step(broken());
        double first = Math.atan2(target.getZ() - getZ(), target.getX() - getX());
        FerrymanCurrent.run(level, this, citadel, first, step);
        if (step >= 2)
        {
            double second = first + (random.nextBoolean() ? SECOND_AWAY : -SECOND_AWAY);
            for (var other : fightersIn(level, citadel, false))
            {
                if (other != target)
                {
                    second = Math.atan2(other.getZ() - getZ(), other.getX() - getX());
                    break;
                }
            }
            FerrymanCurrent.run(level, this, citadel, second, step);
        }
        level.playSound(null, getX(), getY() + 2, getZ(), VoidHeartSounds.FERRYMAN_CALL, SoundSource.HOSTILE, 3, 0.8F);
    }

    @Override
    protected void clearMoves(ServerLevel level)
    {
        var citadel = citadel();
        if (citadel == null)
            return;
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        level.getEntitiesOfClass(FerrymanCurrent.class, box).forEach(FerrymanCurrent::discard);
        lastMove = CURRENT;
        struck.clear();
        lastSwing = -1;
    }
}
