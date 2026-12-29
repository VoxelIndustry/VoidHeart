package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.minecraft.util.Prediction;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The daughter gardens that come up where a Monstrance's runners root. Each is a small overgrowth kept beside the others: Verdure of another of the garden's
 * strains, one Suitor, pods and a few Changelings, and whatever kind it takes its mother has too. No graft closes one. It is peeled by hand, by the pure
 * {@link DaughterRules}, snapping shut on whoever does, or goes with its mother.
 */
final class Daughters
{
    private static final String ROOTS_KEY = "voidheart.overgrowth.daughter.roots", FALLS_KEY = "voidheart.overgrowth.daughter.falls";
    /** How often the Verdure is pressed down round one, in ticks, how far out it is off the ground there and how far it lies low, in blocks. */
    private static final int    PRESSES_EVERY = 100, PRESSES = 3;
    private static final float  BARE = 1.5F;
    /** How long after one falls its runner starts to dry, in ticks, and how hard whoever it snaps shut on is thrown clear. */
    private static final int    RUNNER_AFTER = 40;
    private static final double THROWS = 0.55;

    private Daughters()
    {
    }

    /** The strain a runner carries. */
    static Genome strain(OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner)
    {
        return mother.strains.get(Math.min(runner.strain, mother.strains.size() - 1));
    }

