package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a {@link Nuncio} goes for and does about it, by the pure {@link NuncioRules}. */
final class NuncioMind
{
    static final ResourceKey<DamageType> CLAP = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "nuncio"));

    private static final int    LOOKS_EVERY = 10, PATHS_EVERY = 10;
    /** How near its foe it stops, how far it goes about with nobody to go for and how often, and from how near it regards whoever it spares, in blocks and ticks. */
    private static final double STOPS_AT = 1.8, STROLLS = 5, REGARDS = 10;
    private static final int    STROLLS_EVERY = 260;
    private static final double STROLLS_AT = 0.6;
    /** How far it goes from a graft on its Monstrance's stem while that takes, in blocks. */
    private static final double WATCHES = 9;
    /** How far it keeps off somebody it can't come up to, so as to see them, in blocks. */
    private static final double KEEPS_OFF = 7;
    /** How near its flower's stem it would brush against it, and how far to the side it goes by, in blocks. */
    private static final double CLEARS = 1.5, PASSES = 2.4;
    /** How long it goes after a creature to lay its hands on, in ticks. */
    private static final int    GOES_AFTER = 140, TRIES_AGAIN = 60;
    /** How many eggs a tick fall as it gives them, and how hard they part. */
    private static final int    FALL_TOGETHER = 2;
    private static final double PARTS = 0.07;
    /** How long a flung egg is in the air, by how far, in ticks. */
    private static final int    FLIES = 14;
    private static final double FLIES_FURTHER = 1.1;
    private static final double THROWS = 1.1;
    /** How long it takes its hands off whatever it bowed over, as its bow was when it was stopped. */
    private static final int    BOWS_IN = 14;

    private final Nuncio            nuncio;
    private final NuncioRules.Rests rests = new NuncioRules.Rests();

    private @Nullable LivingEntity foe, striker;
    private boolean seen, reached;
    private int     unseen, kept, calm, fills;
    /** What it goes to lay its hands on, and for how long it has. */
    private @Nullable Mob lays;
    private int     goes;
    private @Nullable Vec3 strolls;

    private final Map<UUID, Blessing> blessings = new HashMap<>();

    private static final class Blessing
    {
        final long until;
        int        left = NuncioRules.SHEDS;

        private Blessing(long until)
        {
            this.until = until;
        }
    }

    NuncioMind(Nuncio nuncio)
    {
        this.nuncio = nuncio;
    }

    void struckBy(LivingEntity by)
    {
        striker = by;
        if (foe == null || nuncio.distanceToSqr(by) < nuncio.distanceToSqr(foe))
            hunt(by);
        // It turns to wherever a blow came from, seeing nobody behind it
        if (nuncio.move() == Move.STANDS && foe == by)
            nuncio.face(by.position());
    }

    private void hunt(@Nullable LivingEntity living)
    {
        if (foe != living)
        {
            unseen = 0;
            kept = 0;
        }
        foe = living;
        nuncio.setTarget(living);
    }

    void tick(ServerLevel level)
    {
        rests.tick();
        if (nuncio.move() != Move.GIVES && nuncio.move() != Move.COMES && ++fills >= NuncioRules.LAYS_EVERY)
        {
            fills = 0;
            if (nuncio.lay())
                nuncio.sound(VoidHeartSounds.NUNCIO_LAYS, 0.8F, 1);
        }
        if ((nuncio.tickCount + nuncio.getId()) % LOOKS_EVERY == 0)
            look(level);
        if (nuncio.isInWater())
            nuncio.getJumpControl().jump();
        if (nuncio.move() != Move.STANDS)
        {
            nuncio.getNavigation().stop();
            acts(level, nuncio.move(), nuncio.age());
            return;
        }
        if (nuncio.tickCount % NuncioRules.MENDS_EVERY == 0 && NuncioRules.mends(foe != null, seen, kept, calm))
            nuncio.heal(NuncioRules.MENDS);
        var next = NuncioRules.next(sight(level), rests);
        if (next == Move.LAYS)
        {
            if (lays == null)
            {
                lays = creature(level);
                goes = 0;
            }
        }
        else if (next != Move.STANDS)
        {
            begin(next);
            return;
        }
        walk(level);
    }

    private NuncioRules.Sight sight(ServerLevel level)
    {
        double beside = foe == null ? Double.MAX_VALUE : Math.sqrt(nuncio.getBoundingBox().distanceToSqr(foe.getBoundingBox()));
        // Somebody up a pillar beside it isn't within reach for that
        if (foe != null && !within(foe))
            beside = Math.max(beside, NuncioRules.CLAPS_AT + 0.1);
        // With nobody to fight it lets creatures be, or it would go through them all
        boolean creature = lays != null || (foe != null || graft(level)) && rests.lays == 0 && nuncio.tickCount % LOOKS_EVERY == 0 && nuncio.room() > 0 && creature(level) != null;
        return new NuncioRules.Sight(foe != null, seen, foe instanceof ServerPlayer, beside, kept, nuncio.eggs(), nuncio.room(), creature);
    }

    /** Whether its hands come to somebody, as high up or down as they stand. */
    private boolean within(LivingEntity living)
    {
        return NuncioRules.level(living.getY() - nuncio.getY());
    }

    private void begin(Move move)
    {
        nuncio.getNavigation().stop();
        nuncio.begin(move);
        switch (move)
        {
            case GIVES -> nuncio.sound(VoidHeartSounds.NUNCIO_RAISES, 2, 1);
            case LAYS -> nuncio.sound(VoidHeartSounds.NUNCIO_BOWS, 1.2F, 1);
            case BLESSES -> nuncio.sound(VoidHeartSounds.NUNCIO_BLESSES, 1.4F, 1);
            case CLAPS -> nuncio.sound(VoidHeartSounds.NUNCIO_SPREADS, 1.2F, 1);
            default ->
            {
            }
        }
    }

    // Who it goes for

    private boolean graft(ServerLevel level)
    {
        var overgrowth = Nuncios.of(level, nuncio);
        return overgrowth != null && overgrowth.graft != null && overgrowth.graft.standing != null && !overgrowth.graft.taken();
    }

    private void look(ServerLevel level)
    {
        if (striker != null && (!striker.isAlive() || striker.level() != level || striker instanceof ServerPlayer player && !Changelings.harms(level, player)
                || nuncio.distanceTo(striker) > NuncioRules.LOSES))
            striker = null;
        var players = level.players().stream().filter(player -> Changelings.hunts(level, player) && nuncio.sees(player))
                .sorted(Comparator.comparingDouble(nuncio::distanceToSqr)).toList();
        LivingEntity target = FightParties.target(nuncio, players);
        if (target != null && !(foe != null && foe == striker && nuncio.sees(foe) && !(foe instanceof ServerPlayer)))
            hunt(target);
        else if (foe != null && (!foe.isAlive() || foe.level() != level || foe != striker && !Changelings.hunts(level, foe) || nuncio.distanceTo(foe) > NuncioRules.LOSES
                || unseen > NuncioRules.FORGETS))
            hunt(null);
        if (foe == null)
            level.getEntitiesOfClass(LivingEntity.class, nuncio.getBoundingBox().inflate(NuncioRules.SIGHT / 2), living -> Changelings.hunts(level, living) && nuncio.sees(living))
                    .stream().min(Comparator.comparingDouble(nuncio::distanceToSqr)).ifPresent(this::hunt);
        seen = foe != null && nuncio.sees(foe);
        unseen = seen ? 0 : unseen + LOOKS_EVERY;
        calm = foe != null ? 0 : calm + LOOKS_EVERY;
        kept = foe == null || reached ? 0 : kept + LOOKS_EVERY;
        blessings.values().removeIf(blessing -> level.getGameTime() > blessing.until);
    }

    /** The nearest creature it could split in two. */
    private @Nullable Mob creature(ServerLevel level)
    {
        return level.getEntitiesOfClass(Mob.class, nuncio.getBoundingBox().inflate(NuncioRules.LAYS_AT), this::splits).stream()
                .filter(mob -> nuncio.keepsTo(level, mob.blockPosition()) && nuncio.hasLineOfSight(mob)).min(Comparator.comparingDouble(nuncio::distanceToSqr)).orElse(null);
    }

    private boolean splits(Mob mob)
    {
        return mob.isAlive() && NuncioBrood.doubles(mob) && !mob.isVehicle();
    }

    // Where it goes

    private void walk(ServerLevel level)
    {
        if (lays != null)
        {
            if (!splits(lays) || ++goes > GOES_AFTER)
            {
                lays = null;
                rests.lays = TRIES_AGAIN;
            }
            else if (Math.sqrt(nuncio.getBoundingBox().distanceToSqr(lays.getBoundingBox())) <= NuncioRules.BOWS_AT - 1 && Math.abs(nuncio.round(lays.position())) < 25)
            {
                begin(Move.LAYS);
                return;
            }
            else
            {
                if (Math.sqrt(nuncio.getBoundingBox().distanceToSqr(lays.getBoundingBox())) <= NuncioRules.BOWS_AT - 1)
                {
                    nuncio.getNavigation().stop();
                    nuncio.face(lays.position());
                }
                else
                    goTo(level, lays.position(), 1.2);
                return;
            }
        }
        if (foe != null && (!graft(level) || foe.position().distanceTo(Vec3.atBottomCenterOf(nuncio.home())) <= WATCHES))
        {
            double beside = Math.sqrt(nuncio.getBoundingBox().distanceToSqr(foe.getBoundingBox()));
            if (seen && beside <= STOPS_AT && within(foe))
            {
                reached = true;
                nuncio.getNavigation().stop();
                nuncio.face(foe.position());
            }
            else
                hunts(level, foe);
            return;
        }
        strolls(level);
    }

    /** After its foe, or where it has them in sight if they are out of its reach over it: from right under them it would see nothing. */
    private void hunts(ServerLevel level, LivingEntity foe)
    {
        boolean finds = (nuncio.tickCount + nuncio.getId()) % PATHS_EVERY == 0;
        var way = finds ? path(level, foe.position()) : null;
        if (finds)
            reached = way != null && way.canReach() && nuncio.keepsTo(level, foe.blockPosition());
        var off = nuncio.position().subtract(foe.position()).multiply(1, 0, 1);
        if (reached || within(foe) || off.length() >= KEEPS_OFF)
        {
            if (way != null)
                nuncio.getNavigation().moveTo(way, 1);
        }
        else if (seen)
            nuncio.getNavigation().stop();
        else
            goTo(level, foe.position().multiply(1, 0, 1).add(0, nuncio.getY(), 0).add((off.lengthSqr() < 0.01 ? nuncio.getLookAngle().multiply(-1, 0, -1) : off).normalize()
                    .scale(KEEPS_OFF)), 1);
        if (nuncio.getNavigation().isDone())
            nuncio.face(foe.position());
    }

    private void goTo(ServerLevel level, Vec3 to, double pace)
    {
        if ((nuncio.tickCount + nuncio.getId()) % PATHS_EVERY != 0)
            return;
        var path = path(level, to);
        if (path != null)
            nuncio.getNavigation().moveTo(path, pace);
    }

    private @Nullable Path path(ServerLevel level, Vec3 to)
    {
        var kept = around(within(level, to));
        return nuncio.getNavigation().createPath(kept.x, kept.y, kept.z, 1);
    }

    /** The place itself, or one to the side of its flower if the stem stands in its way: no way it finds goes round what isn't a block. */
    private Vec3 around(Vec3 to)
    {
        var stem = Vec3.atBottomCenterOf(nuncio.home()).multiply(1, 0, 1);
        var from = nuncio.position().multiply(1, 0, 1);
        var way = to.multiply(1, 0, 1).subtract(from);
        double far = way.length();
        if (far < 1.0E-3)
            return to;
        way = way.scale(1 / far);
        double along = stem.subtract(from).dot(way);
        var past = from.add(way.scale(along)).subtract(stem);
        if (along <= 0 || along >= far || past.length() >= CLEARS)
            return to;
        var side = new Vec3(-way.z, 0, way.x);
        return stem.add(side.scale(past.dot(side) < 0 ? -PASSES : PASSES)).add(0, nuncio.getY(), 0);
    }

    /** The place itself, or the last on the way to it that its overgrowth's Verdure has come to. */
    private Vec3 within(ServerLevel level, Vec3 to)
    {
        if (nuncio.keepsTo(level, BlockPos.containing(to)))
            return to;
        var from = Vec3.atBottomCenterOf(nuncio.home());
        for (double share = 0.95; share > 0; share -= 0.05)
        {
            var at = from.lerp(to, share);
            var column = BlockPos.containing(at);
            if (nuncio.keepsTo(level, column))
                return new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()), at.z);
        }
        return from;
    }

    /** About before the flower, turning to whoever it spares that comes near. */
    private void strolls(ServerLevel level)
    {
        reached = true;
        var parent = level.getNearestPlayer(nuncio.getX(), nuncio.getY(), nuncio.getZ(), REGARDS, player -> !player.isSpectator() && OvergrowthTruce.get(level).spares(player.getUUID()));
        if (parent != null)
        {
            nuncio.getNavigation().stop();
            nuncio.face(parent.position());
            return;
        }
        if (strolls == null || nuncio.tickCount % STROLLS_EVERY == 0)
        {
            var flower = level.getEntitiesOfClass(Monstrance.class, new net.minecraft.world.phys.AABB(nuncio.home()).inflate(1)).stream().findFirst();
            var before = flower.map(standing -> Nuncios.place(level, nuncio.home(), standing.getYRot(), Nuncios.BEFORE)).orElseGet(() -> Vec3.atBottomCenterOf(nuncio.home()));
            var random = nuncio.getRandom();
            strolls = strolls == null || random.nextInt(3) == 0 ? before
                    : before.add((random.nextDouble() * 2 - 1) * STROLLS, 0, (random.nextDouble() * 2 - 1) * STROLLS);
        }
        if (nuncio.position().subtract(strolls).horizontalDistance() > 1.2)
            goTo(level, strolls, STROLLS_AT);
        else
            nuncio.getNavigation().stop();
    }

    // What it does

    private void acts(ServerLevel level, Move move, int age)
    {
        switch (move)
        {
            case GIVES -> gives(level, age);
            case LAYS -> lays(level, age);
            case BLESSES -> blesses(level, age);
            case CLAPS -> claps(level, age);
            case LOBS -> lobs(level, age);
            default ->
            {
            }
        }
        if (nuncio.move() == move && age >= move.ends)
        {
            rests.after(move);
            lays = null;
            nuncio.begin(Move.STANDS);
        }
    }

    private void gives(ServerLevel level, int age)
    {
        if (foe != null && age < Move.GIVES.tells / 2)
            nuncio.face(foe.position());
        if (age < Move.GIVES.tells || age >= Move.GIVES.ends)
            return;
        if (age == Move.GIVES.tells)
            nuncio.sound(VoidHeartSounds.NUNCIO_GIVES, 2, 1);
        for (int i = 0; i < FALL_TOGETHER; i++)
            if (nuncio.room() > 0)
                nuncio.lets(level, null, at -> at.subtract(nuncio.headAt()).multiply(1, 0, 1).normalize().scale(PARTS), false);
    }

    private void lays(ServerLevel level, int age)
    {
        if (age > Move.LAYS.tells)
            return;
        if (lays == null || !splits(lays) || nuncio.distanceTo(lays) > NuncioRules.BOWS_AT + 1.5)
        {
            stopped();
            return;
        }
        nuncio.face(lays.position());
        lays.getNavigation().stop();
        lays.setDeltaMovement(lays.getDeltaMovement().multiply(0, 1, 0));
        if (age % 4 == 0)
            level.sendParticles(ParticleTypes.WHITE_ASH, lays.getX(), lays.getY(0.8), lays.getZ(), 4, 0.3, 0.2, 0.3, 0.01);
        if (age < Move.LAYS.tells)
            return;
        // It dies of it, and so gets up as anything does that dies near one
        lays.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        lays = null;
    }

    /** A blow has it take its hands off whatever it was bowed over. */
    void stopped()
    {
        if (nuncio.move() != Move.LAYS || nuncio.age() >= Move.LAYS.tells)
            return;
        lays = null;
        nuncio.be(Move.LAYS.tells + 2 + Math.max(0, BOWS_IN - nuncio.age()));
    }

    private void blesses(ServerLevel level, int age)
    {
        if (!(foe instanceof ServerPlayer player) || age > Move.BLESSES.tells)
            return;
        nuncio.face(player.position());
        if (age < Move.BLESSES.tells || !nuncio.sees(player))
            return;
        blessings.put(player.getUUID(), new Blessing(level.getGameTime() + NuncioRules.BLESSED));
        player.addEffect(new MobEffectInstance(VoidHeartEffects.BLESSED, NuncioRules.BLESSED), nuncio);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.NUNCIO_BLESSED, player.getSoundSource(), 1.2F, 1);
        level.sendParticles(ParticleTypes.WHITE_ASH, player.getX(), player.getY(0.9), player.getZ(), 24, 0.4, 0.3, 0.4, 0.02);
    }

    /** Whoever it blessed has something hatch of every blow on its body, a few times. */
    void sheds(ServerLevel level, ServerPlayer player)
    {
        var blessing = blessings.get(player.getUUID());
        if (blessing == null || blessing.left == 0 || level.getGameTime() > blessing.until || nuncio.room() == 0)
            return;
        blessing.left--;
        var way = player.position().subtract(nuncio.position()).multiply(1, 0, 1).normalize();
        var kinds = nuncio.kinds();
        NuncioBrood.hatch(level, nuncio, kinds.get(nuncio.getRandom().nextInt(kinds.size())), nuncio.position().add(way.scale(0.9)), nuncio.getYRot());
        if (blessing.left == 0)
            player.removeEffect(VoidHeartEffects.BLESSED);
    }

    private void claps(ServerLevel level, int age)
    {
        if (foe != null && age < Move.CLAPS.tells - 5)
            nuncio.face(foe.position());
        if (age != Move.CLAPS.tells)
            return;
        nuncio.sound(VoidHeartSounds.NUNCIO_CLAPS, 1.8F, 1);
        var hands = nuncio.world(nuncio.posture(0).hand(true).wrist());
        level.sendParticles(ParticleTypes.POOF, hands.x, hands.y, hands.z, 10, 0.25, 0.3, 0.25, 0.03);
        var ahead = Vec3.directionFromRotation(0, nuncio.getYRot());
        var source = level.damageSources().source(CLAP, nuncio);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, nuncio.getBoundingBox().inflate(NuncioRules.CLAP_FAR), living -> living == foe || Changelings.hunts(level, living)))
        {
            var at = nuncio.local(living.position());
            if (NuncioRules.claps(at.x, at.y, at.z, living.getBbWidth() / 2) && nuncio.hasLineOfSight(living) && living.hurtServer(level, source, NuncioRules.CLAP))
                living.knockback(THROWS, -ahead.x, -ahead.z, source, NuncioRules.CLAP);
        }
    }

    private void lobs(ServerLevel level, int age)
    {
        if (foe == null || age > Move.LOBS.tells)
            return;
        nuncio.face(foe.position());
        if (age < Move.LOBS.tells)
            return;
        nuncio.sound(VoidHeartSounds.NUNCIO_LOBS, 1.2F, 1);
        var to = foe.position();
        nuncio.lets(level, nuncio.world(nuncio.posture(0).hand(false).wrist()), at -> NuncioEgg.flung(at, to, FLIES + (int) (at.distanceTo(to) * FLIES_FURTHER)), false);
    }

    /** At once, for review. */
    boolean does(ServerLevel level, Move move)
    {
        if (foe == null)
            level.players().stream().filter(player -> !player.isSpectator() && nuncio.distanceTo(player) <= NuncioRules.SIGHT).min(Comparator.comparingDouble(nuncio::distanceToSqr))
                    .ifPresent(this::hunt);
        if (move == Move.LAYS)
        {
            lays = creature(level);
            goes = 0;
            return lays != null;
        }
        begin(move);
        return true;
    }
}
