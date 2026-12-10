package net.voxelindustry.voidheart.common.content.daedalus;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.daedalus.WrithingGrip;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runs {@link WrithingGrip} on every creature in a Writhing district. The server counts each creature's time against the living stone and keeps
 * what the wall is doing to it as a {@link Grip} synced to every client, which draws the ripple and the fold and holds its own player still while
 * swallowed. Held mobs keep still and think of nothing here; players' blows on the wall reach {@link #strike}. Wraiths, the crawlers that live on
 * the walls and bosses slip them, as the {@code slips_writhing_walls} tag says.
 */
public final class WrithingWalls
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "writhing_wall"));

    /** How fast the wall spits out what it held, away from its face and a little up. */
    private static final double SPIT_SPEED = 0.45;
    private static final double SPIT_LIFT  = 0.2;
    /** How far from the block holding them a player's blow may land on the wall and still count. */
    private static final double BLOW_REACH = 2.5;

    /**
     * What the wall is doing to a creature: since when, on which face of which block, how many blows it took, and for a ripple dying down how long
     * the contact had lasted.
     */
    public record Grip(WrithingGrip.Stage stage, long since, BlockPos wall, Direction face, int strikes, int reached)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Grip> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> WrithingGrip.Stage.values()[index], WrithingGrip.Stage::ordinal), Grip::stage,
                ByteBufCodecs.VAR_LONG, Grip::since,
                BlockPos.STREAM_CODEC, Grip::wall,
                Direction.STREAM_CODEC, Grip::face,
                ByteBufCodecs.VAR_INT, Grip::strikes,
                ByteBufCodecs.VAR_INT, Grip::reached,
                Grip::new);
    }

    /** The server's count for each creature against the walls, never synced or saved. */
    public static final AttachmentType<WrithingGrip.Hold> HOLD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "writhing_hold"));
    /** Where a held mob is kept, since some mobs move by their own rules rather than the walk that holding stops. */
    public static final AttachmentType<Vec3> HELD_AT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "writhing_held_at"));
    /**
     * The push a creature just let go is owed, given the tick after, once its client has heard that the wall let go: a player's own client would
     * still hold them still and drop a push that came first.
     */
    public static final AttachmentType<Direction> SPIT_TOWARD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "writhing_spit_toward"));
    public static final AttachmentType<Grip> GRIP = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "writhing_grip"),
            builder -> builder.syncWith(Grip.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private WrithingWalls()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidDaedalus.WORLD_KEY)
                tick(level);
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                player instanceof ServerPlayer serverPlayer && strike(serverPlayer, pos) ? InteractionResult.FAIL : InteractionResult.PASS);
        // A creature leaving the Daedalus leaves the wall's hold with it, or it would be held still wherever it went
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> forget(player));
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((original, copy, origin, destination) -> forget(copy));
    }

    /** Whether the wall holds this creature now, on either side: what stops it moving, thinking and being knocked about. */
    public static boolean isHeld(Entity entity)
    {
        var grip = entity.getAttached(GRIP);
        return grip != null && grip.stage() == WrithingGrip.Stage.SWALLOWED;
    }

    public static boolean canBeSwallowed(LivingEntity entity)
    {
        if (entity.isSpectator() || entity.isDeadOrDying() || entity.isPassenger() || entity.isVehicle())
            return false;
        if (entity instanceof Player player)
            return !player.isCreative() && !player.getAbilities().flying;
        return entity instanceof Mob && !entity.getType().builtInRegistryHolder().is(VoidHeartTags.SLIPS_WRITHING_WALLS);
    }

    private static boolean inWrithing(ServerLevel level, Entity entity)
    {
        int x = entity.getBlockX();
        int z = entity.getBlockZ();
        return entity.getBlockY() >= 0 && DistrictPos.isInsideDistrict(x, z)
               && DistrictPlans.get(level.getSeed(), DistrictPos.at(x, z)).theme == DaedalusTheme.WRITHING;
    }

    public static boolean isLiving(Level level, BlockPos pos)
    {
        return level.getBlockState(pos).is(VoidHeartTags.ENGULFING);
    }

    /** The living wall a creature is against, if any. */
    public static WrithingGrip.@Nullable Contact contact(LivingEntity entity)
    {
        var level = entity.level();
        var box = entity.getBoundingBox();
        var cursor = new BlockPos.MutableBlockPos();
        return WrithingGrip.contact(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, entity.getEyeY(),
                (x, y, z) -> level.getBlockState(cursor.set(x, y, z)).is(VoidHeartTags.ENGULFING));
    }

    private static void tick(ServerLevel level)
    {
        // A frozen level still ends its ticks, but its creatures and its clock stand still, and so do its walls
        if (!level.tickRateManager().runsNormally())
            return;
        var creatures = new ArrayList<LivingEntity>();
        for (var entity : level.getAllEntities())
        {
            if (entity instanceof LivingEntity living && (living.hasAttached(HOLD) || canBeSwallowed(living) && inWrithing(level, living)))
                creatures.add(living);
        }
        for (var creature : creatures)
            tick(level, creature);
    }

    private static void tick(ServerLevel level, LivingEntity creature)
    {
        var spitToward = creature.removeAttached(SPIT_TOWARD);
        if (spitToward != null)
        {
            creature.setDeltaMovement(spitToward.getStepX() * SPIT_SPEED, SPIT_LIFT, spitToward.getStepZ() * SPIT_SPEED);
            // Only a velocity marked so reaches a player's own client, which moves them
            creature.syncVelocity = true;
            creature.needsSync = true;
        }

        var hold = creature.getAttached(HOLD);
        boolean candidate = !creature.isRemoved() && canBeSwallowed(creature) && inWrithing(level, creature)
                            && level.isPositionEntityTicking(creature.blockPosition());
        if (!candidate)
        {
            if (hold != null && hold.stage() == WrithingGrip.Stage.SWALLOWED && !creature.isRemoved() && !creature.isDeadOrDying())
                letGo(level, creature, hold, false);
            else if (hold != null && !creature.isDeadOrDying())
                forget(creature);
            return;
        }

        var contact = contact(creature);
        if (hold == null)
        {
            if (contact == null)
                return;
            hold = new WrithingGrip.Hold();
            creature.setAttached(HOLD, hold);
        }

        if (hold.stage() == WrithingGrip.Stage.SWALLOWED && !stillHeld(level, creature))
        {
            letGo(level, creature, hold, false);
            return;
        }

        var event = hold.step(contact != null, creature instanceof Player);
        long now = level.getGameTime();
        switch (event)
        {
            case RIPPLE ->
            {
                creature.setAttached(GRIP, new Grip(WrithingGrip.Stage.RIPPLING, now - hold.contact(), wallOf(contact), faceOf(contact), 0, 0));
                play(level, creature, VoidHeartSounds.WRITHING_WALL_RIPPLE, 0.7F);
            }
            case SETTLE ->
            {
                var grip = creature.getAttached(GRIP);
                if (grip != null)
                    creature.setAttached(GRIP, new Grip(WrithingGrip.Stage.SETTLING, now, grip.wall(), grip.face(), 0, hold.reached()));
            }
            case SWALLOW -> swallowed(level, creature, contact);
            case HURT ->
            {
                creature.hurtServer(level, level.damageSources().source(DAMAGE), WrithingGrip.HURT);
                play(level, creature, VoidHeartSounds.WRITHING_WALL_SQUEEZE, 0.9F);
            }
            case SPIT -> spat(level, creature, true);
            case FORGET ->
            {
                creature.removeAttached(GRIP);
                if (hold.isIdle())
                    creature.removeAttached(HOLD);
            }
            case NONE ->
            {
                if (hold.stage() == WrithingGrip.Stage.RIPPLING && contact != null)
                    follow(creature, contact);
                else if (hold.isIdle())
                    creature.removeAttached(HOLD);
            }
        }

        if (hold.stage() == WrithingGrip.Stage.SWALLOWED && !(creature instanceof Player))
            keepStill(creature);
    }

    /** A ripple goes with the creature along the wall, onto another face only when it turns a corner. */
    private static void follow(LivingEntity creature, WrithingGrip.Contact contact)
    {
        var grip = creature.getAttached(GRIP);
        if (grip == null || grip.face() == faceOf(contact) && grip.wall().equals(wallOf(contact)))
            return;
        // Along the same face the fold is drawn from the creature itself, so only a new face is worth sending
        if (grip.face() == faceOf(contact) && samePlane(grip.wall(), wallOf(contact), grip.face()))
            return;
        creature.setAttached(GRIP, new Grip(grip.stage(), grip.since(), wallOf(contact), faceOf(contact), 0, 0));
    }

    private static BlockPos wallOf(WrithingGrip.Contact contact)
    {
        return new BlockPos(contact.x(), contact.y(), contact.z());
    }

    /** The face of the wall the creature is against, which looks back along the step into it. */
    private static Direction faceOf(WrithingGrip.Contact contact)
    {
        if (contact.stepX() != 0)
            return contact.stepX() > 0 ? Direction.WEST : Direction.EAST;
        return contact.stepZ() > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    private static boolean samePlane(BlockPos a, BlockPos b, Direction face)
    {
        return face.getAxis() == Direction.Axis.X ? a.getX() == b.getX() : a.getZ() == b.getZ();
    }

    /** Whether a swallowed creature is still where the wall took it, against a face that still lives. */
    private static boolean stillHeld(ServerLevel level, LivingEntity creature)
    {
        var grip = creature.getAttached(GRIP);
        if (grip == null || !isLiving(level, grip.wall()))
            return false;
        var box = creature.getBoundingBox();
        var contact = new WrithingGrip.Contact(grip.wall().getX(), grip.wall().getY(), grip.wall().getZ(), -grip.face().getStepX(), -grip.face().getStepZ());
        // Out from the face, or along it, as a teleport such as a Blink Core's carries a held player, lets it go
        return contact.gap(box.minX, box.minZ, box.maxX, box.maxZ) <= WrithingGrip.LOOSE
               && contact.before(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    private static void swallowed(ServerLevel level, LivingEntity creature, WrithingGrip.Contact contact)
    {
        creature.setAttached(GRIP, new Grip(WrithingGrip.Stage.SWALLOWED, level.getGameTime(), wallOf(contact), faceOf(contact), 0, 0));
        creature.setDeltaMovement(Vec3.ZERO);
        if (creature instanceof Mob mob)
        {
            mob.getNavigation().stop();
            creature.setAttached(HELD_AT, creature.position());
        }
        play(level, creature, VoidHeartSounds.WRITHING_WALL_SWALLOW, 1);
        crumbs(level, creature, 12);
        if (creature instanceof ServerPlayer player)
            player.sendOverlayMessage(Component.translatable("voidheart.writhing_wall.swallowed"));
    }

    private static void keepStill(LivingEntity creature)
    {
        var at = creature.getAttached(HELD_AT);
        if (at != null && creature.position().distanceToSqr(at) > 1.0E-6)
            creature.setPos(at);
        creature.setDeltaMovement(Vec3.ZERO);
    }

    private static void letGo(ServerLevel level, LivingEntity creature, WrithingGrip.Hold hold, boolean push)
    {
        hold.spit();
        spat(level, creature, push);
    }

    private static void spat(ServerLevel level, LivingEntity creature, boolean push)
    {
        var grip = creature.getAttached(GRIP);
        creature.removeAttached(HELD_AT);
        if (grip == null)
            return;
        creature.setAttached(GRIP, new Grip(WrithingGrip.Stage.SPAT, level.getGameTime(), grip.wall(), grip.face(), grip.strikes(), 0));
        if (push)
            creature.setAttached(SPIT_TOWARD, grip.face());
        play(level, creature, VoidHeartSounds.WRITHING_WALL_SPIT, 1);
        crumbs(level, creature, 8);
    }

    /**
     * A blow a swallowed player lands on the wall that holds them. Every blow on it is taken here, so holding the button down never mines the wall
     * out from around them.
     *
     * @return whether the blow was the wall's to take
     */
    public static boolean strike(ServerPlayer player, BlockPos pos)
    {
        var hold = player.getAttached(HOLD);
        var grip = player.getAttached(GRIP);
        if (hold == null || grip == null || grip.stage() != WrithingGrip.Stage.SWALLOWED || !isLiving(player.level(), pos)
            || pos.distToCenterSqr(Vec3.atCenterOf(grip.wall())) > BLOW_REACH * BLOW_REACH)
            return false;

        var level = player.level();
        switch (hold.strike())
        {
            case LOOSENED ->
            {
                player.setAttached(GRIP, new Grip(grip.stage(), grip.since(), grip.wall(), grip.face(), hold.strikes(), 0));
                level.playSound(null, pos, VoidHeartSounds.WRITHING_WALL_STRIKE, SoundSource.BLOCKS, 1, 0.8F + 0.1F * hold.strikes());
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)),
                        pos.getX() + 0.5 + grip.face().getStepX() * 0.55, player.getEyeY() - 0.3, pos.getZ() + 0.5 + grip.face().getStepZ() * 0.55,
                        6, 0.2, 0.2, 0.2, 0.05);
            }
            case TORN_FREE -> spat(level, player, true);
            case LOST ->
            {
            }
        }
        return true;
    }

    /** Folds the wall over a creature against it now, for review. */
    public static boolean swallowNow(LivingEntity creature)
    {
        if (!(creature.level() instanceof ServerLevel level) || !canBeSwallowed(creature))
            return false;
        var contact = contact(creature);
        if (contact == null)
            return false;
        var hold = creature.getAttachedOrCreate(HOLD, WrithingGrip.Hold::new);
        hold.swallow();
        swallowed(level, creature, contact);
        return true;
    }

    /** Spits out a swallowed creature now, for review. */
    public static boolean letGoNow(LivingEntity creature)
    {
        var hold = creature.getAttached(HOLD);
        if (!(creature.level() instanceof ServerLevel level) || hold == null || hold.stage() != WrithingGrip.Stage.SWALLOWED)
            return false;
        letGo(level, creature, hold, true);
        return true;
    }

    private static void forget(Entity entity)
    {
        entity.removeAttached(HOLD);
        entity.removeAttached(GRIP);
        entity.removeAttached(HELD_AT);
        entity.removeAttached(SPIT_TOWARD);
    }

    private static void play(ServerLevel level, LivingEntity creature, SoundEvent sound, float volume)
    {
        level.playSound(null, creature.getX(), creature.getY(0.5), creature.getZ(), sound, SoundSource.BLOCKS, volume, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    private static void crumbs(ServerLevel level, LivingEntity creature, int count)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOIDSTONE_WRITHING.defaultBlockState()),
                creature.getX(), creature.getY(0.5), creature.getZ(), count, creature.getBbWidth() * 0.6, creature.getBbHeight() * 0.35, creature.getBbWidth() * 0.6, 0.05);
    }
}
