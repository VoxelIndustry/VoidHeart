package net.voxelindustry.voidheart.common.invasion.keep;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSortieMarch;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSorties;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The fight for each keep's top, run while its tear is loaded: hangs its tear in the top chamber once the keep has risen, notes who holds the chamber,
 * winds its {@link KeepHold} on, sends waves up the tower while the suture pours, and once it is paid closes the keep: its army crumbles, its top chamber
 * cracks open, its masonry stays as a ruin and its node is scarred. Troops of a keep no longer standing crumble as they are next loaded.
 */
public final class KeepHolding
{
    /** Tags a troop sent up the tower in a wave, with its keep's node. */
    public static final String WAVE_TAG = "voidheart_keep_wave:";
    /** Tags the Apostle, its false court and the Fallen it raised, with its keep's node: none is saved, so none outlives its fight. */
    public static final String COURT_TAG = "voidheart_keep_court:";
    private static final String POST_TAG   = "voidheart_keep_post:";
    private static final String SORTIE_TAG = "voidheart_keep_sortie:";
    private static final String ATTEMPT_TAG = "voidheart_keep_attempt:";
    private static final String SINCE_TAG  = "voidheart_keep_since:";
    /** How often it looks for holders in the chamber, puts the tear back and counts a wave. */
    private static final int LOOK_EVERY = 10;
    private static final int WAVE_CHECK = 20;
    /** How far round a keep its army is looked for as it falls. */
    private static final int ARMY_REACH = KeepPlan.REACH + 64;
    private static final double TELL_REACH = 160;
    /** Troops loaded since the last tick whose keep may be gone. */
    private static final List<Mob> LOADED = new ArrayList<>();

    private KeepHolding()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
        {
            if (level.dimension() == Level.OVERWORLD && entity instanceof Mob mob && keepOf(mob) != null)
                LOADED.add(mob);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
    }

    /** How near its tear a keep's closing counts for a player: anywhere within its walls. */
    private static final double CLOSED_REACH = 96;

    private static void tick(ServerLevel level)
    {
        if (!LOADED.isEmpty())
        {
            var loaded = List.copyOf(LOADED);
            LOADED.clear();
            for (var mob : loaded)
            {
                if (mob.isAlive() && stale(level, mob))
                    crumble(level, mob);
            }
        }
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return;
        long now = level.getGameTime();
        for (var keep : List.copyOf(keeps.all()))
        {
            if (keep.base() == KeepBreach.NO_BASE || keep.raised() == 0)
                continue;
            var tearPos = tearPos(keep);
            if (!level.isPositionEntityTicking(tearPos))
                continue;
            var hold = keep.hold();
            if (now % LOOK_EVERY == 0)
            {
                var holders = holders(level, keep);
                if (!holders.isEmpty())
                    hold.hold(now);
                Milestone.KEEP_CHAMBER.reach(holders);
            }
            var tear = now % LOOK_EVERY == 0 || hold.paid() > 0 || hold.isClosing() ? tear(level, keep, tearPos) : null;
            int paid = hold.paid();
            switch (hold.step(now))
            {
                case CLOSING -> closing(level, tearPos);
                case UNWOUND -> unwound(level, keep, tearPos);
                case CLOSED ->
                {
                    Milestone.KEEP_CLOSED.reachNear(level, Vec3.atCenterOf(tearPos), CLOSED_REACH);
                    close(level, keep, tear);
                    continue;
                }
                default ->
                {
                }
            }
            if (hold.isClosing())
                closingBeats(level, tearPos, now - hold.closingSince());
            else if (now % WAVE_CHECK == 0 && level.getDifficulty() != Difficulty.PEACEFUL)
            {
                int standing = wave(level, keep).size();
                if (hold.waveDue(now, standing))
                    sendWave(level, keep, hold.sendWave(now, standing));
            }
            if (paid != hold.paid() || hold.isClosing())
                keeps.changed();
            if (tear != null)
                tear.look(hold, hold.held(now));
        }
    }

    /** Where a keep's tear hangs, in its top chamber. */
    public static BlockPos tearPos(KeepBreach keep)
    {
        return new BlockPos(keep.x(), keep.base() + KeepPlan.TEAR_Y, keep.z());
    }

    /** The keep's tear, hung again if anything took it. */
    private static @Nullable KeepTearTile tear(ServerLevel level, KeepBreach keep, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.is(InvasionContent.KEEP_TEAR))
        {
            if (state.hasBlockEntity())
                return null;
            level.setBlock(pos, InvasionContent.KEEP_TEAR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (!(level.getBlockEntity(pos) instanceof KeepTearTile tear))
            return null;
        if (tear.node() != keep.node() || tear.isClosed())
            tear.bind(keep);
        return tear;
    }

    /** Who holds a keep's top chamber now. */
    public static List<ServerPlayer> holders(ServerLevel level, KeepBreach keep)
    {
        var holders = new ArrayList<ServerPlayer>();
        for (var player : level.players())
        {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative()
                    && KeepPlan.inChamber(player.getX() - (keep.x() + 0.5), player.getY() - keep.base(), player.getZ() - (keep.z() + 0.5)))
                holders.add(player);
        }
        return holders;
    }

