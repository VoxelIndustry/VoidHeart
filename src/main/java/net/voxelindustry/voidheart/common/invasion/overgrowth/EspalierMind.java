package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.FruitBursts;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.TemperTouch;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Seat;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * What an Espalier does: goes after whoever it hunts with its flat side to them, or edge on where its arms would catch, and has one arm at a time draw back and
 * strike, by the pure {@link EspalierRules}. It hunts as Changelings do.
 */
final class EspalierMind
{
    private static final double SIGHT = 24, LOSES = 36, REGARDS = 9;
    private static final int    LOOKS_EVERY = 10, PATHS_EVERY = 8, WANDERS_ODDS = 160;
    private static final double WANDERS_AT = 0.75;
    /** How near its foe it stops, across the ground. */
    private static final double STOPS = 2;
    /** How fast it turns, in degrees a tick: slowly enough that its back is worth getting to. */
    private static final float  TURNS = 4;
    /** How far along its way it looks for room for its arms, in steps of its path, and how long it stays edge on at least, in ticks. */
    private static final int    AHEAD = 3, EDGED = 30;
    /** Where along an arm it is felt for room, and how far over its seat, in blocks. */
    private static final double[] ALONG = { 1, 1.6, 2.2, 2.6 }, OVER = { 0.3, 1 };
    /** From how near its foe it turns to them rather than the way it goes, edge on. */
    private static final double NEARS = 5;

    private final Espalier tree;
    private final int[]    rests = new int[EspalierShape.ARMS];
    private @Nullable LivingEntity foe, striker;
    private int unseen, spaced, edged, mends;

    EspalierMind(Espalier tree)
    {
        this.tree = tree;
    }

    void struckBy(LivingEntity by)
    {
        striker = by;
        if (foe == null || foe instanceof BarrenGraft || tree.distanceToSqr(by) < tree.distanceToSqr(foe))
            hunt(by);
    }

    private void hunt(@Nullable LivingEntity living)
    {
        foe = living;
        unseen = 0;
        tree.setTarget(living);
    }

    void tick(ServerLevel level)
    {
        if (spaced > 0)
            spaced--;
        if (edged > 0)
            edged--;
        for (int arm = 0; arm < rests.length; arm++)
            if (rests[arm] > 0)
                rests[arm]--;
        if ((tree.tickCount + tree.getId()) % LOOKS_EVERY == 0)
            look(level);
        mend(level);
        boolean busy = false;
        for (int arm = 0; arm < rests.length; arm++)
            busy |= strikes(level, arm);
        if (busy)
            tree.getNavigation().stop();
        else if (foe != null)
            pursue();
        else
            idle(level);
    }

    private void look(ServerLevel level)
    {
        if (striker != null && (!striker.isAlive() || striker.level() != level || striker instanceof Player player && !Changelings.harms(level, player)))
            striker = null;
        var graft = Grafts.sought(level, tree);
        if (striker == null && graft != foe && (graft != null || foe instanceof BarrenGraft))
            hunt(graft);
        if (foe instanceof BarrenGraft)
            return;
        if (foe != null)
        {
            unseen = tree.getSensing().hasLineOfSight(foe) ? 0 : unseen + LOOKS_EVERY;
            if (foe.level() != level || foe.distanceToSqr(tree) > LOSES * LOSES || unseen > ChangelingRules.FORGETS_TICKS || !foe.isAlive()
                    || foe != striker && !Changelings.hunts(level, foe))
            {
                if (foe == striker)
                    striker = null;
                hunt(null);
            }
        }
        // Whoever struck it while it was after someone nearer comes next, or is let go once out of reach
        if (foe == null && striker != null)
        {
            if (striker.distanceToSqr(tree) <= LOSES * LOSES)
                hunt(striker);
            else
                striker = null;
        }
        if (foe != null)
            return;
        level.getEntitiesOfClass(LivingEntity.class, tree.getBoundingBox().inflate(SIGHT), living -> living != tree && Changelings.hunts(level, living)).stream()
                .sorted(Comparator.comparingDouble(tree::distanceToSqr))
                .filter(living -> tree.distanceToSqr(living) <= SIGHT * SIGHT && tree.getSensing().hasLineOfSight(living))
                .findFirst().ifPresent(this::hunt);
    }

