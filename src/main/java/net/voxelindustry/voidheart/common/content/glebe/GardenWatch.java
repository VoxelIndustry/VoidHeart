package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/** What a level has to say about its {@link Leanings}: who has which patch in view, where a spot may lie and what is heard as plants bow. */
final class GardenWatch
{
    /** How often patches are asked whether their step has come round, in ticks. */
    private static final int    EVERY  = 10;
    /** How far a patch is seen to move, in blocks, and the cosine of half the angle somebody has in view, their sight running a little wide of the screen. */
    private static final double SIGHT  = 96, VIEW = 0.4;
    /** How far a patch bowing out of sight is heard, in blocks, how loud, and how long another one near keeps quiet after, in ticks. */
    private static final double HEARD  = 20;
    private static final float  VOLUME = 0.45F;
    private static final long   QUIET  = 500;
    /** How high over the spot has to be clear, in blocks. */
    private static final int    ROOM   = 5;

    /** When a rustle was last heard in each level, by its game time. */
    private static final java.util.Map<ServerLevel, Long> RUSTLED = new java.util.WeakHashMap<>();

    private GardenWatch()
    {
    }

    /** Whether any patch moved. */
    static boolean tick(ServerLevel level, Leanings leanings, long now)
    {
        boolean moved = false;
        if (now % EVERY == 0)
        {
            var stepped = leanings.advance(now, EVERY, (patch, low, high) -> sees(level, patch, low, high));
            moved = !stepped.isEmpty();
            for (var patch : stepped)
                if (patch.unseen())
                    rustle(level, patch, now);
        }
        leanings.tell(chunk -> level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)));
        return moved;
    }

    private static boolean sees(ServerLevel level, long patch, int low, int high)
    {
        int x = Leaning.patchX(patch) * Leaning.PATCH, z = Leaning.patchZ(patch) * Leaning.PATCH;
        for (var player : level.players())
        {
            var eye = player.getEyePosition();
            var view = player.getViewVector(1);
            for (int px = 0; px <= 2; px++)
                for (int py = 0; py <= 2; py++)
                    for (int pz = 0; pz <= 2; pz++)
                    {
                        var to = new Vec3(x + px * Leaning.PATCH / 2D, low + (high + 1 - low) * py / 2D, z + pz * Leaning.PATCH / 2D).subtract(eye);
                        double far = to.length();
                        if (far < SIGHT && to.dot(view) > far * VIEW)
                            return true;
                    }
        }
        return false;
    }

    private static void rustle(ServerLevel level, Leanings.Stepped patch, long now)
    {
        Long last = RUSTLED.get(level);
        if (last != null && now - last < QUIET && now >= last)
            return;
        double x = (Leaning.patchX(patch.patch()) + 0.5) * Leaning.PATCH, y = (patch.low() + patch.high() + 1) / 2D, z = (Leaning.patchZ(patch.patch()) + 0.5) * Leaning.PATCH;
        if (level.getNearestPlayer(x, y, z, HEARD, false) == null)
            return;
        RUSTLED.put(level, now);
        level.playSound(null, x, y, z, VoidHeartSounds.GLEBE_LEANS, SoundSource.BLOCKS, VOLUME, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    /** The block over the ground a cell grows on, if a garden may bow to it: on open ground, with room over it for more than leaves. */
    static long spotOver(ServerLevel level, GlebeState state, long cell)
    {
        var at = BlockPos.of(cell);
        var planting = state.glebe().planting(state.glebe().cell(cell).planting());
        var habit = planting == null ? null : planting.genome().expressed(Locus.HABIT);
        if (habit == Allele.ROOT)
            at = at.above();
        else if (habit != Allele.CARPET)
            return Leanings.NOWHERE;
        for (int up = 0; up < ROOM; up++)
        {
            var over = at.above(up);
            var there = level.getBlockState(over);
            if (!(there.getBlock() instanceof GlebeCellBlock) && !there.getCollisionShape(level, over).isEmpty())
                return Leanings.NOWHERE;
        }
        return at.asLong();
    }
}
