package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.RegistrarStamp;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Archive's warden: a stooped clerk automaton with a ledger chained to its chest, card drawers in its torso, lit lenses and a brass stamp in its right
 * hand. Idle, it stamps away at its ledger, which is how it is first heard. In a fight, every {@link RegistrarStamp#COOLDOWN_TICKS} with a foe within
 * {@link RegistrarStamp#NOTICE} it opens the ledger, the pages riffle and the stamp rises, then it comes down on whoever stands before it. What a stamped
 * player holds in their main hand is filed into the empty catalogue drawer of its room farthest from them, the drawer's label lights, and it keeps by
 * that drawer, going after foes only within {@link RegistrarStamp#LEASH} of it. Pulling the drawer takes the item back. With every drawer full it only
 * stamps, and it never files a creative player's hand. When it falls every drawer springs open.
 */
public class Registrar extends Automaton
{
    public static final float FIST_DAMAGE = 14;
    public static final byte  WORK_EVENT  = 92;

    /** Ticks into its stamp: the ledger open through the tell, then its recovery; 0 when it isn't stamping. */
    private static final EntityDataAccessor<Integer> DATA_STAMP = SynchedEntityData.defineId(Registrar.class, EntityDataSerializers.INT);

    private static final int    EXPERIENCE         = 100;
    private static final double SPEED              = 0.22;
    private static final double HEALTH             = 220;
    private static final double ARMOR              = 12;
    private static final double KNOCKBACK          = 0.6;
    private static final double SIGHT_RANGE        = 32;
    /** Ticks after it notices a foe before it may first stamp. */
    private static final int    FIRST_STAMP_DELAY  = 20;
    /** How far it turns toward its foe each tick of the tell, in degrees. */
    private static final float  STAMP_TURN         = 15;
    /** How far around it it looks for the drawers of its room, across and up or down, and how often it looks again. */
    private static final int    DRAWER_SEARCH      = 24;
    private static final int    DRAWER_SEARCH_RISE = 8;
    private static final int    DRAWER_SEARCH_TICKS = 100;
    /** How long its idle stamping lasts on the client, in ticks. */
    public static final int     WORK_TICKS         = 10;
    private static final float  STAMP_VOLUME       = 1.8F;
    private static final float  WORK_VOLUME        = 1.2F;
    /** Where its stamp comes down before it, from its feet. */
    private static final double STAMP_FORWARD      = 1.3;

    private int stampCooldown = FIRST_STAMP_DELAY;
    private boolean forceStamp;
    /** The drawer it last filed into, which it keeps by while it holds something. */
    private @Nullable BlockPos kept;
    /** The drawers set in the walls of the room it was written into, when it was; one placed otherwise looks for drawers about it. */
    private final List<BlockPos> assigned = new ArrayList<>();
    private final List<BlockPos> drawers = new ArrayList<>();
    private long nextDrawerSearch;
    /** On the client: ticks left of its idle stamping. */
    private int workTicks;

    public Registrar(EntityType<? extends Registrar> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, FIST_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STAMP, 0);
    }

    /** Ticks into its stamp, or 0. */
    public int stampTicks()
    {
        return entityData.get(DATA_STAMP);
    }

    /** On the client: ticks left of its idle stamping, or 0. */
    public int workTicks()
    {
        return workTicks;
    }

    /** The drawer it keeps by, or null. */
    public @Nullable BlockPos kept()
    {
        return kept;
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new StampGoal());
        goalSelector.addGoal(2, new KeepDrawerGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1, true)
        {
            @Override
            public boolean canUse()
            {
                return mayChase() && super.canUse();
            }

            @Override
            public boolean canContinueToUse()
            {
                return mayChase() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.6)
        {
            @Override
            public boolean canUse()
            {
                return kept == null && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.REGISTRAR;
    }

    /** Idle, it is heard stamping away at its ledger. */
    @Override
    public void playAmbientSound()
    {
        if (isDormant())
            return;
        if (getTarget() != null || !(level() instanceof ServerLevel level))
        {
            super.playAmbientSound();
            return;
        }
        level.broadcastEntityEvent(this, WORK_EVENT);
        playSound(VoidHeartSounds.REGISTRAR_STAMP, WORK_VOLUME, 0.95F + random.nextFloat() * 0.1F);
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == WORK_EVENT)
        {
            workTicks = WORK_TICKS;
            return;
        }
        super.handleEntityEvent(event);
    }

    /** While it stamps, its whole body turns with its head toward its foe. */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (stampTicks() > 0 && stampTicks() <= RegistrarStamp.TELL_TICKS)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), STAMP_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
        {
            if (workTicks > 0)
                workTicks--;
            effects();
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            stampCooldown = Math.max(stampCooldown, FIRST_STAMP_DELAY);
        else if (stampCooldown > 0)
            stampCooldown--;
        // A drawer pulled empty is no longer kept
        if (kept != null && !(level.getBlockEntity(kept) instanceof CatalogueDrawerTile drawer && drawer.isFull()))
            kept = null;
    }

    /**
     * Opens its ledger at once if it has a target, wherever the target stands, whatever the cooldown; the stamp still only lands on one before it: for
     * review.
     *
     * @return whether it will
     */
    public boolean stampNow()
    {
        if (getTarget() == null || stampTicks() > 0)
            return false;
        stampCooldown = 0;
        forceStamp = true;
        return true;
    }

    /** Gives it the drawers of the room it was written into, so it knows those however far across the room they lie. */
    public void assignDrawers(List<BlockPos> drawers)
    {
        assigned.clear();
        assigned.addAll(drawers);
    }

    /** The catalogue drawers of its room still standing: those it was given, or else those found about it, looked for again now and then. */
    public List<CatalogueDrawerTile> drawers(ServerLevel level)
    {
        if (!assigned.isEmpty())
        {
            var found = new ArrayList<CatalogueDrawerTile>();
            for (var pos : assigned)
            {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CatalogueDrawerTile drawer)
                    found.add(drawer);
            }
            return found;
        }
        if (level.getGameTime() >= nextDrawerSearch)
        {
            nextDrawerSearch = level.getGameTime() + DRAWER_SEARCH_TICKS;
            drawers.clear();
            int minChunkX = (blockPosition().getX() - DRAWER_SEARCH) >> 4, maxChunkX = (blockPosition().getX() + DRAWER_SEARCH) >> 4;
            int minChunkZ = (blockPosition().getZ() - DRAWER_SEARCH) >> 4, maxChunkZ = (blockPosition().getZ() + DRAWER_SEARCH) >> 4;
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++)
            {
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++)
                {
                    var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                    if (chunk == null)
                        continue;
                    for (var entity : chunk.getBlockEntities().values())
                    {
                        var pos = entity.getBlockPos();
                        if (entity instanceof CatalogueDrawerTile && Math.abs(pos.getY() - getBlockY()) <= DRAWER_SEARCH_RISE
                            && Math.abs(pos.getX() - getBlockX()) <= DRAWER_SEARCH && Math.abs(pos.getZ() - getBlockZ()) <= DRAWER_SEARCH)
                            drawers.add(pos.immutable());
                    }
                }
            }
        }
        var found = new ArrayList<CatalogueDrawerTile>();
        for (var pos : drawers)
        {
            if (level.getBlockEntity(pos) instanceof CatalogueDrawerTile drawer)
                found.add(drawer);
        }
        return found;
    }

    /**
     * Files what the player holds in their main hand into the empty drawer farthest from them, and keeps by it.
     *
     * @return whether it filed anything
     */
    private boolean file(ServerLevel level, Player player)
    {
        var stack = player.getMainHandItem();
        if (stack.isEmpty() || player.getAbilities().instabuild || player.isSpectator())
            return false;
        var found = drawers(level);
        double[][] at = new double[found.size()][];
        boolean[] full = new boolean[found.size()];
        for (int index = 0; index < found.size(); index++)
        {
            var pos = found.get(index).getBlockPos();
            at[index] = new double[] { pos.getX() + 0.5, pos.getZ() + 0.5 };
            full[index] = found.get(index).isFull();
        }
        int pick = RegistrarStamp.pick(at, full, player.getX(), player.getZ());
        if (pick < 0)
            return false;

        var drawer = found.get(pick);
        var filed = stack.copy();
        drawer.file(filed);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        kept = drawer.getBlockPos();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, filed.getItem()), player.getX(), player.getY() + 1.1, player.getZ(), 12, 0.2, 0.2, 0.2, 0.08);
        var front = drawer.getBlockState().getValue(CatalogueDrawerBlock.FACING);
        level.sendParticles(ParticleTypes.ENCHANT, kept.getX() + 0.5 + front.getStepX() * 0.6, kept.getY() + 0.5, kept.getZ() + 0.5 + front.getStepZ() * 0.6, 16,
                0.25, 0.25, 0.25, 0.4);
        level.playSound(null, kept, VoidHeartSounds.REGISTRAR_FILE, SoundSource.HOSTILE, 1.4F, 0.8F);
        return true;
    }

    /** Where it stands to keep the drawer: before its front. */
    private @Nullable Vec3 post()
    {
        if (kept == null || !(level().getBlockState(kept).getBlock() instanceof CatalogueDrawerBlock))
            return null;
        var front = level().getBlockState(kept).getValue(CatalogueDrawerBlock.FACING);
        return Vec3.atBottomCenterOf(kept.relative(front).below());
    }

    /** Whether it may go after its foe: always, unless it keeps a drawer and the foe is beyond its leash of it. */
    private boolean mayChase()
    {
        var post = post();
        var target = getTarget();
        return post == null || target == null || RegistrarStamp.mayChase(Math.sqrt(target.distanceToSqr(post)));
    }

    /** At its fall every drawer of its room springs open. */
    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel level)
        {
            // Looked for afresh, so a drawer set down since the last search springs open too
            nextDrawerSearch = 0;
            for (var drawer : drawers(level))
            {
                drawer.springOpen();
                level.playSound(null, drawer.getBlockPos(), VoidHeartSounds.CATALOGUE_DRAWER_SPRING, SoundSource.BLOCKS, 1, 0.9F + random.nextFloat() * 0.2F);
            }
        }
        super.die(source);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (kept != null)
            output.store("Kept", BlockPos.CODEC, kept);
        if (!assigned.isEmpty())
            output.store("Drawers", BlockPos.CODEC.listOf(), List.copyOf(assigned));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        kept = input.read("Kept", BlockPos.CODEC).orElse(null);
        assignDrawers(input.read("Drawers", BlockPos.CODEC.listOf()).orElse(List.of()));
    }

    /** Pages riffle out of its ledger through the tell, and dust puffs where the stamp comes down. */
    private void effects()
    {
        int stamp = stampTicks();
        if (stamp > 0 && stamp < RegistrarStamp.TELL_TICKS && random.nextInt(2) == 0)
        {
            double forwardX = -Mth.sin(yBodyRot * Mth.DEG_TO_RAD), forwardZ = Mth.cos(yBodyRot * Mth.DEG_TO_RAD);
            level().addParticle(ParticleTypes.ENCHANT, getX() + forwardX * 0.6, getY() + 1.7, getZ() + forwardZ * 0.6,
                    (random.nextDouble() - 0.5) * 0.6, random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.6);
        }
        if (stamp == RegistrarStamp.TELL_TICKS + 1)
        {
            var at = stampFoot();
            for (int puff = 0; puff < 8; puff++)
                level().addParticle(ParticleTypes.POOF, at.x + (random.nextDouble() - 0.5) * 0.6, at.y + 0.1, at.z + (random.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
        }
    }

    /** Where its stamp comes down, before it on the floor. */
    public Vec3 stampFoot()
    {
        double forwardX = -Mth.sin(yBodyRot * Mth.DEG_TO_RAD);
        double forwardZ = Mth.cos(yBodyRot * Mth.DEG_TO_RAD);
        return new Vec3(getX() + forwardX * STAMP_FORWARD, getY(), getZ() + forwardZ * STAMP_FORWARD);
    }

    /**
     * It opens its ledger for {@link RegistrarStamp#TELL_TICKS}, turning to its foe, then brings the stamp down on whoever stands before it and files
     * what a stamped player holds, and stands over the ledger a moment.
     */
    private final class StampGoal extends Goal
    {
        private StampGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (stampCooldown > 0 || target == null || !target.isAlive() || isOverloaded())
                return false;
            return forceStamp || distanceToSqr(target) <= RegistrarStamp.NOTICE * RegistrarStamp.NOTICE;
        }

        @Override
        public boolean canContinueToUse()
        {
            return stampTicks() > 0 && !isOverloaded();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            entityData.set(DATA_STAMP, 1);
            playSound(VoidHeartSounds.REGISTRAR_RIFFLE, 1.4F, 1);
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_STAMP, 0);
            stampCooldown = RegistrarStamp.COOLDOWN_TICKS;
            forceStamp = false;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a stamp already over must not start another past its cooldown
            if (stampTicks() == 0 || isOverloaded())
                return;
            getNavigation().stop();
            var level = (ServerLevel) level();
            var target = getTarget();
            int stamp = stampTicks();
            if (target != null && stamp < RegistrarStamp.TELL_TICKS)
            {
                getLookControl().setLookAt(target, 30, 30);
                float toward = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
                setYRot(Mth.approachDegrees(getYRot(), toward, STAMP_TURN));
            }
            if (stamp == RegistrarStamp.TELL_TICKS)
                bringDown(level, target);
            int next = stamp + 1;
            entityData.set(DATA_STAMP, next > RegistrarStamp.TELL_TICKS + RegistrarStamp.RECOVER_TICKS ? 0 : next);
        }

        private void bringDown(ServerLevel level, @Nullable LivingEntity target)
        {
            playSound(VoidHeartSounds.REGISTRAR_STAMP, STAMP_VOLUME, 0.8F + random.nextFloat() * 0.1F);
            if (target == null || !target.isAlive() || !getSensing().hasLineOfSight(target)
                || !RegistrarStamp.lands(target.getX() - getX(), target.getY() - getY(), target.getZ() - getZ(), yBodyRot, target.getBbWidth() / 2))
                return;
            boolean struck = target.hurtServer(level, damageSources().mobAttack(Registrar.this), RegistrarStamp.DAMAGE);
            if (struck && target instanceof Player player)
                file(level, player);
        }
    }

    /** Having filed into a drawer, it goes back to stand before it whenever it strays, unless after a foe still near it. */
    private final class KeepDrawerGoal extends Goal
    {
        private KeepDrawerGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            var post = post();
            if (post == null || stampTicks() > 0)
                return false;
            var target = getTarget();
            return RegistrarStamp.straysFrom(Math.sqrt(distanceToSqr(post)), target == null ? -1 : Math.sqrt(target.distanceToSqr(post)));
        }

        @Override
        public boolean canContinueToUse()
        {
            var post = post();
            return post != null && !getNavigation().isDone() && distanceToSqr(post) > 1;
        }

        @Override
        public void start()
        {
            var post = post();
            if (post == null)
                return;
            // Right up to the drawer, not only within a block of it
            var path = getNavigation().createPath(BlockPos.containing(post), 0);
            if (path != null)
                getNavigation().moveTo(path, 1);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }
}
