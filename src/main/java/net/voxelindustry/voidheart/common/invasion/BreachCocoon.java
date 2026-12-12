package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * A veined sac of flesh a gorger spun round itself where it finished feeding, a shoggoth taking shape inside. It ripens by {@link CocoonGrowth}, swelling
 * and toughening, and ripe it bursts and lets the shoggoth out. It listens for vibrations as sculk does: what a player makes near it builds up as noise
 * and fades, and once enough has built up in one that holds a shoggoth it breaks at once and flings the shoggoth, as strong as the cocoon was grown, at
 * whoever woke it. It can be killed, and the shoggoth with it, but every blow is noise.
 * <p>
 * Roe, its own kind of entity on the same body, is what a lamprey lays instead under its breach's raft or on a tether: it hangs in the water, hears a
 * boat rowed past as whoever rows it, and hatches a {@link Skate} rather than a shoggoth.
 */
public class BreachCocoon extends VoidMonster implements VibrationSystem
{
    private static final EntityDataAccessor<Float>   DATA_GROWTH = SynchedEntityData.defineId(BreachCocoon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_UNREST = SynchedEntityData.defineId(BreachCocoon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_BREAK  = SynchedEntityData.defineId(BreachCocoon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SPREADER = SynchedEntityData.defineId(BreachCocoon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_CLING  = SynchedEntityData.defineId(BreachCocoon.class, EntityDataSerializers.INT);

    private static final MobSounds SOUNDS = new MobSounds(SoundEvents.WARDEN_HEARTBEAT, SoundEvents.SLIME_HURT, SoundEvents.SLIME_DEATH,
            SoundEvents.SLIME_SQUISH_SMALL);

    // How long it bursts open once woken or ripe, and how often its health and size follow its growth
    public static final  int BREAK_TICKS  = 10;
    private static final int GROWTH_STEP  = 20;
    private static final int UNREST_STEP  = 4;
    private static final int FLESH_COLOR  = 0x6E2A34;

    private final DynamicGameEventListener<VibrationSystem.Listener> listener;
    private final VibrationSystem.User                               hearing = new Hearing();
    private       VibrationSystem.Data                               vibrations = new VibrationSystem.Data();

    private long            node;
    // Spun for a breach, so gone with it
    private boolean         bound;
    // When that breach broke, so one broken again after a reset doesn't take it for its own
    private long            instance = Breach.ANY_BREAK;
    private float           noise;
    private @Nullable UUID  waker;

    public BreachCocoon(EntityType<? extends BreachCocoon> type, Level level)
    {
        super(type, level);
        listener = new DynamicGameEventListener<>(new VibrationSystem.Listener(this));
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(InvasionBalance.COCOON_HEALTH_YOUNG, 0, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.SCALE, InvasionBalance.COCOON_SCALE_YOUNG);
    }

    /**
     * A new cocoon, this grown, tied to the breach whose gorger spun it, standing where it was.
     */
    public static @Nullable BreachCocoon spin(ServerLevel level, Vec3 at, float yaw, long node, float growth)
    {
        return spin(level, at, yaw, node, growth, false, null);
    }

    /**
     * A new cocoon, holding a spreader or a shoggoth, standing on the ground or hanging from the side of a block toward a direction.
     */
    public static @Nullable BreachCocoon spin(ServerLevel level, Vec3 at, float yaw, long node, float growth, boolean spreader, @Nullable Direction cling)
    {
        var cocoon = InvasionContent.COCOON.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (cocoon == null)
            return null;
        cocoon.snapTo(at.x, at.y, at.z, yaw, 0);
        cocoon.node = node;
        cocoon.bound = true;
        var breach = BreachState.get(level).breach(node);
        if (breach != null)
            cocoon.instance = breach.instance();
        cocoon.entityData.set(DATA_SPREADER, spreader);
        cocoon.setCling(cling);
        cocoon.setGrowth(growth);
        cocoon.setHealth(cocoon.getMaxHealth());
        level.addFreshEntity(cocoon);
        return cocoon;
    }

    @Override
    protected MobSounds sounds()
    {
        return SOUNDS;
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_GROWTH, 0F);
        builder.define(DATA_UNREST, 0F);
        builder.define(DATA_BREAK, -1);
        builder.define(DATA_SPREADER, false);
        builder.define(DATA_CLING, -1);
    }

    public float growth()
    {
        return entityData.get(DATA_GROWTH);
    }

    /**
     * How near the noise it has heard is to waking it, from 0 to 1, which makes it shudder.
     */
    public float unrest()
    {
        return entityData.get(DATA_UNREST);
    }

    /**
     * Ticks into bursting open, or -1.
     */
    public int breakAge()
    {
        return entityData.get(DATA_BREAK);
    }

    public float noise()
    {
        return noise;
    }

    /**
     * Whether it holds a spreader rather than a shoggoth.
     */
    public boolean holdsSpreader()
    {
        return entityData.get(DATA_SPREADER);
    }

    /**
     * The side of the block it hangs from, as the direction from it to that block, or null standing on the ground.
     */
    public @Nullable Direction cling()
    {
        int cling = entityData.get(DATA_CLING);
        return cling < 0 ? null : Direction.from3DDataValue(cling);
    }

    private void setCling(@Nullable Direction cling)
    {
        entityData.set(DATA_CLING, cling == null ? -1 : cling.get3DDataValue());
        // Roe floats where it was laid, held up by the water even once what it hung from is gone
        setNoGravity(cling != null || isRoe());
    }

    /**
     * Whether it is roe a lamprey laid under the raft or on a tether, which hatches a skate, rather than a cocoon a gorger spun on land.
     */
    public boolean isRoe()
    {
        return getType() == InvasionContent.ROE;
    }

    /**
     * Roe laid by a lamprey, hanging from the raft over it or the tether beside it, toward a direction, under water.
     */
    public static @Nullable BreachCocoon layRoe(ServerLevel level, Vec3 at, float yaw, long node, float growth, Direction cling)
    {
        var roe = InvasionContent.ROE.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (roe == null)
            return null;
        roe.snapTo(at.x, at.y, at.z, yaw, 0);
        roe.node = node;
        roe.bound = true;
        var breach = BreachState.get(level).breach(node);
        if (breach != null)
            roe.instance = breach.instance();
        roe.setCling(cling);
        roe.setGrowth(growth);
        roe.setHealth(roe.getMaxHealth());
        level.addFreshEntity(roe);
        return roe;
    }

    /**
     * Roe lies under water for good.
     */
    @Override
    public boolean canBreatheUnderwater()
    {
        return isRoe() || super.canBreatheUnderwater();
    }

    public long node()
    {
        return node;
    }

    /**
     * Whether it was spun for a breach that is gone, or since reset and broken anew. Node 0 is a node like any other, so being spun for one is kept
     * apart.
     */
    private boolean orphaned(ServerLevel level)
    {
        return bound && !Breach.holds(BreachState.get(level).breach(node), instance);
    }

    /**
     * Sets how grown it is, its health and size following, its share of health kept.
     */
    public void setGrowth(float growth)
    {
        float share = getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 1;
        entityData.set(DATA_GROWTH, Math.max(0, Math.min(1, growth)));
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null)
            health.setBaseValue(CocoonGrowth.maxHealth(growth()));
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null)
            scale.setBaseValue(CocoonGrowth.scale(growth()));
        setHealth(share * getMaxHealth());
    }

    /**
     * Noise heard from a player, which wakes it once enough has built up.
     */
    public void hear(float amount, @Nullable Player from)
    {
        if (breakAge() >= 0)
            return;
        noise += amount;
        if (from != null)
            waker = from.getUUID();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        // Its breach closed or deleted, perhaps while its chunk lay unloaded, nothing inside it comes out
        if (orphaned(level))
        {
            discard();
            return;
        }
        // The block it hung from broken away, it drops
        var cling = cling();
        if (cling != null)
        {
            var support = blockPosition().relative(cling);
            if (level.isLoaded(support) && !level.getBlockState(support).isFaceSturdy(level, support, cling.getOpposite()))
                setCling(null);
        }
        VibrationSystem.Ticker.tick(level, vibrations, hearing);

        int breaking = breakAge();
        if (breaking >= 0)
        {
            if (breaking >= BREAK_TICKS)
                burst(level);
            else
                entityData.set(DATA_BREAK, breaking + 1);
            return;
        }

        if (tickCount % GROWTH_STEP == 0)
            setGrowth(CocoonGrowth.growth(growth(), GROWTH_STEP));
        noise = CocoonGrowth.calmed(noise, 1);
        if (tickCount % UNREST_STEP == 0)
            entityData.set(DATA_UNREST, Math.min(1, noise / InvasionBalance.COCOON_WAKE));

        if (CocoonGrowth.wakes(noise, growth()))
            startBreaking(level);
        else if (CocoonGrowth.isRipe(growth()))
        {
            waker = null;
            startBreaking(level);
        }
    }

    private void startBreaking(ServerLevel level)
    {
        if (breakAge() >= 0)
            return;
        entityData.set(DATA_BREAK, 0);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, getSoundSource(), 1.6F, 0.5F);
        level.playSound(null, blockPosition(), SoundEvents.WARDEN_HEARTBEAT, getSoundSource(), 2F, 1.6F);
    }