    private Allele temper(int arm)
    {
        return tree.boughs().arms().get(arm).strain().expressed(Locus.TEMPER);
    }

    private int side(int arm)
    {
        return EspalierShape.side(tree.boughs().seed(), arm);
    }

    // Its blows

    /** Takes an arm through its blow. Whether that keeps the tree where it stands. */
    private boolean strikes(ServerLevel level, int which)
    {
        var arm = tree.boughs().arms().get(which);
        int age = (int) tree.bearingFor(which);
        if (arm.bearing() == Bearing.DRAWN)
        {
            if (foe == null || !foe.isAlive())
            {
                tree.turn(which, Bearing.HELD, Seat.FOOT);
                return false;
            }
            watch(foe);
            var blow = EspalierRules.blow(temper(which));
            if (age < EspalierRules.SETTLES)
            {
                if (arm.aim().z() > 0)
                    turn(toward(foe.position()));
            }
            else if (age == EspalierRules.SETTLES)
            {
                var at = tree.local(foe.position());
                tree.aim(which, arm.aim().z() > 0 ? EspalierRules.aims(blow, 0, at.x, at.y, at.z) : EspalierRules.aims(blow, side(which), at.x, at.y, Mth.clamp(at.z, -0.4, 0.4)));
            }
            else if (age >= EspalierRules.WIND_UP)
            {
                tree.turn(which, Bearing.STRUCK, arm.aim());
                tree.sound(VoidHeartSounds.ESPALIER_STRIKES, 1);
            }
            return true;
        }
        if (arm.bearing() != Bearing.STRUCK)
            return false;
        if (age == EspalierRules.LANDS)
            lands(level, which, arm.aim());
        if (age >= EspalierRules.LANDS + EspalierRules.STAYS + EspalierRules.RETURNS)
            tree.turn(which, Bearing.HELD, Seat.FOOT);
        return age < EspalierRules.LANDS + EspalierRules.STAYS;
    }

    private void draw(int which, Vec3 at)
    {
        var blow = EspalierRules.blow(temper(which));
        tree.turn(which, Bearing.DRAWN, EspalierRules.aims(blow, side(which), at.x, at.y, at.z));
        rests[which] = EspalierRules.WIND_UP + EspalierRules.LANDS + EspalierRules.STAYS + EspalierRules.RETURNS + EspalierRules.ARM_RESTS;
        spaced = EspalierRules.WIND_UP + EspalierRules.LANDS + EspalierRules.SPACED;
        tree.sound(VoidHeartSounds.ESPALIER_DRAWS, 1);
    }

    /** For review: the first arm that can, at whatever is hunted or straight ahead of it. */
    boolean strikes()
    {
        var arms = tree.boughs().arms();
        for (int arm = 0; arm < arms.size(); arm++)
            if (arms.get(arm).bearing() == Bearing.HELD && foe != null)
            {
                draw(arm, new Vec3(0, 0, 2));
                return true;
            }
        return false;
    }

