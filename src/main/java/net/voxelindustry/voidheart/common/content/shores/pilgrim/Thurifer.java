package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Thurifer, who promised heaven. A censer hangs on its chain from its right hand, smoking, and its one move is the hymn: it raises its left hand,
 * swings its censer in time, and at each end of each swing a ring of false light runs out from it along its hall's floor ({@link HymnRing}), burning whoever
 * doesn't jump it. Its hymns grow longer and quicker as its pattern does ({@link ThuriferPattern}). Its move's byte carries the step its hymn was sung at,
 * so the client swings its censer in time.
 */
public class Thurifer extends Pilgrim
{
    /** Its hymn, at each step of its pattern: {@code HYMN + step}. */
    public static final byte HYMN = 1;

    /** The hymn's notes, as pitches, one a ring, round again for longer hymns. */
    private static final float[] TUNE      = { 1.0F, 1.189F, 1.335F, 1.189F, 1.498F, 1.335F };
    /** How often its censer smokes, resting and singing. */
    private static final int     SMOKE_REST = 8;
    private static final int     SMOKE_HYMN = 2;
    /** Where its censer hangs from its right hand, ahead, to its right and up from its feet, in blocks. */
    private static final double  CENSER_AHEAD = 0.65;
    private static final double  CENSER_RIGHT = 0.4;
    private static final double  CENSER_UP    = 1.2;

    private final List<HymnRing> rings = new ArrayList<>();

    public Thurifer(EntityType<? extends Thurifer> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.THURIFER;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** The step of its pattern a move's hymn was sung at, or -1 if it isn't a hymn. */
    public static int hymnStep(byte move)
    {
        int step = move - HYMN;
        return step >= 0 && step < PilgrimRunes.STEPS ? step : -1;
    }

    /** The rings its hymns have sent that are still running out. */
    public List<HymnRing> rings()
    {
        rings.removeIf(HymnRing::isRemoved);
        return rings;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        return (byte) (HYMN + step);
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        int step = hymnStep(move);
        if (step < 0)
            return true;
        int since = ticks - TELEGRAPH;
        for (int ring = 0; ring < ThuriferPattern.rings(step); ring++)
            if (since == ThuriferPattern.sends(step, ring))
                sing(level, ring);
        return since >= ThuriferPattern.last(step) + ThuriferPattern.AFTER;
    }

    /** Sends a ring of its hymn out from under it, with that ring's note. */
    public void sing(ServerLevel level, int ring)
    {
        if (!hallKnown())
            return;
        var low = hallLow();
        var high = hallHigh();
        double top = HymnRing.floorTop(level, getX(), getY() + 0.5, getZ());
        var from = new Vec3(getX(), Double.isNaN(top) ? low.getY() : top, getZ());
        rings.add(HymnRing.send(level, this, from, low, high));
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.THURIFER_HYMN, SoundSource.HOSTILE, 3, TUNE[ring % TUNE.length]);
        var censer = censer();
        level.sendParticles(ParticleTypes.WHITE_SMOKE, censer.x, censer.y, censer.z, 6, 0.15, 0.1, 0.15, 0.02);
    }

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAwake())
            return;
        int every = hymnStep(move()) >= 0 ? SMOKE_HYMN : SMOKE_REST;
        if (tickCount % every == 0)
        {
            var censer = censer();
            level.sendParticles(ParticleTypes.WHITE_SMOKE, censer.x, censer.y, censer.z, 1, 0.05, 0.05, 0.05, 0.005);
        }
    }

    /** Where its censer hangs from its right hand. */
    public Vec3 censer()
    {
        float radians = getYRot() * Mth.DEG_TO_RAD;
        double aheadX = -Mth.sin(radians), aheadZ = Mth.cos(radians);
        // Its right, a quarter turn from ahead
        double rightX = -aheadZ, rightZ = aheadX;
        return new Vec3(getX() + aheadX * CENSER_AHEAD + rightX * CENSER_RIGHT, getY() + CENSER_UP,
                getZ() + aheadZ * CENSER_AHEAD + rightZ * CENSER_RIGHT);
    }

    /** As the fight lays itself out or it falls, its rings are gone. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        for (var ring : rings)
            ring.discard();
        rings.clear();
    }
}