    // Waves

    /** A keep's court loaded now: its Apostle, its doubles and the Fallen it raised. */
    public static List<Mob> court(ServerLevel level, KeepBreach keep)
    {
        String tag = COURT_TAG + keep.node();
        return level.getEntitiesOfClass(Mob.class, around(level, keep, ARMY_REACH), mob -> mob.isAlive() && mob.entityTags().contains(tag));
    }

    /** A keep's wave troops loaded now. */
    public static List<Mob> wave(ServerLevel level, KeepBreach keep)
    {
        String tag = WAVE_TAG + keep.node();
        return level.getEntitiesOfClass(Mob.class, around(level, keep, ARMY_REACH), mob -> mob.isAlive() && mob.entityTags().contains(tag));
    }

    /** Stands a wave before the keep's door and sends it up the tower. */
    public static List<Mob> sendWave(ServerLevel level, KeepBreach keep, List<KeepGarrison.Troop> troops)
    {
        var plan = keep.plan();
        var climb = new ArrayList<BlockPos>();
        for (var stop : plan.climb())
            climb.add(new BlockPos(keep.x() + stop[0], keep.base() + stop[1], keep.z() + stop[2]));
        var door = climb.getFirst();
        var out = plan.outward();
        float yaw = (float) Math.toDegrees(Math.atan2(-out[2], -out[0])) - 90;
        var sent = new ArrayList<Mob>();
        for (int i = 0; i < troops.size(); i++)
        {
            var mob = KeepGarrisons.type(troops.get(i)).create(level, EntitySpawnReason.EVENT);
            if (mob == null)
                continue;
            int across = i % 3 - 1;
            int back = i / 3;
            double x = door.getX() + 0.5 + out[0] * back * 1.5 + out[2] * across * 1.2;
            double z = door.getZ() + 0.5 + out[2] * back * 1.5 - out[0] * across * 1.2;
            mob.snapTo(x, door.getY(), z, yaw, 0);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(door), EntitySpawnReason.EVENT, null);
            mob.setPersistenceRequired();
            mob.addTag(WAVE_TAG + keep.node());
            mob.addTag(ATTEMPT_TAG + keep.hold().attempt());
            stamp(mob, keep);
            if (mob instanceof KeepTroop troop)
                troop.setClimb(climb);
            level.addFreshEntity(mob);
            sent.add(mob);
        }
        level.playSound(null, door, VoidHeartSounds.KEEP_SORTIE_HORN, SoundSource.HOSTILE, 6, 0.8F);
        return sent;
    }

    // Its closing

    private static void closing(ServerLevel level, BlockPos tear)
    {
        level.playSound(null, tear, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 3, 0.5F);
        level.playSound(null, tear, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 3, 0.6F);
    }

    /** The bands grinding to a stop, the slit sealing, and the bands striking the floor. */
    private static void closingBeats(ServerLevel level, BlockPos tear, long since)
    {
        if (since == 1)
            level.playSound(null, tear, SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 2.5F, 0.5F);
        else if (since == KeepBalance.BANDS_STOP)
            level.playSound(null, tear, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.5F, 0.6F);
        else if (since == KeepBalance.SLIT_SHUT)
            level.playSound(null, tear, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2, 0.4F);
        else if (since == KeepBalance.BANDS_LAND)
        {
            var floor = tear.below(KeepPlan.TEAR_Y - KeepPlan.CHAMBER_FEET);
            level.playSound(null, floor, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3, 0.55F);
            level.playSound(null, floor, SoundEvents.CHAIN_FALL, SoundSource.HOSTILE, 3, 0.7F);
            level.sendParticles(ParticleTypes.CRIT, floor.getX() + 0.5, floor.getY() + 0.1, floor.getZ() + 0.5, 30, 1.6, 0.05, 1.6, 0.1);
        }
    }

    private static void unwound(ServerLevel level, KeepBreach keep, BlockPos tear)
    {
        level.playSound(null, tear, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.5F, 0.4F);
        level.playSound(null, tear, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 2.5F, 0.5F);
        // Its waves fall back into the keep
        for (var mob : wave(level, keep))
        {
            puff(level, mob);
            mob.discard();
        }
        tell(level, tear, "voidheart.keep.unwound");
    }

    /**
     * Closes a keep whose suture was paid: it stops rising, its army crumbles wherever it stands loaded and as it is next loaded elsewhere, its top
     * chamber cracks open, its tear stays fallen in the ruin, and its node is scarred.
     */
    public static void close(ServerLevel level, KeepBreach keep, @Nullable KeepTearTile tear)
    {
        KeepOutposts.fellAll(level, keep);
        net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles.closed(level, keep);
        KeepState.get(level).remove(keep.node());
        Breaches.scarKeep(level, keep.node());
        for (var mob : level.getEntitiesOfClass(Mob.class, around(level, keep, Math.max(ARMY_REACH, KeepSorties.reach(keep.stage()) + 64)),
                mob -> mob.isAlive() && Long.valueOf(keep.node()).equals(keepOf(mob))))
            crumble(level, mob);
        KeepSortieMarch.disband(level, keep);
        crack(level, keep);
        var pos = tearPos(keep);
        if (tear != null)
            tear.fall(keep.hold().closingSince());
        level.playSound(null, pos, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 4, 0.4F);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.5F);
        tell(level, pos, "voidheart.keep.closed");
    }

    private static void crack(ServerLevel level, KeepBreach keep)
    {
        var plan = keep.plan();
        var pos = new BlockPos.MutableBlockPos();
        for (var at : KeepHold.cracks(keep.seed()))
        {
            pos.set(keep.x() + at[0], keep.base() + at[1], keep.z() + at[2]);
            var state = level.getBlockState(pos);
            // Only its own masonry cracks, as it stands: anything built over it is left be
            var block = KeepBlock.of(plan.code(at[0], at[1], at[2]));
            if (state.isAir() || state.hasBlockEntity() || block == KeepBlock.NONE || block == KeepBlock.AIR
                    || state.getBlock() != KeepBlocks.state(plan.code(at[0], at[1], at[2])).getBlock())
                continue;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.1);
            level.removeBlock(pos, false);
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, keep.x() + 0.5, keep.base() + KeepPlan.KEEP_ROOF + 1, keep.z() + 0.5, 24, 3, 0.5, 3, 0.02);
    }

    /** One of a fallen keep's army goes to ash where it stands, dropping nothing. */
    static void crumble(ServerLevel level, Mob mob)
    {
        puff(level, mob);
        level.sendParticles(ParticleTypes.ASH, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 40, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0.02);
        level.playSound(null, mob.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1, 0.6F);
        mob.discard();
    }

    private static void puff(ServerLevel level, Entity mob)
    {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 12, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0.01);
    }

    /**
     * Whether a troop loaded belongs to a keep no longer standing, to an earlier site that fell where this one now stands, or climbed in a wave whose
     * suture has since unwound.
     */
    private static boolean stale(ServerLevel level, Mob mob)
    {
        var node = keepOf(mob);
        if (node == null)
            return false;
        var keep = KeepState.get(level).get(node);
        if (keep == null || ofEarlier(mob, keep))
            return true;
        if (!mob.entityTags().contains(WAVE_TAG + node))
            return false;
        var attempt = tagged(mob, ATTEMPT_TAG);
        // Waves sent before their attempt was kept go once their suture is undone
        if (attempt == null)
            return keep.hold().paid() == 0 && !keep.hold().isClosing();
        return !attempt.equals(String.valueOf(keep.hold().attempt()));
    }

    /** Marks a troop with when its site broke, as a site that falls may be followed by another under the same id. */
    public static void stamp(Entity troop, KeepBreach keep)
    {
        troop.addTag(SINCE_TAG + keep.brokeAt());
    }

    /** Whether a troop was stood up by an earlier site under the same id as this one, fallen since. */
    public static boolean ofEarlier(Entity troop, KeepBreach keep)
    {
        var since = tagged(troop, SINCE_TAG);
        return since != null && !since.equals(String.valueOf(keep.brokeAt()));
    }

    private static @Nullable String tagged(Entity entity, String prefix)
    {
        for (var tag : entity.entityTags())
            if (tag.startsWith(prefix))
                return tag.substring(prefix.length());
        return null;
    }

    /** The node of the keep a troop serves, by any of its tags, or null. */
    public static @Nullable Long keepOf(Entity entity)
    {
        for (var tag : entity.entityTags())
        {
            String rest = tag.startsWith(WAVE_TAG) ? tag.substring(WAVE_TAG.length())
                    : tag.startsWith(SORTIE_TAG) ? tag.substring(SORTIE_TAG.length())
                    : tag.startsWith(POST_TAG) ? tag.substring(POST_TAG.length())
                    : tag.startsWith(COURT_TAG) ? tag.substring(COURT_TAG.length())
                    : tag.startsWith(net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns.TAG)
                            ? tag.substring(net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns.TAG.length()) : null;
            if (rest == null)
                continue;
            int colon = rest.indexOf(':');
            try
            {
                return Long.parseLong(colon < 0 ? rest : rest.substring(0, colon));
            }
            catch (NumberFormatException e)
            {
                return null;
            }
        }
        return null;
    }

    private static AABB around(ServerLevel level, KeepBreach keep, int reach)
    {
        return new AABB(keep.x(), level.getMinY(), keep.z(), keep.x() + 1, level.getMaxY(), keep.z() + 1).inflate(reach, 0, reach);
    }

    static void tell(ServerLevel level, BlockPos at, String key)
    {
        for (var player : level.players())
        {
            if (!player.isSpectator() && player.distanceToSqr(at.getX() + 0.5, player.getY(), at.getZ() + 0.5) <= TELL_REACH * TELL_REACH)
                VoidVoice.whisper(player, key);
        }
    }
}