    /** Has one come up where a runner of its mother's rooted. */
    static OvergrowthState.Overgrowth root(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, BlockPos spot)
    {
        var state = OvergrowthState.get(level);
        var strains = new ArrayList<>(List.of(strain(mother, runner)));
        for (int i = 0; i < mother.strains.size(); i++)
            if (i != Math.min(runner.strain, mother.strains.size() - 1))
                strains.add(mother.strains.get(i));
        // What one left that stood right there is done with
        state.scars.removeIf(scar -> scar.daughter && scar.spot.equals(spot));
        var overgrowth = new OvergrowthState.Overgrowth(spot.immutable(), level.getRandom().nextInt(), List.copyOf(strains), level.getGameTime(),
                new OvergrowthState.Daughter(mother.spot));
        state.overgrowths.add(overgrowth);
        runner.grown = runner.way.length();
        runner.rooted = overgrowth.spot;
        state.setDirty();
        Monstrances.sound(level, Vec3.atBottomCenterOf(spot), VoidHeartSounds.DAUGHTER_ROOTS, 1);
        Monstrances.tell(level, ROOTS_KEY, spot, mother.spot);
        return overgrowth;
    }

    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var daughter = overgrowth.daughter;
        long now = level.getGameTime();
        boolean anew = daughter.standing == null || daughter.standing.isRemoved();
        if (anew)
            daughter.standing = DaughterFlower.stand(level, overgrowth);
        if (anew || now % PRESSES_EVERY == 0)
            Verdures.press(level, overgrowth.spot, BARE, PRESSES);
        if (!overgrowth.held)
        {
            if (overgrowth.age < DaughterRules.SWELLS)
            {
                if (++overgrowth.age == DaughterRules.SWELLS / 2)
                    Monstrances.sound(level, daughter.standing.headAt(), VoidHeartSounds.MONSTRANCE_UNFURLS, 1.3F);
            }
            else
            {
                Verdures.tick(level, overgrowth, now % PRESSES_EVERY == 0);
                Suitors.tick(level, overgrowth);
                snaps(level, overgrowth, daughter);
            }
            mends(level, daughter, now);
        }
        daughter.standing.follow(overgrowth);
    }

    private static void mends(ServerLevel level, OvergrowthState.Daughter daughter, long now)
    {
        long alone = now - daughter.struck;
        if (daughter.body.equals(DaughterRules.Body.WHOLE) || alone <= 0 || alone % DaughterRules.MENDS != 0)
            return;
        int whorls = daughter.body.whorls();
        daughter.body = daughter.body.mended(1);
        if (daughter.body.whorls() > whorls)
            Monstrances.sound(level, daughter.standing.headAt(), VoidHeartSounds.MONSTRANCE_UNFURLS, 1.2F);
        if (daughter.body.equals(DaughterRules.Body.WHOLE))
            daughter.cutters.clear();
    }

    // Its one move

    private static void snaps(ServerLevel level, OvergrowthState.Overgrowth overgrowth, OvergrowthState.Daughter daughter)
    {
        if (daughter.rests > 0)
            daughter.rests--;
        if (daughter.snaps < 0)
        {
            if (daughter.rests == 0 && !within(level, overgrowth).isEmpty())
                snap(level, daughter);
            return;
        }
        if (++daughter.snaps == DaughterRules.LIES_FLAT)
        {
            Monstrances.sound(level, daughter.standing.headAt(), VoidHeartSounds.DAUGHTER_SNAPS, 1);
            var foot = daughter.standing.position();
            var source = level.damageSources().source(Changelings.BLOW, daughter.standing);
            for (var living : within(level, overgrowth))
                if (living.hurtServer(level, source, DaughterRules.SNAP))
                    living.knockback(THROWS, foot.x - living.getX(), foot.z - living.getZ(), source, DaughterRules.SNAP);
        }
        if (daughter.snaps >= DaughterRules.OPENS_AGAIN)
            daughter.snaps = -1;
    }

    static void snap(ServerLevel level, OvergrowthState.Daughter daughter)
    {
        daughter.snaps = 0;
        daughter.rests = DaughterRules.SNAPS_EVERY;
        daughter.standing.snaps(level);
        Monstrances.sound(level, daughter.standing.headAt(), VoidHeartSounds.DAUGHTER_FLATTENS, 1);
    }

    /** Whoever stands where it shuts and isn't spared. */
    private static List<LivingEntity> within(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var foot = Vec3.atBottomCenterOf(overgrowth.spot);
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(overgrowth.spot).inflate(DaughterRules.REACH + 1), living -> Changelings.hunts(level, living)
                && DaughterRules.reaches(living.position().subtract(foot).horizontalDistance(), living.getY() - foot.y, living.getBbWidth()));
    }

    // Cutting it down

    static boolean struck(ServerLevel level, DaughterFlower struck, DamageSource source, float amount)
    {
        var overgrowth = of(level, struck);
        if (overgrowth == null || amount <= 0 || !(source.getEntity() instanceof ServerPlayer player))
            return false;
        var daughter = overgrowth.daughter;
        OvergrowthTruce.get(level).breaks(player);
        daughter.cutters.add(player.getUUID());
        daughter.struck = level.getGameTime();
        int whorls = daughter.body.whorls();
        daughter.body = daughter.body.struck(Runners.harm(player, source, amount));
        OvergrowthState.get(level).setDirty();
        var head = struck.headAt();
        struck.flinches(level);
        Monstrances.sound(level, head, daughter.body.whorls() < whorls ? VoidHeartSounds.DAUGHTER_PEELS : VoidHeartSounds.DAUGHTER_STRUCK, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PINK_PETALS.defaultBlockState()), head.x, head.y, head.z, 10, 0.5, 0.2, 0.5, 0.05);
        if (daughter.body.cut())
            cut(level, overgrowth);
        else if (Changelings.harms(level, player))
            for (var host : level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(overgrowth.tally.stage().reach), Changelings::holds))
                Changelings.rouse(host, player);
        return true;
    }

    /** Cut down by hand: a seed of one rare gene to each who struck it, and its runner dries back to its mother, who may throw another in a while. */
    static void cut(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        for (var cutter : overgrowth.daughter.cutters)
            if (level.getPlayerByUUID(cutter) instanceof ServerPlayer player)
            {
                Milestone.DAUGHTER_GARDEN_CUT.reach(player);
                player.getInventory().placeItemBackInInventory(ScionItem.of(BudSeed.of(0, overgrowth.strains,
                        new SplittableRandom(overgrowth.seed ^ cutter.getLeastSignificantBits()))), Prediction.SERVER_ONLY);
            }
        var mother = OvergrowthState.get(level).founded(overgrowth.daughter.mother);
        if (mother != null)
            for (var runner : List.copyOf(mother.runners))
                if (overgrowth.spot.equals(runner.rooted))
                    Runners.withers(level, mother, runner, RUNNER_AFTER);
        falls(level, overgrowth);
        Monstrances.tell(level, FALLS_KEY, overgrowth.spot);
    }

    /** Its flower dries, and from where it stood its Verdure turns as in any autumn, leaving no scar. */
    private static void falls(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        Autumns.begin(level, overgrowth, true);
        if (overgrowth.daughter.standing == null)
            return;
        overgrowth.daughter.standing.wither();
        Monstrances.sound(level, overgrowth.daughter.standing.headAt(), VoidHeartSounds.DAUGHTER_FALLS, 1);
    }

    /** With their mother closed they all go at once, wherever they are, and what she threw with them. */
    static void close(ServerLevel level, OvergrowthState state, OvergrowthState.Overgrowth mother)
    {
        for (var overgrowth : List.copyOf(state.overgrowths))
            if (overgrowth.daughter != null && overgrowth.daughter.mother.equals(mother.spot))
                falls(level, overgrowth);
        for (var runner : List.copyOf(mother.runners))
            Runners.withers(level, mother, runner, RUNNER_AFTER);
    }

    static OvergrowthState.Overgrowth of(ServerLevel level, DaughterFlower standing)
    {
        return OvergrowthState.get(level).overgrowths.stream().filter(any -> any.daughter != null && any.daughter.standing == standing).findFirst().orElse(null);
    }

    /** Takes all a Monstrance threw away with it as if it had never been, or one daughter with its runner, for review. */
    static void forget(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var state = OvergrowthState.get(level);
        for (var runner : List.copyOf(overgrowth.runners))
        {
            var daughter = runner.rooted == null ? null : state.founded(runner.rooted);
            if (daughter != null)
                Monstrances.forget(level, daughter);
            Runners.forget(level, overgrowth, runner);
        }
        if (overgrowth.daughter == null)
            return;
        if (overgrowth.daughter.standing != null)
            overgrowth.daughter.standing.discard();
        var mother = state.founded(overgrowth.daughter.mother);
        if (mother != null)
            for (var runner : List.copyOf(mother.runners))
                if (overgrowth.spot.equals(runner.rooted))
                    Runners.forget(level, mother, runner);
    }
}
