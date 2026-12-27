package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What every keeper of the palatine halls shares. Each holds to an office and lets whoever passes be until it is given a reason not to; a warp shard
 * carried near one stops it, and it turns to watch its bearer, and what it lands a blow on it takes one shard from, until the last is taken and it goes
 * back to its office. It keeps what it took until it falls. It is stood up once, as the halls are written, and never again.
 */
public abstract class PalatineKeeper extends VoidMonster
{
    private static final EntityDataAccessor<Integer> DATA_WATCHED = SynchedEntityData.defineId(PalatineKeeper.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHARDS  = SynchedEntityData.defineId(PalatineKeeper.class, EntityDataSerializers.INT);

    /** How far off one feels a shard, and how far its bearer may then go before it lets them be. */
    private static final double SHARD_RANGE = 40;
    private static final double SHARD_LEAVE = 48;
    private static final int    SHARD_TICKS = 10;
    /** The halls are long and a keeper is seen from far down them, so one only rests once nobody could be watching. */
    private static final double REST_RANGE = 160;

    private static final int    PIN_SPARKS = 8;

    /** The limb something has hold of, -1 when none is, and how long it is held yet; and how long it is kept out of the stone. Never saved. */
    private int seized = -1, seizedLeft, pinned;

    /** Everyone who has struck it, or whose creature has. */
    private final Set<UUID> fighters = new HashSet<>();

    protected PalatineKeeper(EntityType<? extends PalatineKeeper> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_WATCHED, -1);
        builder.define(DATA_SHARDS, 0);
    }

    /** The mask it leaves whoever fought it, or null where it leaves none. */
    protected abstract @Nullable KeeperMask leaves();

    /** Whether it goes about its office, nobody having given it a reason not to. */
    public abstract boolean isCalm();

    /** Sends it back to its office, whatever it was doing to anyone. */
    protected abstract void calmDown();

    /** Somebody near took a splinter of a fallen shard, which it turns on them for if it can. */
    public abstract void robbed(Player thief);

    /** How much of it is out of the stone, 1 whole to 0 sunk away, as it is drawn and as it darkens what is near. */
    public abstract float presence(float partialTicks);

    /** Where the dark it carries is thickest. */
    public abstract Vec3 heart(float partialTicks);

    /** A noise that carried to it, told by {@link KeeperHearing}. */
    protected void hear(HallNoise noise, Vec3 at, @Nullable Entity maker)
    {
    }

    /** Whether its limbs can be struck now. */
    protected boolean limbsOut()
    {
        return isPickable();
    }

    /** How long one of its limbs would be held by something strong enough to take hold of it now, 0 where it can't be. */
    protected int holdable(int slot)
    {
        return 0;
    }

    /** Has something take hold of one of its limbs for as long as it can be held, and says whether it did. */
    public boolean seize(int slot, LivingEntity by)
    {
        int ticks = isAlive() && seized < 0 ? holdable(slot) : 0;
        if (ticks <= 0)
            return false;
        seized = slot;
        seizedLeft = ticks;
        roused(by);
        return true;
    }

    /** Whoever took hold of it gave it a reason to mind them. */
    protected void roused(LivingEntity by)
    {
    }

    public void letGo(int slot)
    {
        if (seized == slot)
            seized = -1;
    }

    public boolean isSeized(int slot)
    {
        return seized == slot && slot >= 0;
    }

    protected boolean isSeized()
    {
        return seized >= 0;
    }

    /** Keeps it out of the stone a while, as salt round it would. */
    public void pin(int ticks)
    {
        pinned = Math.max(pinned, ticks);
    }

    public boolean isPinned()
    {
        return pinned > 0;
    }

    /** A blow of its own was turned aside. */
    public void parried()
    {
    }

