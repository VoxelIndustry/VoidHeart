package net.voxelindustry.voidheart.common.content.shores.natives;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A native of the coast that picks over the wrecks: stooped under a bundle of salvage, wrapped in sailcloth and net, a pale mask for a face, long arms ending
 * in hooks. It keeps to its wreck, wandering its ring and stopping to rummage, and leaves everyone be until someone opens a chest or the like near it
 * ({@link #alarm}), or strikes one of its kind. Then it and every Gleaner near hook at them, and each hook may snatch a stack from their pack, after which it
 * scuttles back to its wreck a while before coming on again. As the tide falls it comes down to whatever the tide left near its wreck that nobody has opened
 * ({@code FlotsamTides}), tears it open and carries what it held back home. It gives back all it took when it dies.
 */
public class Gleaner extends VoidMonster
{
    private static final EntityDataAccessor<Boolean> DATA_RUMMAGING = SynchedEntityData.defineId(Gleaner.class, EntityDataSerializers.BOOLEAN);

    private static final int    EXPERIENCE = 10;
    private static final double HEALTH     = 40;
    private static final double DAMAGE     = 8;
    private static final double SPEED      = 0.3;
    private static final double ARMOR      = 4;

    /** How near a looted container, or a struck Gleaner, every Gleaner turns on whoever did it. */
    public static final double ALARM_REACH = 16;
    private static final Map<ServerPlayer, Use> USED = new HashMap<>();
    /** How far from where it was placed it wanders. */
    private static final int    KEEP       = 8;
    /** The share of its hooks that snatch a stack, how many it carries at most, and how long it scuttles home after one. */
    public static final float   SNATCH_CHANCE = 0.5F;
    public static final int     HOLD_MOST     = 3;
    public static final int     FLEE_TICKS    = 8 * 20;
    private static final double FLEE_SPEED    = 1.3;
    private static final double CHASE_SPEED   = 1.2;
    /** How long it hunts someone it can't see before it gives up on them. */
    private static final int    CALM_AFTER    = 30 * 20;
    /** How long it rummages, and the chance a tick it starts to when idle. */
    private static final int    RUMMAGE_TICKS = 60;
    private static final float  RUMMAGE_CHANCE = 1 / 200F;
    /** How often it looks for flotsam left near its wreck, how near it comes to tear one open, and how long it picks at it first. */
    private static final int    GLEAN_LOOK     = 40;
    private static final double GLEAN_NEAR     = 1.6;
    private static final int    GLEAN_TICKS    = 40;
    private static final double GLEAN_SPEED    = 1.0;
    /** How long it walks at a bundle without coming a little nearer before it gives it up, and how long it then leaves it be. */
    private static final int    GLEAN_STALL    = 160;
    private static final double GLEAN_PROGRESS = 0.5;
    private static final int    GLEAN_SHUN     = 1200;

    private @Nullable BlockPos home;
    private final List<ItemStack> held = new ArrayList<>();
    /** Bundles it couldn't reach, until when it leaves them be. Never saved. */
    private final Map<BlockPos, Long> shunned = new HashMap<>();
    private long fleeUntil;
    private int  unseen;

    public Gleaner(EntityType<? extends Gleaner> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED).add(Attributes.ARMOR, ARMOR);
    }

    /** Every Gleaner near a place turns on someone who looted there. */
    public static void alarm(ServerLevel level, Player looter, Vec3 at)
    {
        if (looter.isCreative() || looter.isSpectator())
            return;
        for (var gleaner : level.getEntitiesOfClass(Gleaner.class, new AABB(at, at).inflate(ALARM_REACH), Gleaner::isAlive))
            gleaner.turnOn(looter);
    }

    /** Opening anything that holds things in the Shores wakes the Gleaners near it, once its menu is open at the end of the tick it was used. */
    public static void register()
    {
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
        {
            if (player instanceof ServerPlayer user && level.dimension() == VoidShores.WORLD_KEY)
                USED.put(user, new Use(hit.getBlockPos(), user.containerMenu));
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            if (USED.isEmpty())
                return;
            USED.forEach((player, use) ->
            {
                if (player.containerMenu != use.before() && player.containerMenu != player.inventoryMenu && player.level() instanceof ServerLevel level)
                    opened(level, player, use.pos());
            });
            USED.clear();
        });
    }

    private record Use(BlockPos pos, AbstractContainerMenu before)
    {
    }

    private static void opened(ServerLevel level, Player player, BlockPos pos)
    {
        if (level.dimension() == VoidShores.WORLD_KEY && level.getBlockEntity(pos) instanceof Container)
            alarm(level, player, Vec3.atCenterOf(pos));
    }

    public void setHome(BlockPos home)
    {
        this.home = home;
    }

    public @Nullable BlockPos home()
    {
        return home;
    }

    public boolean isRummaging()
    {
        return entityData.get(DATA_RUMMAGING);
    }

    /** What it has snatched and carries. */
    public List<ItemStack> held()
    {
        return List.copyOf(held);
    }

    private void turnOn(Player player)
    {
        setTarget(player);
        unseen = 0;
        entityData.set(DATA_RUMMAGING, false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_RUMMAGING, false);
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(7);
        goalSelector.addGoal(1, new FleeHomeGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, CHASE_SPEED, false));
        goalSelector.addGoal(3, new GleanGoal());
        goalSelector.addGoal(4, new GoHomeGoal());
        goalSelector.addGoal(5, new RummageGoal());
        goalSelector.addGoal(6, new WanderGoal());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        var target = getTarget();
        if (target == null)
            return;
        unseen = hasLineOfSight(target) ? 0 : unseen + 1;
        if (!target.isAlive() || unseen > CALM_AFTER || target instanceof Player player && (player.isCreative() || player.isSpectator()))
            setTarget(null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() instanceof Player player)
            alarm(level, player, position());
        return hurt;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof Player player && held.size() < HOLD_MOST && random.nextFloat() < SNATCH_CHANCE)
            snatch(level, player);
        return hit;
    }

    /** Takes one stack from a player's pack, never what they hold, wear or keep on their hotbar, and makes for its wreck with it. */
    private void snatch(ServerLevel level, Player player)
    {
        var inventory = player.getInventory();
        var slots = new ArrayList<Integer>();
        for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++)
        {
            if (!inventory.getItem(slot).isEmpty())
                slots.add(slot);
        }
        if (slots.isEmpty())
            return;
        int slot = slots.get(random.nextInt(slots.size()));
        var stack = inventory.removeItemNoUpdate(slot);
        held.add(stack);
        player.containerMenu.broadcastChanges();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), player.getX(), player.getY() + 1, player.getZ(), 10, 0.25, 0.3, 0.25,
                0.08);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GLEANER_SNATCH, SoundSource.HOSTILE, 1, 1);
        fleeUntil = level.getGameTime() + FLEE_TICKS;
    }

    /** What it snatched falls where it dies whether or not mobs drop loot, as a fox's held item does. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source)
    {
        for (var stack : held)
            spawnAtLocation(level, stack);
        held.clear();
        super.dropAllDeathLoot(level, source);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.GLEANER;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (home != null)
            output.store("home", BlockPos.CODEC, home);
        if (!held.isEmpty())
            output.store("held", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(held));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("home", BlockPos.CODEC).orElse(null);
        held.clear();
        input.read("held", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(stacks -> stacks.stream().filter(stack -> !stack.isEmpty()).forEach(held::add));
    }

    private boolean farFromHome(double distance)
    {
        return home != null && home.distToCenterSqr(position()) > distance * distance;
    }

    /** Back to its wreck with what it snatched, for a while. */
    private final class FleeHomeGoal extends Goal
    {
        private int repath;

        FleeHomeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return level().getGameTime() < fleeUntil && home != null;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            if (--repath > 0)
                return;
            repath = 20;
            var to = home;
            var target = getTarget();
            // Already home with them on its heels, it runs on round the wreck away from them
            if (!farFromHome(3) && target != null)
            {
                var away = LandRandomPos.getPosAway(Gleaner.this, KEEP, 4, target.position());
                if (away != null)
                {
                    getNavigation().moveTo(away.x, away.y, away.z, FLEE_SPEED);
                    return;
                }
            }
            getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, FLEE_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Down to an unopened bundle the tide left near its wreck, which it tears open, taking all it held. */
    private final class GleanGoal extends Goal
    {
        private @Nullable BlockPos bundle;
        private int               look;
        private int               picking;
        private int               repath;
        private double            closest;
        private int               stalled;

        GleanGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (getTarget() != null || home == null || level().getGameTime() < fleeUntil || !(level() instanceof ServerLevel level))
                return false;
            if (--look > 0)
                return false;
            look = GLEAN_LOOK;
            bundle = net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.claim(level, Gleaner.this, home);
            return bundle != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return bundle != null && getTarget() == null && level().getBlockEntity(bundle) instanceof net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTile tile
                    && tile.sealed();
        }

        @Override
        public void start()
        {
            picking = 0;
            repath = 0;
            closest = Double.MAX_VALUE;
            stalled = 0;
            getNavigation().setRequiredPathLength((float) net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.GLEAN_REACH + KEEP * 2);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            if (!canContinueToUse() || !(level() instanceof ServerLevel level))
                return;
            var at = Vec3.atBottomCenterOf(bundle);
            getLookControl().setLookAt(at.x, at.y + 0.3, at.z);
            if (position().distanceToSqr(at) > GLEAN_NEAR * GLEAN_NEAR)
            {
                picking = 0;
                entityData.set(DATA_RUMMAGING, false);
                double away = position().distanceTo(at);
                if (away < closest - GLEAN_PROGRESS)
                {
                    closest = away;
                    stalled = 0;
                }
                else if (++stalled >= GLEAN_STALL)
                {
                    // No way to it, so it leaves this one be a while for another
                    shunned.put(bundle.immutable(), level.getGameTime() + GLEAN_SHUN);
                    net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.release(bundle, Gleaner.this);
                    bundle = null;
                    return;
                }
                if (--repath <= 0)
                {
                    repath = 20;
                    getNavigation().moveTo(at.x, at.y, at.z, GLEAN_SPEED);
                }
                return;
            }
            getNavigation().stop();
            entityData.set(DATA_RUMMAGING, true);
            if (picking++ % 10 == 0)
                level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GLEANER_RUMMAGE, SoundSource.HOSTILE, 0.7F, 0.9F);
            if (picking < GLEAN_TICKS || !(level.getBlockEntity(bundle) instanceof net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTile tile))
                return;
            var state = level.getBlockState(bundle);
            var taken = tile.glean(level);
            held.addAll(taken);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + 0.3, at.z, 16, 0.3, 0.2, 0.3, 0.05);
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GLEANER_SNATCH, SoundSource.HOSTILE, 1, 0.9F);
            stop();
            bundle = null;
        }

        @Override
        public void stop()
        {
            if (bundle != null)
                net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.release(bundle, Gleaner.this);
            entityData.set(DATA_RUMMAGING, false);
            getNavigation().stop();
            getNavigation().setRequiredPathLength(16);
            look = GLEAN_LOOK;
        }
    }

    /** Whether it gave up on a bundle there a little while ago, having found no way to it. */
    public boolean shuns(BlockPos pos)
    {
        long now = level().getGameTime();
        shunned.values().removeIf(until -> until <= now);
        return shunned.containsKey(pos);
    }

    /** Back to its wreck once it has nobody to fight. */
    private final class GoHomeGoal extends Goal
    {
        GoHomeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return getTarget() == null && farFromHome(KEEP + 2);
        }

        @Override
        public boolean canContinueToUse()
        {
            return getTarget() == null && farFromHome(2) && !getNavigation().isDone();
        }

        @Override
        public void start()
        {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1);
        }
    }

    /** About its wreck, never far. */
    private final class WanderGoal extends Goal
    {
        WanderGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (getTarget() != null || isRummaging() || random.nextInt(100) != 0)
                return false;
            var to = home == null ? LandRandomPos.getPos(Gleaner.this, KEEP, 3) : LandRandomPos.getPosTowards(Gleaner.this, KEEP, 3, Vec3.atBottomCenterOf(home));
            if (to == null || home != null && home.distToCenterSqr(to) > KEEP * KEEP)
                return false;
            getNavigation().moveTo(to.x, to.y, to.z, 0.8);
            return true;
        }

        @Override
        public boolean canContinueToUse()
        {
            return getTarget() == null && !getNavigation().isDone();
        }
    }

    /** Crouched over the ground, picking through it. */
    private final class RummageGoal extends Goal
    {
        private int left;

        RummageGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return getTarget() == null && onGround() && random.nextFloat() < RUMMAGE_CHANCE;
        }

        @Override
        public boolean canContinueToUse()
        {
            return getTarget() == null && left > 0;
        }

        @Override
        public void start()
        {
            left = RUMMAGE_TICKS;
            getNavigation().stop();
            entityData.set(DATA_RUMMAGING, true);
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GLEANER_RUMMAGE, SoundSource.HOSTILE, 0.6F, 1);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            left--;
            var ahead = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.6));
            getLookControl().setLookAt(ahead.x, getY(), ahead.z);
            if (left % 8 == 0 && level() instanceof ServerLevel level)
            {
                var ground = level.getBlockState(BlockPos.containing(ahead.x, getY() - 0.5, ahead.z));
                if (!ground.isAir())
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), ahead.x, getY() + 0.1, ahead.z, 4, 0.15, 0.05, 0.15, 0.05);
            }
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_RUMMAGING, false);
        }
    }
}