    /**
     * Bursts open: a spray of gore and the shoggoth inside, as strong as the cocoon was grown, flung at whoever woke it.
     */
    private void burst(ServerLevel level)
    {
        // Its breach gone, perhaps while it lay unloaded mid-break, it falls apart with nothing inside
        if (orphaned(level))
        {
            discard();
            return;
        }
        var center = position().add(0, getBbHeight() * 0.5, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), center.x, center.y, center.z,
                50, getBbWidth() * 0.4, getBbHeight() * 0.4, getBbWidth() * 0.4, 0.3);
        level.sendParticles(new DustParticleOptions(FLESH_COLOR, 1.6F), center.x, center.y, center.z, 24, getBbWidth() * 0.5, getBbHeight() * 0.5,
                getBbWidth() * 0.5, 0.1);
        level.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z, 16, 0.3, 0.3, 0.3, 0.08);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_DEATH, getSoundSource(), 1.8F, 0.4F);
        level.playSound(null, blockPosition(), SoundEvents.SNIFFER_EGG_HATCH, getSoundSource(), 1.6F, 0.6F);

        float share = CocoonGrowth.shoggothShare(growth());
        if (share > 0 && isRoe())
            Skate.hatch(level, this, share, waker == null ? null : level.getPlayerByUUID(waker));
        else if (share > 0)
        {
            // A spreader's cocoon opening once its breach is full holds a shoggoth instead, so no spreader is born past the limit
            if (holdsSpreader() && Infestations.roomForSpreader(level, node, false))
                Spreader.release(level, position(), node);
            else
                hatch(level, share);
        }
        discard();
    }

    private void hatch(ServerLevel level, float share)
    {
        LesserShoggoth shoggoth = VoidHeartEntities.LESSER_SHOGGOTH.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (shoggoth == null)
            return;
        shoggoth.snapTo(getX(), getY(), getZ(), getYRot(), 0);
        shoggoth.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        shoggoth.setHealth(Math.max(1, shoggoth.getMaxHealth() * share));

        var player = waker == null ? null : level.getPlayerByUUID(waker);
        if (player != null && player.isAlive() && !player.isSpectator() && player.distanceToSqr(this) < 48 * 48)
        {
            shoggoth.setTarget(player);
            var toward = player.position().subtract(position());
            var flat = new Vec3(toward.x, 0, toward.z);
            var push = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize().scale(InvasionBalance.COCOON_LAUNCH);
            shoggoth.setDeltaMovement(push.x, InvasionBalance.COCOON_LAUNCH_LIFT, push.z);
            shoggoth.needsSync = true;
        }
        level.addFreshEntity(shoggoth);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Hanging from a wall, it sits partly in it
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL))
            return false;
        // Every blow from a player is loud; one that wakes it breaks it open before it lands
        if (breakAge() < 0 && source.getEntity() instanceof Player player && !player.isSpectator())
        {
            hear(InvasionBalance.COCOON_BLOW_NOISE, player);
            if (CocoonGrowth.wakes(noise, growth()))
            {
                startBreaking(level);
                entityData.set(DATA_BREAK, BREAK_TICKS);
                return false;
            }
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public void push(Entity entity)
    {
    }

    @Override
    public void push(double x, double y, double z)
    {
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> action)
    {
        if (level() instanceof ServerLevel server)
            action.accept(listener, server);
    }

    @Override
    public VibrationSystem.Data getVibrationData()
    {
        return vibrations;
    }

    @Override
    public VibrationSystem.User getVibrationUser()
    {
        return hearing;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("Node", node);
        output.putBoolean("Bound", bound);
        if (instance != Breach.ANY_BREAK)
            output.putLong("Instance", instance);
        output.putFloat("Growth", growth());
        output.putBoolean("Spreader", holdsSpreader());
        output.putInt("Cling", entityData.get(DATA_CLING));
        output.putFloat("Noise", noise);
        output.putInt("Break", breakAge());
        if (waker != null)
            output.store("Waker", UUIDUtil.CODEC, waker);
        output.store("listener", VibrationSystem.Data.CODEC, vibrations);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        node = input.getLongOr("Node", 0);
        bound = input.getBooleanOr("Bound", node != 0);
        instance = input.getLongOr("Instance", input.getLongOr("BrokeAt", Breach.ANY_BREAK));
        entityData.set(DATA_SPREADER, input.getBooleanOr("Spreader", false));
        int cling = input.getIntOr("Cling", -1);
        setCling(cling < 0 || cling > 5 ? null : Direction.from3DDataValue(cling));
        float growth = input.getFloatOr("Growth", 0);
        setGrowth(Float.isFinite(growth) ? growth : 0);
        float heard = input.getFloatOr("Noise", 0);
        noise = Float.isFinite(heard) ? Math.max(0, heard) : 0;
        entityData.set(DATA_BREAK, Math.clamp(input.getIntOr("Break", -1), -1, BREAK_TICKS));
        waker = input.read("Waker", UUIDUtil.CODEC).orElse(null);
        vibrations = input.read("listener", VibrationSystem.Data.CODEC).orElseGet(VibrationSystem.Data::new);
    }

    /**
     * Hears what players do round it, as a sculk sensor hears it: footsteps but not sneaking, blocks broken and placed, blows struck and the rest.
     */
    private class Hearing implements VibrationSystem.User
    {
        private final PositionSource position = new EntityPositionSource(BreachCocoon.this, BreachCocoon.this.getEyeHeight());

        @Override
        public int getListenerRadius()
        {
            return InvasionBalance.COCOON_HEARING;
        }

        @Override
        public PositionSource getPositionSource()
        {
            return position;
        }

        @Override
        public boolean canReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event, GameEvent.Context context)
        {
            return !isDeadOrDying() && breakAge() < 0 && player(context.sourceEntity(), null) != null;
        }

        @Override
        public void onReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event, @Nullable Entity source, @Nullable Entity projectileOwner,
                float distance)
        {
            var player = player(source, projectileOwner);
            if (player != null)
                hear(CocoonGrowth.noiseOf(VibrationSystem.getGameEventFrequency(event)), player);
        }

        private @Nullable Player player(@Nullable Entity source, @Nullable Entity owner)
        {
            // A boat rowed past is heard as whoever rows it
            if (source != null && source.getControllingPassenger() instanceof Player rower && !rower.isSpectator())
                return rower;
            if (owner instanceof Player player && !player.isSpectator())
                return player;
            if (source instanceof Player player && !player.isSpectator())
                return player;
            if (source instanceof net.minecraft.world.entity.projectile.Projectile projectile && projectile.getOwner() instanceof Player player
                    && !player.isSpectator())
                return player;
            return null;
        }
    }
}