    /** A blow on one of its limbs. */
    protected abstract boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot);

    /** Client only: one of its limbs ticked, which its look is posed by. */
    protected void partSeen(KeeperPart part)
    {
    }

    /** Whom it has stopped to watch, a shard's bearer, or null. */
    public @Nullable Entity watched()
    {
        int id = entityData.get(DATA_WATCHED);
        return id < 0 ? null : level().getEntity(id);
    }

    /** How many warp shards it has taken. */
    public int shards()
    {
        return entityData.get(DATA_SHARDS);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive())
        {
            KeeperHearing.listen(level, this);
            if (seized >= 0 && (--seizedLeft <= 0 || holdable(seized) <= 0))
                seized = -1;
            if (pinned > 0 && --pinned % PIN_SPARKS == 0)
            {
                var at = heart(1);
                level.sendParticles(VoidHeart.VOID_EMBER_PARTICLE, at.x, at.y, at.z, 4, 0.6, 0.6, 0.6, 0.04);
            }
            if ((tickCount + getId()) % SHARD_TICKS == 0)
                lookForShards();
        }
    }

    private void lookForShards()
    {
        var watched = watched();
        if (watched instanceof Player player && isCalm() && bearsShard(player) && distanceToSqr(player) < SHARD_LEAVE * SHARD_LEAVE)
            return;
        var bearer = isCalm() ? level().getNearestPlayer(getX(), getY(), getZ(), SHARD_RANGE, entity -> entity instanceof Player player && bearsShard(player)) : null;
        entityData.set(DATA_WATCHED, bearer == null ? -1 : bearer.getId());
    }

    public static boolean bearsShard(Player player)
    {
        return player.isAlive() && !player.isSpectator() && player.getInventory().contains(stack -> stack.is(VoidHeartItems.WARP_SHARD));
    }

    /** Whether it would strike at something in its way: whoever it may attack, but none of the void's own. */
    protected boolean isFoe(Entity entity)
    {
        return entity instanceof LivingEntity living && living.isAlive() && !(living instanceof Enemy) && canAttack(living)
                && !(living instanceof Player player && (player.isCreative() || player.isSpectator())) && !DisruptionFields.shelters(living);
    }

    /** Lands a blow, taking a shard from whoever bears one; with their last taken it is done with them. */
    protected boolean strike(ServerLevel level, LivingEntity foe, float damage)
    {
        if (!foe.hurtServer(level, damageSources().mobAttack(this), damage))
            return false;
        if (foe instanceof Player player && bearsShard(player))
        {
            takeShard(player);
            if (!bearsShard(player))
                calmDown();
        }
        return true;
    }

    private void takeShard(Player player)
    {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            if (inventory.getItem(slot).is(VoidHeartItems.WARP_SHARD))
            {
                inventory.removeItem(slot, 1);
                entityData.set(DATA_SHARDS, shards() + 1);
                return;
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (int left = shards(); left > 0; left -= 64)
            spawnAtLocation(level, new ItemStack(VoidHeartItems.WARP_SHARD, Math.min(64, left)));
        entityData.set(DATA_SHARDS, 0);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        // Nothing that shelters where it can't come reaches it either
        if (DisruptionFields.shelters(source.getEntity()) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        // Counted first, since the blow may be its last
        var by = source.getEntity() instanceof OwnableEntity owned && owned.getOwner() instanceof Player owner ? owner : source.getEntity();
        boolean counted = damage > 0 && by instanceof Player player && !player.isSpectator() && fighters.add(player.getUUID());
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt && counted)
            fighters.remove(by.getUUID());
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        boolean stood = !isRemoved() && !dead;
        super.die(source);
        if (stood && dead && level() instanceof ServerLevel level)
            fell(level, Set.copyOf(fighters));
    }

    /** It fell to those who struck it. */
    protected void fell(ServerLevel level, Set<UUID> fighters)
    {
        var mask = leaves();
        if (mask != null)
            KeeperMasks.fell(level.getServer(), mask, fighters);
    }

    protected void sound(SoundEvent sound, Vec3 at, float volume)
    {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, 0.95F + random.nextFloat() * 0.1F);
    }

    protected KeeperPart makePart(ServerLevel level, int slot, float width, float height, Vec3 at)
    {
        var part = KeeperContent.PART.create(level, EntitySpawnReason.TRIGGERED);
        if (part == null)
            throw new IllegalStateException("No part could be made for " + this);
        part.setPos(at);
        part.hold(this, slot, width, height);
        level.addFreshEntity(part);
        return part;
    }

    @Override
    protected boolean restsUnwatched()
    {
        return level().dimension() == VoidPalatine.WORLD_KEY;
    }

    @Override
    protected double restRange()
    {
        return REST_RANGE;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void pushEntities()
    {
    }

    /** It is far too heavy to be thrown. */
    @Override
    public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect)
    {
    }

    @Override
    public void push(double x, double y, double z)
    {
    }

    /** Whether salt lies within so many blocks of a place, on its level or a step from it, or a disruption field holds it, which bars it as salt does. */
    protected static boolean saltNear(Level level, Vec3 at, int radius)
    {
        if (DisruptionFields.holds(level, at))
            return true;
        var middle = BlockPos.containing(at);
        for (var pos : BlockPos.betweenClosed(middle.offset(-radius, -1, -radius), middle.offset(radius, 1, radius)))
        {
            if (net.voxelindustry.voidheart.common.content.salt.SaltWard.isSalt(level, pos))
                return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Shards", shards());
        output.store("Fighters", UUIDUtil.STRING_CODEC.listOf(), List.copyOf(fighters));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_SHARDS, input.getIntOr("Shards", 0));
        fighters.clear();
        fighters.addAll(input.read("Fighters", UUIDUtil.STRING_CODEC.listOf()).orElse(List.of()));
    }
}
