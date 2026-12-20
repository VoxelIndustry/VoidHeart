package net.voxelindustry.voidheart.common.content.shores.army;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.MusterDrill;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Arrays;

/**
 * A muster's camp astir while someone is near: the drums beating its drill on their clock ({@link MusterDrill}), its companies stamping and presenting arms
 * together, its standing kilns roaring and its pens murmuring where captives are left in them. Its army drills, carries and stokes on its own
 * ({@link ArmyMob}); this only keeps each muster's drill clock and sounds what the whole camp does at once. Unsaved: a review shift is lost with the server.
 */
public final class MusterStirring
{
    /** How near the camp's walls someone must be for it to stir, across. */
    static final double NEAR = 32;
    /** How far the drums carry, as a volume, and the stamps and the rattle of arms. */
    private static final float DRUM_VOLUME  = 4;
    private static final float STAMP_VOLUME = 2.5F;
    /** How often a standing kiln roars and how far it carries, and how far its roar is heard from at most before it stops roaring. */
    static final int           KILN_EVERY  = 50;
    private static final float KILN_VOLUME = 2;
    private static final double KILN_HEARD = 40;
    /** How often a pen with captives in it murmurs and how far, and how far it is heard from. */
    static final int           PEN_EVERY  = 90;
    private static final float PEN_VOLUME = 1;
    private static final double PEN_HEARD = 28;
    /** How far round a pen's middle its captives are counted, across and up. */
    private static final double PEN_REACH = 4.5, PEN_HIGH = 3;

    private static final long[] SHIFTS = new long[VoidShores.DOMINIONS];
    // Until when every muster holds off its drill, for review
    private static long calmUntil = Long.MIN_VALUE;

    private MusterStirring()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(MusterStirring::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            Arrays.fill(SHIFTS, 0);
            calmUntil = Long.MIN_VALUE;
        });
    }

    /** What a dominion's companies do at their drill now. */
    public static MusterDrill.Step drill(ServerLevel level, int dominion)
    {
        if (dominion < 0)
            return MusterDrill.AT_EASE;
        return MusterDrill.at(drillAge(level, dominion));
    }

    /** Where a dominion's muster is in its drill now, or -1 between drills or while the musters are held calm. */
    public static int drillAge(ServerLevel level, int dominion)
    {
        long now = level.getGameTime();
        int age = MusterDrill.age(now, dominion, SHIFTS[dominion]);
        return age >= 0 && now - age < calmUntil ? -1 : age;
    }

    /** Has a dominion's drums call its drill now, for review, whatever calm the musters were held in. */
    public static void drillNow(ServerLevel level, int dominion)
    {
        SHIFTS[dominion] = MusterDrill.startingAt(level.getGameTime(), dominion);
        calmUntil = Math.min(calmUntil, level.getGameTime());
    }

    /** Holds every muster off its drill for a while, a drill already begun breaking off, for review. */
    public static void calm(ServerLevel level, long ticks)
    {
        calmUntil = level.getGameTime() + ticks;
    }

    private static void tick(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || level.players().isEmpty())
            return;
        long now = level.getGameTime();
        var plan = ShoresPlan.of(level.getSeed());
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            var muster = plan.muster(dominion);
            if (muster == null || plan.army(dominion) == null || !someoneNear(level, muster))
                continue;
            int age = drillAge(level, dominion);
            var yard = muster.terraces().getLast();
            if (MusterDrill.beat(age))
                play(level, new BlockPos(muster.axis(), yard.level(), -(yard.south() + yard.north()) / 2), VoidHeartSounds.MUSTER_DRUM, DRUM_VOLUME);
            if (MusterDrill.stamped(age) || MusterDrill.presented(age))
            {
                for (int[] company : ShoresArmy.companies(muster))
                    play(level, new BlockPos(company[0], company[1], company[2]), MusterDrill.stamped(age) ? VoidHeartSounds.MUSTER_STAMP
                                                                                                         : VoidHeartSounds.MUSTER_PRESENT, STAMP_VOLUME);
            }
            var kilns = muster.kilns();
            var state = MusterState.get(server);
            for (int kiln = 0; kiln < kilns.size(); kiln++)
            {
                if ((now + kiln * 17L) % KILN_EVERY != 0 || !state.kilnStands(dominion, kiln))
                    continue;
                int[] hearth = kilns.get(kiln);
                var pos = new BlockPos(hearth[0], hearth[1], hearth[2]);
                if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof KilnCrucibleBlock && heard(level, pos, KILN_HEARD))
                    play(level, pos, VoidHeartSounds.KILN_ROAR, KILN_VOLUME);
            }
            var pits = muster.pits();
            for (int pit = 0; pit < pits.size(); pit++)
            {
                if ((now + pit * 23L) % PEN_EVERY != 0)
                    continue;
                int[] middle = pits.get(pit);
                var pos = new BlockPos(middle[0], middle[1], middle[2]);
                if (!level.isLoaded(pos) || !heard(level, pos, PEN_HEARD))
                    continue;
                var round = new AABB(middle[0] + 0.5 - PEN_REACH, middle[1] - 1, middle[2] + 0.5 - PEN_REACH, middle[0] + 0.5 + PEN_REACH, middle[1] + PEN_HIGH,
                        middle[2] + 0.5 + PEN_REACH);
                if (!level.getEntitiesOfClass(Captive.class, round, Captive::isAlive).isEmpty())
                    play(level, pos, VoidHeartSounds.MUSTER_PEN, PEN_VOLUME);
            }
        }
    }

    private static boolean someoneNear(ServerLevel level, ShoresMuster muster)
    {
        for (var player : level.players())
        {
            double across = Math.abs(player.getX() - muster.axis()) - ShoresMuster.CAMP_HALF;
            double inland = -player.getZ();
            double along = Math.max(ShoresMuster.CAMP_START - inland, inland - ShoresMuster.CAMP_END);
            if (!player.isSpectator() && across <= NEAR && along <= NEAR)
                return true;
        }
        return false;
    }

    private static boolean heard(ServerLevel level, BlockPos pos, double reach)
    {
        return level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, reach, false) != null;
    }

    private static void play(ServerLevel level, BlockPos pos, SoundEvent sound, float volume)
    {
        level.playSound(null, pos, sound, SoundSource.AMBIENT, volume, 1);
    }
}
