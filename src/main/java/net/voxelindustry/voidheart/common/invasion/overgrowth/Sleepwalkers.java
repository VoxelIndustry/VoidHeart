package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.Dusted.DUSTED;

/**
 * Creatures of any kind walking in their sleep after a {@link Suitor}, and lying in its pod after. Everything they are is put aside until they wake, which
 * a blow on them, or on the Suitor, has them do before they lie down. One whose Suitor is gone wakes by itself.
 */
public final class Sleepwalkers
{
    /** What no Suitor courts: bosses, made creatures, and what goes about in ways of its own that nobody can walk it out of. */
    public static final TagKey<EntityType<?>> UNCOURTED = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "uncourted"));

    /** The largest a pod is grown for, in blocks. */
    private static final float WIDEST = 2, TALLEST = 3.2F;
    /** How far round a creature under a roof a way out is looked for, in blocks, and how far up or down one may lead. */
    private static final int   OUT = 12, OUT_STEP = 4, OUT_RISES = 5;

    /** Its pace, as a movement speed, whatever its own, and how far ahead it heads each time. */
    private static final double WALKS_AT = 0.2;
    private static final int    AHEAD = 12, PATHS_EVERY = 10;
    /** How little it has to have got on in how long to be taken for held up, how long it then goes straight on for, and how high it climbs, in ticks and blocks. */
    private static final int    HELD_AFTER = 20, STRAIGHT = 50;
    private static final double HELD = 0.7, CLIMBS = 3.2, CLIMBS_BY = 0.2, SHOVES = 0.12;
    /** How often dust falls from it, in ticks. */
    private static final int    SHEDS_EVERY = 5;

    /** Where one is being led and by whom, never saved. */
    private static final class Walk
    {
        Suitor lead;
        @Nullable Vec3 to;
        Vec3   last;
        double from;
        int    held, straight;
    }

    private static final AttachmentType<Walk> WALK = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "sleepwalk"));

    private Sleepwalkers()
    {
    }

    static void register()
    {
        Dusted.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(entity.getVehicle() instanceof SleeperPod) || !in(entity, Dusted.Phase.LYING));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) ->
        {
            if (entity instanceof Mob mob && taken > 0 && walks(mob))
                wake(mob);
        });
    }

    /** Whether dust has this creature asleep, on its feet or lying. */
    public static boolean holds(Entity entity)
    {
        return entity.hasAttached(DUSTED);
    }

    static boolean in(Entity entity, Dusted.Phase phase)
    {
        var dusted = entity.getAttached(DUSTED);
        return dusted != null && dusted.phase() == phase;
    }

    private static boolean walks(Entity entity)
    {
        return in(entity, Dusted.Phase.DROWSING) || in(entity, Dusted.Phase.FOLLOWING);
    }

    static boolean wakes(Entity entity)
    {
        return in(entity, Dusted.Phase.WAKING) || in(entity, Dusted.Phase.RISING);
    }

    /** Whether a Suitor may court this creature, wherever it is. */
    static boolean courted(Mob mob)
    {
        return mob.isAlive() && !mob.isBaby() && !mob.isNoAi() && !holds(mob) && !mob.hasAttached(ChangelingGraft.GRAFT) && !NuncioBrood.holds(mob)
                && mob.getBbWidth() <= WIDEST && mob.getBbHeight() <= TALLEST && mob.getNavigation().canNavigateGround()
                && !mob.is(UNCOURTED)
                // Whatever of the void walks here serves another power, or its maker
                && !BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(MODID)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }

    static KindTally.Kind kind(Entity entity)
    {
        return Monstrances.creature(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
    }

    /** Whether nothing but leaves stands over a place. */
    static boolean open(ServerLevel level, BlockPos at)
    {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) <= at.getY() + 1;
    }

    /**
     * How to come to a creature from the open: nothing for one standing in it, the way out of whatever it is under, outermost first, or null for one shut in.
     */
    static @Nullable List<Vec3> wayTo(ServerLevel level, Mob mob)
    {
        return open(level, mob.blockPosition()) ? List.of() : way(mob, outside(level, mob));
    }

    private static Set<BlockPos> outside(ServerLevel level, Mob mob)
    {
        var outside = new HashSet<BlockPos>();
        for (int dx = -OUT; dx <= OUT; dx += OUT_STEP)
            for (int dz = -OUT; dz <= OUT; dz += OUT_STEP)
            {
                int x = mob.getBlockX() + dx, z = mob.getBlockZ() + dz, y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - mob.getBlockY()) <= OUT_RISES)
                    outside.add(new BlockPos(x, y, z));
            }
        return outside;
    }

    /** The way a creature would walk to any of some places, the other way round, or null where it can't. */
    static @Nullable List<Vec3> way(Mob mob, Set<BlockPos> from)
    {
        if (from.isEmpty())
            return null;
        var evaluator = mob.getNavigation().getNodeEvaluator();
        boolean opens = evaluator.canOpenDoors();
        evaluator.setCanOpenDoors(false);
        // One it is on already would be given back in place of this one
        mob.getNavigation().stop();
        var path = mob.getNavigation().createPath(from, 1);
        evaluator.setCanOpenDoors(opens);
        if (path == null || !path.canReach())
            return null;
        var way = new ArrayList<Vec3>();
        for (int i = path.getNodeCount() - 1; i >= 0; i--)
            way.add(Vec3.atBottomCenterOf(path.getNodePos(i)));
        return way;
    }

    /** Has a creature stand where it is, its eyes falling shut. */
    static void dust(ServerLevel level, Mob mob, Suitor lead)
    {
        Changelings.settle(level, mob);
        turn(mob, Dusted.Phase.DROWSING);
        var walk = mob.getAttachedOrCreate(WALK, Walk::new);
        walk.lead = lead;
        walk.to = null;
        walk.last = mob.position();
        walk.from = mob.getY();
    }

    static void lead(Mob mob, Vec3 to)
    {
        turn(mob, Dusted.Phase.FOLLOWING);
        var walk = mob.getAttached(WALK);
        if (walk != null)
            walk.to = to;
    }

    static void lie(Mob mob)
    {
        mob.getNavigation().stop();
        mob.removeAttached(WALK);
        turn(mob, Dusted.Phase.LYING);
    }

    /** Lets one go, unharmed, wherever it stands or lies. */
    static void wake(Mob mob)
    {
        if (!holds(mob) || wakes(mob))
            return;
        mob.getNavigation().stop();
        mob.removeAttached(WALK);
        turn(mob, in(mob, Dusted.Phase.LYING) ? Dusted.Phase.RISING : Dusted.Phase.WAKING);
        if (mob.getVehicle() instanceof SleeperPod)
            mob.stopRiding();
    }

    private static void turn(Mob mob, Dusted.Phase phase)
    {
        mob.setAttached(DUSTED, new Dusted(phase, mob.level().getGameTime()));
    }

    /** Whether it is asleep this tick, moved by its dust in place of its own goals. */
    public static boolean walk(Mob mob)
    {
        var dusted = mob.getAttached(DUSTED);
        if (dusted == null || !(mob.level() instanceof ServerLevel level))
            return false;
        switch (dusted.phase())
        {
            case WAKING, RISING ->
            {
                long age = level.getGameTime() - dusted.since();
                if (age >= Dusted.WAKES || age < 0)
                {
                    mob.removeAttached(DUSTED);
                    return false;
                }
            }
            case LYING ->
            {
                if (!(mob.getVehicle() instanceof SleeperPod))
                    wake(mob);
            }
            default ->
            {
                var walk = mob.getAttached(WALK);
                if (walk == null || walk.lead.isRemoved() || !walk.lead.isAlive() || walk.lead.level() != level)
                    wake(mob);
                else
                    follow(level, mob, walk);
            }
        }
        // It only comes on by hopping, which its own goals would have it do
        if (mob instanceof Rabbit && mob.onGround() && mob.getMoveControl().hasWanted())
            mob.getJumpControl().jump();
        mob.getNavigation().tick();
        mob.getMoveControl().tick();
        mob.getLookControl().tick();
        mob.getJumpControl().tick();
        return true;
    }

    /** Walks wherever its own feet can, and straight on over whatever holds it up, which may be a fence but no wall any higher. */
    private static void follow(ServerLevel level, Mob mob, Walk walk)
    {
        // It comes down as lightly as the dust does
        mob.resetFallDistance();
        if (mob.isInWater())
            mob.getJumpControl().jump();
        if (mob.onGround())
            walk.from = mob.getY();
        if ((mob.tickCount + mob.getId()) % SHEDS_EVERY == 0)
            level.sendParticles(VoidHeart.SUITOR_DUST_PARTICLE, mob.getX(), mob.getEyeY() + 0.3, mob.getZ(), 1, 0.3, 0.2, 0.3, 0);
        if (walk.to == null)
        {
            mob.getNavigation().stop();
            return;
        }
        var way = walk.to.subtract(mob.position()).multiply(1, 0, 1);
        double far = way.length(), pace = WALKS_AT / Math.max(mob.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.01);
        if (far < 0.05)
            return;
        way = way.scale(1 / far);
        if (++walk.held >= HELD_AFTER)
        {
            if (mob.position().distanceTo(walk.last) < HELD)
                walk.straight = STRAIGHT;
            walk.last = mob.position();
            walk.held = 0;
        }
        if (walk.straight > 0)
        {
            walk.straight--;
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(mob.getX() + way.x * 2, mob.getY(), mob.getZ() + way.z * 2, pace);
            var motion = mob.getDeltaMovement();
            if (mob.getY() - walk.from < CLIMBS && mob.horizontalCollision)
                mob.setDeltaMovement(way.x * SHOVES, CLIMBS_BY, way.z * SHOVES);
            else if (!mob.onGround())
                mob.setDeltaMovement(way.x * SHOVES, motion.y, way.z * SHOVES);
            return;
        }
        if ((mob.tickCount + mob.getId()) % PATHS_EVERY != 0)
            return;
        var next = far <= AHEAD ? walk.to : surface(level, mob.position().add(way.scale(AHEAD)), mob.getY());
        var evaluator = mob.getNavigation().getNodeEvaluator();
        boolean opens = evaluator.canOpenDoors();
        evaluator.setCanOpenDoors(false);
        mob.getNavigation().moveTo(next.x, next.y, next.z, pace);
        evaluator.setCanOpenDoors(opens);
    }

    private static Vec3 surface(ServerLevel level, Vec3 at, double from)
    {
        var column = BlockPos.containing(at);
        return new Vec3(at.x, level.isLoaded(column) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) : from, at.z);
    }
}
