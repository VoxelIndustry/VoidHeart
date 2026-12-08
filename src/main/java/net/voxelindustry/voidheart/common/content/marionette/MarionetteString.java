package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * The hit target along one of a Marionette's strings: a blow or a projectile that lands on it cuts that string. Never saved, its puppet raises it again; it
 * draws nothing, the puppet's renderer draws the thread.
 */
public class MarionetteString extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_PUPPET = SynchedEntityData.defineId(MarionetteString.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INDEX = SynchedEntityData.defineId(MarionetteString.class, EntityDataSerializers.INT);

    private @Nullable AABB hit;

    public MarionetteString(EntityType<? extends MarionetteString> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    MarionetteString(Level level, Marionette puppet, int index)
    {
        this(VoidHeartEntities.MARIONETTE_STRING, level);
        entityData.set(DATA_PUPPET, puppet.getId());
        entityData.set(DATA_INDEX, index);
        follow(puppet);
    }

    public int index()
    {
        return entityData.get(DATA_INDEX);
    }

    public @Nullable Marionette puppet()
    {
        return level().getEntity(entityData.get(DATA_PUPPET)) instanceof Marionette puppet ? puppet : null;
    }

    /**
     * Lays the target along the string where its puppet now holds it.
     */
    void follow(Marionette puppet)
    {
        var line = puppet.stringLine(index());
        hit = MarionetteRig.hitBox(line);
        var middle = line.bottom().lerp(line.top(), 0.5);
        setOldPosAndRot(middle, 0, 0);
        setPos(middle);
    }

    @Override
    public void tick()
    {
        var puppet = puppet();
        if (puppet == null || puppet.isCut(index()) || puppet.isDeadOrDying())
        {
            if (!level().isClientSide() && (puppet == null || puppet.isRemoved() || puppet.isCut(index())))
                discard();
            return;
        }
        // The client lays its own copy each tick, so the crosshair finds the thread where it is drawn
        if (level().isClientSide())
            follow(puppet);
    }

    @Override
    protected AABB makeBoundingBox(Vec3 position)
    {
        return hit != null ? hit : super.makeBoundingBox(position);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (!(source.getDirectEntity() instanceof Player) && !(source.getDirectEntity() instanceof Projectile))
            return false;
        // A Jester's knives and the other mobs' shots pass by: only a player, or a trap nobody owns, cuts a string
        if (source.getDirectEntity() instanceof MarionetteKnife || source.getDirectEntity() instanceof Projectile && source.getEntity() instanceof Mob)
            return false;
        var puppet = puppet();
        if (puppet == null || puppet.isDormant())
            return false;
        puppet.cutString(index(), source.getEntity());
        return true;
    }

    /**
     * A sweeping blow cuts the nearest string it passes through, or none more if the blow itself landed on a string, and Sweeping Edge gives each other
     * string it crosses a chance to go too.
     */
    public static void sweep(Player player, Entity struck)
    {
        if (!(player.level() instanceof ServerLevel level))
            return;
        var eye = player.getEyePosition();
        var reach = struck.getBoundingBox().inflate(1.0, 0.25, 1.0);
        var crossed = new ArrayList<MarionetteString>();
        for (var string : level.getEntitiesOfClass(MarionetteString.class, reach.inflate(MarionetteBalance.STRING_LENGTH)))
        {
            var puppet = string.puppet();
            if (string == struck || puppet == null || puppet.isDormant() || puppet.isCut(string.index()))
                continue;
            var line = puppet.stringLine(string.index());
            if (MarionetteRig.crosses(line, reach) && closest(line, eye).distanceToSqr(eye) < 9)
                crossed.add(string);
        }
        crossed.sort(Comparator.comparingDouble(string -> closest(string.puppet().stringLine(string.index()), eye).distanceToSqr(eye)));

        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        int sweepingEdge = EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.SWEEPING_EDGE), player.getMainHandItem());
        for (var string : MarionetteRig.sweepCuts(crossed, struck instanceof MarionetteString, sweepingEdge, level.getRandom()::nextDouble))
        {
            var puppet = string.puppet();
            if (puppet != null && !puppet.isCut(string.index()))
                puppet.cutString(string.index(), player);
        }
    }

    private static Vec3 closest(MarionetteRig.StringLine line, Vec3 point)
    {
        var along = line.top().subtract(line.bottom());
        double lengthSqr = along.lengthSqr();
        if (lengthSqr < 1.0E-6)
            return line.bottom();
        double t = Math.clamp(point.subtract(line.bottom()).dot(along) / lengthSqr, 0, 1);
        return line.bottom().add(along.scale(t));
    }

    @Override
    public boolean isPickable()
    {
        var puppet = puppet();
        return puppet != null && !puppet.isDormant() && !puppet.isDeadOrDying() && !puppet.isCut(index());
    }

    @Override
    public boolean isAttackable()
    {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity)
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion)
    {
        return true;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_PUPPET, -1);
        builder.define(DATA_INDEX, 0);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
