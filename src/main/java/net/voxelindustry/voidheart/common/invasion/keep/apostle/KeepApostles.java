package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Each keep's Apostle and the hall it folds: manifests one in the top hall once the city has risen and a player comes into it, its time come; runs its
 * fight's beats, casting its court, folding the hall and preaching; and turns the hall's units and back as {@link HallUnmaking} lays them, never leaving
 * anyone stranded, telling the players near so each draws them turning. What is under way isn't saved: the units turned when the world closed are put
 * back the first time the keep is loaded again.
 */
public final class KeepApostles
{
    private static final int    LOOK_EVERY = 10;
    private static final double TELL_REACH = 128;
    private static final int    PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** How far round the Apostle a player counts as before it, for the court it casts. */
    private static final double COURT_REACH = 14;

    private static final Map<Long, Court> COURTS   = new HashMap<>();
    private static final Set<Long>        RESTORED = new HashSet<>();

    private KeepApostles()
    {
    }

    public static void install()
    {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            // Courts stand in the overworld alone; a troop fallen elsewhere is none of theirs
            if (entity.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && entity instanceof KeepTroop troop
                    && !(troop instanceof Apostle) && !troop.isIllusion())
                fallenNear(level, troop);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            COURTS.clear();
            RESTORED.clear();
        });
    }

    /** One keep's Apostle and its hall, as they stand while the server runs. */
    static final class Court
    {
        @Nullable UUID apostle;
        long quietSince = -1;
        long strayFrom  = -1;
        long nextCourt;
        long nextUnmake;
        long nextSermon;
        final List<UUID>          illusions = new ArrayList<>();
        final List<Fallen>        fallen    = new ArrayList<>();
        final Map<Integer, Fold>  folds     = new HashMap<>();

        int busy()
        {
            int busy = 0;
            for (int unit : folds.keySet())
                busy |= 1 << unit;
            return busy;
        }
    }

    record Fallen(EntityType<?> type, Vec3 at)
    {
    }

    /** A unit turning, turned, or turning back. */
    static final class Fold
    {
        final int unit;
        long    start;
        boolean back;
        boolean cleared;
        boolean landed;
        long    landedAt;
        long    retryAt;

        Fold(int unit, long start)
        {
            this.unit = unit;
            this.start = start;
        }
    }

    private static Court court(long node)
    {
        return COURTS.computeIfAbsent(node, each -> new Court());
    }

    // The beat

    private static void tick(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return;
        long now = level.getGameTime();
        for (var keep : List.copyOf(keeps.all()))
        {
            if (keep.base() == KeepBreach.NO_BASE || !level.isPositionEntityTicking(hallCentre(keep)))
                continue;
            settle(level, keep);
            var court = COURTS.get(keep.node());
            if (court != null && !court.folds.isEmpty())
                stepFolds(level, keep, court, now);
            if ((now + keep.node()) % LOOK_EVERY != 0)
                continue;
            var apostle = court == null ? null : living(level, court);
            if (apostle != null)
                beats(level, keep, court, apostle, now);
            else if (canManifest(keep, now))
            {
                var player = inHall(level, keep);
                if (player != null)
                    manifest(level, keep, player);
            }
        }
    }

    /**
     * Puts back once the units a keep had turned when the world last closed, before anything else turns one or stands up its court, so the record of
     * them is never written over while they still stand turned.
     */
    private static void settle(ServerLevel level, KeepBreach keep)
    {
        int unmade = keep.apostle().unmade();
        if (unmade != 0 && RESTORED.add(keep.node()) && !COURTS.containsKey(keep.node()))
            restore(level, keep, unmade);
    }

    private static boolean canManifest(KeepBreach keep, long now)
    {
        return !keep.isOutpost() && keep.stage().compareTo(KeepStage.CITY) >= 0 && courtRisen(keep) && now >= keep.apostle().nextAt();
    }

    /** Whether the court's screens have risen in its top hall. */
    public static boolean courtRisen(KeepBreach keep)
    {
        var pieces = keep.plan().pieces();
        for (var piece : pieces)
        {
            if (piece.name().equals("court"))
                return keep.raised() > piece.index();
        }
        return false;
    }

    private static @Nullable Apostle living(ServerLevel level, Court court)
    {
        if (court.apostle == null)
            return null;
        if (level.getEntity(court.apostle) instanceof Apostle apostle && apostle.isAlive())
            return apostle;
        court.apostle = null;
        return null;
    }

    /** The Apostle a keep has standing now, if any. */
    public static @Nullable Apostle apostleOf(ServerLevel level, KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        return court == null ? null : living(level, court);
    }

    // Where things are

    public static BlockPos hallCentre(KeepBreach keep)
    {
        return new BlockPos(keep.x(), keep.base() + HallUnmaking.FEET, keep.z());
    }

    /** Whether a place lies in the keep's top hall, where the Apostle keeps. */
    public static boolean inHall(KeepBreach keep, Vec3 at)
    {
        double dx = at.x - (keep.x() + 0.5), dz = at.z - (keep.z() + 0.5), dy = at.y - keep.base();
        return Math.abs(dx) < KeepPlan.KEEP_HALF && Math.abs(dz) < KeepPlan.KEEP_HALF && dy >= HallUnmaking.FEET - 0.5 && dy < HallUnmaking.FEET + 4;
    }

    /** Whether a place lies in the halls round its fight: the one below, its own, and the chamber over it. */
    private static boolean nearHall(KeepBreach keep, Vec3 at)
    {
        double dx = at.x - (keep.x() + 0.5), dz = at.z - (keep.z() + 0.5), dy = at.y - keep.base();
        return Math.abs(dx) < KeepPlan.KEEP_HALF && Math.abs(dz) < KeepPlan.KEEP_HALF && dy >= HallUnmaking.BELOW_FEET - 0.5 && dy < KeepPlan.KEEP_ROOF;
    }

    private static boolean fights(ServerPlayer player)
    {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    private static @Nullable ServerPlayer inHall(ServerLevel level, KeepBreach keep)
    {
        for (var player : level.players())
        {
            if (fights(player) && inHall(keep, player.position()))
                return player;
        }
        return null;
    }

    private static List<ServerPlayer> fighters(ServerLevel level, KeepBreach keep, Apostle apostle)
    {
        var fighters = new ArrayList<ServerPlayer>();
        for (var player : level.players())
        {
            if (fights(player) && (inHall(keep, player.position()) || player.distanceToSqr(apostle) <= COURT_REACH * COURT_REACH))
                fighters.add(player);
        }
        return fighters;
    }

    private static List<Vec3> spots(KeepBreach keep)
    {
        var spots = new ArrayList<Vec3>();
        for (int[] spot : HallUnmaking.of(keep.plan()).spots())
            spots.add(new Vec3(keep.x() + spot[0] + 0.5, keep.base() + spot[1], keep.z() + spot[2] + 0.5));
        return spots;
    }

    // Manifesting, withdrawing and falling

    /** Manifests a keep's Apostle in its top hall now, at the spot farthest from someone, whatever its stage and wait, for review. */
    public static @Nullable Apostle manifest(ServerLevel level, KeepBreach keep, @Nullable Entity from)
    {
        settle(level, keep);
        var court = court(keep.node());
        var standing = living(level, court);
        if (standing != null)
            return standing;
        var apostle = VoidHeartEntities.APOSTLE.create(level, EntitySpawnReason.EVENT);
        if (apostle == null)
            return null;
        Vec3 at = null;
        double farthest = -1;
        for (var spot : spots(keep))
        {
            double distance = from == null ? 0 : from.distanceToSqr(spot);
            if (distance > farthest)
            {
                farthest = distance;
                at = spot;
            }
        }
        float yaw = from == null ? 0 : (float) Math.toDegrees(Math.atan2(-(from.getX() - at.x), from.getZ() - at.z));
        apostle.snapTo(at.x, at.y, at.z, yaw, 0);
        apostle.setYHeadRot(yaw);
        apostle.setKeepNode(keep.node());
        apostle.setPost(BlockPos.containing(at), yaw);
        apostle.addTag(KeepHolding.COURT_TAG + keep.node());
        level.addFreshEntity(apostle);
        court.apostle = apostle.getUUID();
        long now = level.getGameTime();
        court.quietSince = -1;
        court.strayFrom = -1;
        court.nextCourt = now + ApostleBalance.COURT_FIRST;
        court.nextUnmake = now + ApostleBalance.UNMAKE_EVERY;
        court.nextSermon = now + ApostleBalance.SERMON_EVERY / 2;
        court.fallen.clear();
        smoke(level, at, 40);
        level.playSound(null, at.x, at.y + 1, at.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2, 0.5F);
        level.playSound(null, at.x, at.y + 1, at.z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 3, 0.4F);
        tell(level, keep, "voidheart.keep.apostle_manifests");
        return apostle;
    }

    /** Its hall left a while: it withdraws, and manifests whole when someone comes again. */
    private static void withdraw(ServerLevel level, Court court, Apostle apostle)
    {
        dispel(level, court);
        smoke(level, apostle.position(), 40);
        level.playSound(null, apostle.getX(), apostle.getY() + 1, apostle.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 2, 0.5F);
        apostle.discard();
        court.apostle = null;
    }

    /** Its fall: its court comes apart, the hall folds back on its own, and the next manifests after the wait. */
    static void fell(ServerLevel level, Apostle apostle)
    {
        var keeps = KeepState.get(level);
        var keep = keeps.get(apostle.keepNode());
        var court = COURTS.get(apostle.keepNode());
        if (court != null)
        {
            dispel(level, court);
            court.apostle = null;
            court.fallen.clear();
        }
        if (keep == null)
            return;
        keep.apostle().setNextAt(level.getGameTime() + ApostleBalance.RESPAWN_TICKS);
        keeps.changed();
        tell(level, keep, "voidheart.keep.apostle_fell");
    }

    /** Sends the next Apostle at once, for review. */
    public static void reset(ServerLevel level, KeepBreach keep)
    {
        keep.apostle().setNextAt(0);
        KeepState.get(level).changed();
    }

    /** A keep closed: its Apostle and court go with its army, and its hall is put back as it stands. */
    public static void closed(ServerLevel level, KeepBreach keep)
    {
        var court = COURTS.remove(keep.node());
        int unmade = keep.apostle().unmade();
        if (court != null)
        {
            dispel(level, court);
            unmade |= court.busy();
        }
        if (unmade != 0)
            restore(level, keep, unmade);
    }

    static void hurt(ServerLevel level, Apostle apostle)
    {
        var court = COURTS.get(apostle.keepNode());
        if (court != null)
            court.quietSince = -1;
    }

    // Its fight

    private static void beats(ServerLevel level, KeepBreach keep, Court court, Apostle apostle, long now)
    {
        court.illusions.removeIf(id -> !(level.getEntity(id) instanceof KeepTroop troop) || !troop.isAlive());
        boolean anyone = false;
        for (var player : level.players())
        {
            if (fights(player) && nearHall(keep, player.position()))
            {
                anyone = true;
                break;
            }
        }
        if (anyone)
            court.quietSince = -1;
        else if (court.quietSince < 0)
            court.quietSince = now;
        else if (now - court.quietSince >= ApostleBalance.WITHDRAW_TICKS)
        {
            withdraw(level, court, apostle);
            return;
        }

        // Fallen through a pit, it steps back into its hall
        if (inHall(keep, apostle.position()))
            court.strayFrom = -1;
        else if (court.strayFrom < 0)
            court.strayFrom = now;
        else if (now - court.strayFrom >= ApostleBalance.STRAY_TICKS)
        {
            var spots = spots(keep);
            blink(level, apostle, spots.get(level.getRandom().nextInt(spots.size())));
            court.strayFrom = -1;
        }

        if (!anyone)
            return;
        int parts = apostle.parts();
        if ((parts & ApostleFight.COURT) != 0 && now >= court.nextCourt)
        {
            castCourt(level, keep, court, apostle);
            court.nextCourt = now + ApostleBalance.COURT_EVERY;
        }
        if ((parts & ApostleFight.UNMAKING) != 0 && now >= court.nextUnmake)
        {
            unmakeOne(level, keep, apostle);
            court.nextUnmake = now + ApostleBalance.UNMAKE_EVERY;
        }
        if ((parts & ApostleFight.FERVOUR) != 0 && now >= court.nextSermon)
        {
            preach(level, court, apostle);
            court.nextSermon = now + ApostleBalance.SERMON_EVERY;
        }
    }

    /**
     * Its false court: the last comes apart, it blinks to one of the hall's spots, and each player before it sees a double of it on each other spot and
     * false Fallen beside them, all seen by that player alone.
     */
    static void castCourt(ServerLevel level, KeepBreach keep, Court court, Apostle apostle)
    {
        dispel(level, court);
        var spots = spots(keep);
        int[] placed = ApostleFight.courtSpots(spots.size(), ApostleBalance.DOUBLES, level.getRandom().nextLong());
        blink(level, apostle, spots.get(placed[0]));
        level.playSound(null, apostle.getX(), apostle.getEyeY(), apostle.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 2, 0.5F);
        for (int at = 1; at < placed.length; at++)
            smoke(level, spots.get(placed[at]), 20);
        var random = level.getRandom();
        for (var player : fighters(level, keep, apostle))
        {
            for (int at = 1; at < placed.length; at++)
            {
                var double_ = VoidHeartEntities.APOSTLE.create(level, EntitySpawnReason.EVENT);
                if (double_ == null)
                    continue;
                var spot = spots.get(placed[at]);
                double_.snapTo(spot.x, spot.y, spot.z, facing(spot, player.position()), 0);
                double_.makeDouble(player, apostle, at - 1);
                double_.addTag(KeepHolding.COURT_TAG + keep.node());
                level.addFreshEntity(double_);
                court.illusions.add(double_.getUUID());
            }
            for (int each = 0; each < ApostleBalance.FALSE_FALLEN; each++)
            {
                EntityType<? extends KeepTroop> type = random.nextBoolean() ? VoidHeartEntities.FALLEN_GUARD : VoidHeartEntities.FALLEN_HALLEBARDIER;
                var troop = type.create(level, EntitySpawnReason.EVENT);
                if (troop == null)
                    continue;
                var spot = spots.get(random.nextInt(spots.size()));
                var toward = new Vec3(keep.x() + 0.5, spot.y, keep.z() + 0.5).subtract(spot).normalize();
                var at = spot.add(toward.scale(1 + random.nextDouble()));
                troop.snapTo(at.x, at.y, at.z, facing(at, player.position()), 0);
                if (!level.noCollision(troop))
                    troop.snapTo(spot.x, spot.y, spot.z, facing(spot, player.position()), 0);
                troop.makeIllusion(player);
                troop.addTag(KeepHolding.COURT_TAG + keep.node());
                level.addFreshEntity(troop);
                court.illusions.add(troop.getUUID());
            }
        }
    }

    /** Casts a keep's false court now, beginning that part of its fight, for review: how many illusions it cast, or -1 with no Apostle standing. */
    public static int courtNow(ServerLevel level, KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        var apostle = court == null ? null : living(level, court);
        if (apostle == null)
            return -1;
        apostle.begin(ApostleFight.COURT);
        castCourt(level, keep, court, apostle);
        court.nextCourt = level.getGameTime() + ApostleBalance.COURT_EVERY;
        return court.illusions.size();
    }

    /** Preaches a keep's sermon now, beginning its fervour, for review: whether an Apostle stood to preach it. */
    public static boolean sermonNow(ServerLevel level, KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        var apostle = court == null ? null : living(level, court);
        if (apostle == null)
            return false;
        apostle.begin(ApostleFight.FERVOUR);
        preach(level, court, apostle);
        court.nextSermon = level.getGameTime() + ApostleBalance.SERMON_EVERY;
        return true;
    }

    /** How many illusions a keep's court holds now, for review. */
    public static int illusions(KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        return court == null ? 0 : court.illusions.size();
    }

    /** Where a keep's hall holds the Apostle's spots, for review. */
    public static List<Vec3> hallSpots(KeepBreach keep)
    {
        return spots(keep);
    }

    /** Every illusion of a court comes apart. */
    private static void dispel(ServerLevel level, Court court)
    {
        for (var id : court.illusions)
        {
            if (level.getEntity(id) instanceof KeepTroop troop)
                troop.unmake();
        }
        court.illusions.clear();
    }

    /** The real one turned another face: its doubles turn theirs to keep apart from it. */
    static void facesTurned(ServerLevel level, Apostle apostle)
    {
        var court = COURTS.get(apostle.keepNode());
        if (court == null)
            return;
        for (var id : court.illusions)
        {
            if (level.getEntity(id) instanceof Apostle double_ && !double_.isUnmade())
                double_.setFace(ApostleFight.doubleFace(apostle.face(), double_.which()));
        }
    }

    /** It folds a part of its hall that can turn without stranding anyone, never the floor it stands on. */
    public static boolean unmakeOne(ServerLevel level, KeepBreach keep, @Nullable Apostle apostle)
    {
        settle(level, keep);
        var court = court(keep.node());
        var hall = HallUnmaking.of(keep.plan());
        int skip = 0;
        if (apostle != null)
        {
            int under = KeepPlan.pack(apostle.getBlockX() - keep.x(), apostle.getBlockY() - 1 - keep.base(), apostle.getBlockZ() - keep.z());
            for (var unit : hall.units())
            {
                for (int place : unit.places())
                {
                    if (place == under)
                        skip |= 1 << unit.index();
                }
            }
        }
        int unit = hall.pick(court.busy(), skip, level.getRandom().nextLong());
        return unit >= 0 && turn(level, keep, unit);
    }

    /** Its sermon: the Fallen near it are driven into a frenzy, and some that fell in its fight climb back out of the floor. */
    static void preach(ServerLevel level, Court court, Apostle apostle)
    {
        double reach = ApostleBalance.SERMON_REACH;
        for (var troop : level.getEntitiesOfClass(KeepTroop.class, apostle.getBoundingBox().inflate(reach),
                troop -> troop.isAlive() && !(troop instanceof Apostle) && !troop.isUnmade()))
            troop.drive(ApostleBalance.FERVOUR_LASTS);
        level.playSound(null, apostle.getX(), apostle.getEyeY(), apostle.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 2.5F, 0.4F);
        level.playSound(null, apostle.getX(), apostle.getEyeY(), apostle.getZ(), apostle.getAmbientSound(), SoundSource.HOSTILE, 3, 0.5F);
        level.sendParticles(ParticleTypes.SCULK_SOUL, apostle.getX(), apostle.getEyeY(), apostle.getZ(), 16, 0.8, 0.4, 0.8, 0.04);
        for (int each = 0; each < ApostleBalance.RAISED_PER_SERMON && !court.fallen.isEmpty(); each++)
            raise(level, apostle, court.fallen.removeFirst());
    }

    private static void raise(ServerLevel level, Apostle apostle, Fallen fallen)
    {
        if (!(fallen.type().create(level, EntitySpawnReason.EVENT) instanceof KeepTroop troop))
            return;
        troop.snapTo(fallen.at().x, fallen.at().y, fallen.at().z, apostle.getYRot(), 0);
        // A slab folded over where it fell since: it comes up beside it, or not at all
        if (!level.noCollision(troop))
        {
            var room = room(level, troop);
            if (room == null)
                return;
            troop.snapTo(room.x, room.y, room.z, apostle.getYRot(), 0);
        }
        troop.addTag(KeepHolding.COURT_TAG + apostle.keepNode());
        troop.raise();
        level.addFreshEntity(troop);
        troop.drive(ApostleBalance.FERVOUR_LASTS + ApostleBalance.RAISING_TICKS);
        var nearest = level.getNearestPlayer(troop, ApostleBalance.SERMON_REACH);
        if (nearest != null && !nearest.isCreative() && !nearest.isSpectator())
            troop.setTarget(nearest);
        var floor = level.getBlockState(troop.blockPosition().below());
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), troop.getX(), troop.getY() + 0.1, troop.getZ(),
                30, 0.4, 0.05, 0.4, 0.1);
        level.playSound(null, troop.getX(), troop.getY(), troop.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5F, 0.6F);
        level.playSound(null, apostle.getX(), apostle.getEyeY(), apostle.getZ(), apostle.getAmbientSound(), SoundSource.HOSTILE, 0.8F, 1.5F);
    }

    /** The nearest open cell beside or over where a troop stands, or null within a few blocks. */
    private static @Nullable Vec3 room(ServerLevel level, Entity entity)
    {
        var box = entity.getBoundingBox();
        for (int reach = 1; reach <= 3; reach++)
        {
            for (int dy = 0; dy <= 2; dy++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    for (int dz = -reach; dz <= reach; dz++)
                    {
                        var to = new Vec3(Math.floor(entity.getX()) + dx + 0.5, Math.floor(entity.getY()) + dy, Math.floor(entity.getZ()) + dz + 0.5);
                        if (level.noCollision(entity, box.move(to.subtract(entity.position()))))
                            return to;
                    }
                }
            }
        }
        return null;
    }

    /** A troop fallen within reach of a standing Apostle, which may raise it. */
    private static void fallenNear(ServerLevel level, KeepTroop troop)
    {
        for (var court : COURTS.values())
        {
            var apostle = living(level, court);
            if (apostle == null || apostle.distanceToSqr(troop) > ApostleBalance.SERMON_REACH * ApostleBalance.SERMON_REACH)
                continue;
            if (court.fallen.size() < ApostleBalance.RAISED_MOST)
                court.fallen.add(new Fallen(troop.getType(), troop.position()));
            return;
        }
    }

    private static void blink(ServerLevel level, Apostle apostle, Vec3 to)
    {
        smoke(level, apostle.position(), 24);
        apostle.getNavigation().stop();
        apostle.teleportTo(to.x, to.y, to.z);
        smoke(level, to, 24);
        level.playSound(null, to.x, to.y + 1, to.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    private static float facing(Vec3 from, Vec3 to)
    {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static void smoke(ServerLevel level, Vec3 at, int count)
    {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.2, at.z, count, 0.4, 0.8, 0.4, 0.02);
        level.sendParticles(ParticleTypes.ASH, at.x, at.y + 1.2, at.z, count, 0.5, 0.9, 0.5, 0.02);
    }

    private static void tell(ServerLevel level, KeepBreach keep, String key)
    {
        var centre = hallCentre(keep);
        for (var player : level.players())
        {
            if (!player.isSpectator() && player.distanceToSqr(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5) <= TELL_REACH * TELL_REACH)
                VoidVoice.whisper(player, key);
        }
    }

    // Folding the hall

    /** Turns one unit of a keep's hall now, if it isn't already moving or turned. */
    public static boolean turn(ServerLevel level, KeepBreach keep, int unit)
    {
        // Nothing to turn until the hall and its court have risen
        if (unit < 0 || unit >= HallUnmaking.of(keep.plan()).units().size() || !courtRisen(keep))
            return false;
        settle(level, keep);
        var court = court(keep.node());
        if (court.folds.containsKey(unit))
            return false;
        long now = level.getGameTime();
        court.folds.put(unit, new Fold(unit, now));
        saveUnmade(level, keep, court);
        send(level, keep, unit, false, now);
        return true;
    }

    /**
     * Folds every turned unit of a keep's hall back now, for review.
     *
     * @return how many started back; one still turning out is left to land first
     */
    public static int foldBack(ServerLevel level, KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        if (court == null)
            return 0;
        long now = level.getGameTime();
        int started = 0;
        for (var fold : court.folds.values())
        {
            if (fold.landed && !fold.back)
            {
                back(level, keep, fold, now);
                started++;
            }
        }
        return started;
    }

    private static void stepFolds(ServerLevel level, KeepBreach keep, Court court, long now)
    {
        var hall = HallUnmaking.of(keep.plan());
        var iterator = court.folds.values().iterator();
        boolean changed = false;
        while (iterator.hasNext())
        {
            var fold = iterator.next();
            var unit = hall.units().get(fold.unit);
            long ticks = now - fold.start;
            if (!fold.cleared && ticks >= ApostleBalance.FOLD_DUST)
            {
                // What it leaves is gone while it turns
                place(level, keep, unit, fold.back ? unit.to() : unit.from(), null);
                fold.cleared = true;
            }
            if (!fold.landed && ticks >= ApostleBalance.FOLD_DUST + ApostleBalance.FOLD_TURN)
            {
                place(level, keep, unit, fold.back ? unit.from() : unit.to(), fold.back ? unit.to() : unit.from());
                fold.landed = true;
                fold.landedAt = now;
                fold.retryAt = now + ApostleBalance.FOLD_HOLD;
                if (fold.back)
                {
                    iterator.remove();
                    changed = true;
                }
                continue;
            }
            if (fold.landed && !fold.back && now >= fold.retryAt)
            {
                int others = court.busy() & ~(1 << fold.unit);
                if (hall.whole(others) || now - fold.landedAt >= ApostleBalance.FOLD_FORCE)
                    back(level, keep, fold, now);
                else
                    fold.retryAt = now + ApostleBalance.FOLD_RETRY;
            }
        }
        if (changed)
            saveUnmade(level, keep, court);
    }

    private static void back(ServerLevel level, KeepBreach keep, Fold fold, long now)
    {
        fold.back = true;
        fold.start = now;
        fold.cleared = false;
        fold.landed = false;
        send(level, keep, fold.unit, true, now);
    }

    private static void saveUnmade(ServerLevel level, KeepBreach keep, Court court)
    {
        keep.apostle().setUnmade(court.busy());
        KeepState.get(level).changed();
    }

    /**
     * Sets a side of a unit where it stands, or clears it: its own blocks only, never a block entity nor what someone built in its way, then lifts out
     * whatever stands where it lands.
     *
     * @param codes the codes to set, or to clear where they are, with {@code was} null
     * @param was   the codes of the side it leaves, so a place they share is only set, never cleared first
     */
    private static void place(ServerLevel level, KeepBreach keep, HallUnmaking.Unit unit, int[] codes, int @Nullable [] was)
    {
        var pos = new BlockPos.MutableBlockPos();
        var solid = new ArrayList<BlockPos>();
        for (int at = 0; at < unit.places().length; at++)
        {
            int place = unit.places()[at];
            pos.set(keep.x() + KeepPlan.x(place), keep.base() + KeepPlan.y(place), keep.z() + KeepPlan.z(place));
            var existing = level.getBlockState(pos);
            if (existing.hasBlockEntity())
                continue;
            var block = KeepBlock.of(codes[at]);
            if (was == null)
            {
                // Clearing: only its own block, as the plan or the turn set it
                if (block != KeepBlock.AIR && ownBlock(level, pos, existing, KeepBlocks.state(codes[at])))
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), PLACE_FLAGS);
                continue;
            }
            var state = KeepBlocks.state(codes[at]);
            if (block == KeepBlock.AIR || existing == state || !existing.isAir())
                continue;
            level.setBlock(pos, state, PLACE_FLAGS);
            solid.add(pos.immutable());
        }
        for (var joint : solid)
        {
            for (var each : List.of(joint, joint.north(), joint.south(), joint.east(), joint.west()))
            {
                var state = level.getBlockState(each);
                if (KeepBlocks.joins(state.getBlock()))
                {
                    var shaped = Block.updateFromNeighbourShapes(state, level, each);
                    if (shaped != state)
                        level.setBlock(each, shaped, PLACE_FLAGS);
                }
            }
            shove(level, joint);
        }
    }

    /**
     * Whether a block is still the one a unit set, its shape aside, as neighbours shape stairs and walls; not one someone set in its place turned
     * another way.
     */
    private static boolean ownBlock(ServerLevel level, BlockPos pos, BlockState existing, BlockState expected)
    {
        return existing.getBlock() == expected.getBlock()
                && Block.updateFromNeighbourShapes(existing, level, pos) == Block.updateFromNeighbourShapes(expected, level, pos);
    }

    /** Lifts whatever stands in a block just set out of it, to the nearest room beside or over it. */
    private static void shove(ServerLevel level, BlockPos solid)
    {
        for (var entity : level.getEntities((Entity) null, new AABB(solid), entity -> !entity.isSpectator()))
        {
            var box = entity.getBoundingBox();
            Vec3 best = null;
            for (int reach = 1; reach <= 3 && best == null; reach++)
            {
                for (int dx = -reach; dx <= reach && best == null; dx++)
                {
                    for (int dz = -reach; dz <= reach && best == null; dz++)
                    {
                        for (int dy = 0; dy <= 1 && best == null; dy++)
                        {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != reach && dy == 0)
                                continue;
                            var to = new Vec3(Math.floor(entity.getX()) + dx + 0.5, Math.floor(entity.getY()) + dy, Math.floor(entity.getZ()) + dz + 0.5);
                            var moved = box.move(to.subtract(entity.position()));
                            if (level.noCollision(entity, moved) && !moved.intersects(new AABB(solid)))
                                best = to;
                        }
                    }
                }
            }
            if (best != null)
                entity.teleportTo(best.x, best.y, best.z);
        }
    }

    /** Puts a keep's turned units back as the plan has them at once, as when the world closed while they were turned. */
    private static void restore(ServerLevel level, KeepBreach keep, int unmade)
    {
        var hall = HallUnmaking.of(keep.plan());
        for (var unit : hall.units())
        {
            if ((unmade & 1 << unit.index()) == 0)
                continue;
            place(level, keep, unit, unit.to(), null);
            place(level, keep, unit, unit.from(), unit.to());
        }
        keep.apostle().setUnmade(0);
        KeepState.get(level).changed();
    }

    private static void send(ServerLevel level, KeepBreach keep, int unit, boolean back, long start)
    {
        var payload = new Payload(keep.x(), keep.z(), keep.base(), keep.seed(), unit, back, start);
        var centre = hallCentre(keep);
        for (var player : level.players())
        {
            if (player.distanceToSqr(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5) <= TELL_REACH * TELL_REACH)
                ServerPlayNetworking.send(player, payload);
        }
    }

    /** Which units of a keep's hall are turned or moving now, for review. */
    public static int busy(KeepBreach keep)
    {
        var court = COURTS.get(keep.node());
        return court == null ? 0 : court.busy();
    }

    /**
     * A unit of a keep's top hall starting to turn, or turning back.
     *
     * @param base  the height feet stand at on its courtyard
     * @param unit  its index in the hall {@link HallUnmaking} lays from the seed
     * @param start the game time its dust began to sift, the turn following {@link ApostleBalance#FOLD_DUST} later
     */
    public record Payload(int x, int z, int base, long seed, int unit, boolean back, long start) implements CustomPacketPayload
    {
        public static final Type<Payload>                                TYPE  = new Type<>(Identifier.fromNamespaceAndPath(MODID, "keep_hall_fold"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Payload::x,
                ByteBufCodecs.VAR_INT, Payload::z,
                ByteBufCodecs.VAR_INT, Payload::base,
                ByteBufCodecs.VAR_LONG, Payload::seed,
                ByteBufCodecs.VAR_INT, Payload::unit,
                ByteBufCodecs.BOOL, Payload::back,
                ByteBufCodecs.VAR_LONG, Payload::start,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }

        public HallUnmaking hall()
        {
            return HallUnmaking.of(KeepPlan.of(seed));
        }
    }
}