    private void lands(ServerLevel level, int which, Seat aim)
    {
        var temper = temper(which);
        var blow = EspalierRules.blow(temper);
        var at = tree.world(aim);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AZALEA_LEAVES.defaultBlockState()), at.x, at.y + 0.4, at.z, 24, blow.sweeps() ? 1.4 : 0.6, 0.3,
                blow.sweeps() ? 1.4 : 0.6, 0.08);
        if (temper == Allele.SNARING && foe != null)
            shed(level, FruitTaste.CLINGING, tree.distanceToSqr(foe) > blow.reach() * blow.reach() * 1.2 ? at : foe.position());
        else if (temper == Allele.SOPORIFIC)
            shed(level, FruitTaste.DROWSY, at.add(0, 0.8, 0));
        var struck = level.getEntitiesOfClass(LivingEntity.class, tree.getBoundingBox().inflate(4.5, 2, 4.5), living -> hits(level, living)).stream().filter(living ->
        {
            var local = tree.local(living.position());
            return EspalierRules.tells(blow, aim, local.x, local.y, local.z);
        }).sorted(Comparator.comparingDouble(living -> living.distanceToSqr(at))).toList();
        for (var living : temper == Allele.HUNGRY && !struck.isEmpty() ? List.of(struck.getFirst()) : struck)
            strike(level, which, temper, blow, living);
    }

    private boolean hits(ServerLevel level, LivingEntity living)
    {
        return living != tree && !tree.hasPassenger(living) && living.isAlive() && (living == foe || living == striker || Changelings.hunts(level, living)) && tree.hasLineOfSight(living);
    }

    private void strike(ServerLevel level, int which, Allele temper, EspalierRules.Blow blow, LivingEntity living)
    {
        float before = living.getHealth();
        var source = level.damageSources().source(Changelings.BLOW, tree);
        if (!living.hurtServer(level, source, EspalierRules.harm(temper, before, living.getMaxHealth())))
            return;
        if (blow.hurls() > 0)
            living.knockback(blow.hurls(), tree.getX() - living.getX(), tree.getZ() - living.getZ(), source, blow.harm());
        var host = tree.host(which);
        float fed = ChangelingRules.feeds(temper, before - Math.max(living.getHealth(), 0));
        if (host != null && fed > 0)
            host.heal(fed);
        var touch = TemperTouch.grown(temper, TerrainFire.shrugsOff(living));
        GlebeTempers.lay(level, null, touch, living);
        GlebeTempers.brought(level, null, touch, living, TemperContact.Source.GRAFT);
    }

    private void shed(ServerLevel level, FruitTaste taste, Vec3 at)
    {
        FruitBursts.shed(level, taste, at, living -> !tree.hasPassenger(living) && (living == foe || Changelings.hunts(level, living)));
    }

    private void mend(ServerLevel level)
    {
        if (++mends < EspalierRules.MENDS_EVERY)
            return;
        mends = 0;
        var arms = tree.boughs().arms();
        for (int mender = 0; mender < arms.size(); mender++)
        {
            if (!arms.get(mender).able() || temper(mender) != Allele.NOURISHING)
                continue;
            for (int other = 0; other < arms.size(); other++)
            {
                var host = other == mender || !arms.get(other).able() ? null : tree.host(other);
                if (host == null || host.getHealth() >= host.getMaxHealth())
                    continue;
                host.heal(EspalierRules.MENDS);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, host.getX(), host.getY(0.6), host.getZ(), 5, 0.4, 0.3, 0.4, 0);
            }
        }
    }

    // Where it goes and which way it stands

    private void pursue()
    {
        watch(foe);
        var at = tree.local(foe.position());
        boolean seen = tree.getSensing().hasLineOfSight(foe);
        if (seen && spaced == 0)
        {
            int arm = ready(at);
            if (arm >= 0)
            {
                draw(arm, at);
                return;
            }
        }
        stand(foe.position().subtract(tree.position()).horizontalDistance() < NEARS && seen ? toward(foe.position()) : ways(), toward(foe.position()));
        if (at.horizontalDistance() <= STOPS && seen && Math.abs(at.y) < 2)
            tree.getNavigation().stop();
        else if ((tree.tickCount + tree.getId()) % PATHS_EVERY == 0)
            tree.getNavigation().moveTo(foe, 1);
    }

    /** The arm longest rested that reaches somebody standing so, or -1. */
    private int ready(Vec3 at)
    {
        var arms = tree.boughs().arms();
        boolean alone = arms.stream().filter(EspalierBoughs.Arm::able).count() <= 1;
        int first = tree.getRandom().nextInt(arms.size());
        for (int i = 0; i < arms.size(); i++)
        {
            int arm = (first + i) % arms.size();
            if (rests[arm] == 0 && arms.get(arm).bearing() == Bearing.HELD && !EspalierRules.onlyMends(temper(arm), alone)
                    && EspalierRules.reaches(EspalierRules.blow(temper(arm)), side(arm), at.x, at.y, at.z))
                return arm;
        }
        return -1;
    }

    private void idle(ServerLevel level)
    {
        var parent = level.getNearestPlayer(tree.getX(), tree.getY(), tree.getZ(), REGARDS, player -> !player.isSpectator() && OvergrowthTruce.get(level).spares(player.getUUID()));
        if (parent != null && tree.getSensing().hasLineOfSight(parent))
        {
            tree.getNavigation().stop();
            watch(parent);
            stand(toward(parent.position()), toward(parent.position()));
            return;
        }
        if (!tree.getNavigation().isDone())
        {
            stand(ways(), ways());
            return;
        }
        if (tree.getRandom().nextInt(WANDERS_ODDS) != 0)
            return;
        var overgrowth = OvergrowthState.get(level).founded(tree.home());
        double reach = overgrowth == null ? 24 : overgrowth.tally.stage().reach;
        var home = Vec3.atBottomCenterOf(tree.home());
        var spot = home.distanceTo(tree.position()) > reach ? LandRandomPos.getPosTowards(tree, 14, 6, home) : LandRandomPos.getPos(tree, 12, 5);
        if (spot != null && (spot.distanceTo(home) <= reach || spot.distanceTo(home) < tree.position().distanceTo(home)))
            tree.getNavigation().moveTo(spot.x, spot.y, spot.z, WANDERS_AT);
    }

    /** Its eye turned on somebody. */
    private void watch(LivingEntity living)
    {
        tree.getLookControl().setLookAt(living.getX(), living.getEyeY() - (EspalierShape.EYE - Espalier.LOOKS_FROM), living.getZ(), 12, 80);
    }

    private float toward(Vec3 at)
    {
        return (float) Math.toDegrees(Math.atan2(tree.getX() - at.x, at.z - tree.getZ()));
    }

    /** The way its path goes on, or the way it stands without one. */
    private float ways()
    {
        var path = tree.getNavigation().getPath();
        return path == null || path.isDone() ? tree.getYRot() : toward(path.getNextEntityPos(tree));
    }

    /** Turns it flat to one way where its arms have room, now and along its path, or else edge on to it, with an arm that can strike toward whoever it hunts. */
    private void stand(float way, float foeward)
    {
        if (!room(tree.position(), way) || !room(tree.position(), tree.getYRot()) || !roomAhead())
            edged = EDGED;
        if (edged == 0)
        {
            turn(foe == null ? way : foeward);
            return;
        }
        float ahead = nearest(way, 0), behind = nearest(way, 1);
        turn(ahead == behind ? ahead : Math.abs(Mth.wrapDegrees(ahead - tree.getYRot())) <= Math.abs(Mth.wrapDegrees(behind - tree.getYRot())) ? ahead : behind);
    }

    /** One of the two ways to stand edge on to a way, the other if only that has an arm on it that can strike. */
    private float nearest(float way, int which)
    {
        int side = which == 0 ? 1 : -1;
        boolean able = able(side), other = able(-side);
        return way + (able || !other ? side : -side) * 90;
    }

    private boolean able(int side)
    {
        var arms = tree.boughs().arms();
        for (int arm = 0; arm < arms.size(); arm++)
            if (side(arm) == side && arms.get(arm).able())
                return true;
        return false;
    }

    private void turn(float yaw)
    {
        tree.setYRot(Mth.approachDegrees(tree.getYRot(), yaw, TURNS));
    }

    private boolean roomAhead()
    {
        var path = tree.getNavigation().getPath();
        if (path == null)
            return true;
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + AHEAD); i++)
        {
            var at = path.getEntityPosAtNode(tree, i);
            if (at.distanceToSqr(tree.position()) > 0.25 && !room(at, toward(at)))
                return false;
        }
        return true;
    }

    /** Whether those arms that still bear somebody would hang clear of anything but leaves, standing so. */
    private boolean room(Vec3 foot, float yaw)
    {
        var boughs = tree.boughs();
        for (int arm = 0; arm < boughs.arms().size(); arm++)
        {
            int side = side(arm);
            if (side == 0 || boughs.arms().get(arm).bearing() == Bearing.BARE)
                continue;
            double high = EspalierShape.rest(boughs.seed(), arm).y();
            for (double along : ALONG)
                for (double over : OVER)
                {
                    var at = BlockPos.containing(Espalier.world(foot, yaw, new Seat(side * along, high + over, 0)));
                    var state = tree.level().getBlockState(at);
                    if (!state.is(BlockTags.LEAVES) && !state.getCollisionShape(tree.level(), at).isEmpty())
                        return false;
                }
        }
        return true;
    }
}
