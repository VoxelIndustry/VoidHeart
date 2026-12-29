package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.mixin.MobMoveControlAccessor;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What hatches out of a {@link Nuncio}'s eggs and what gets up again near it: creatures half the size of their kind, moved for it in place of their own
 * goals. They leave nothing, last a minute at most, and crumble as it falls; one loaded again without it does as well. One that got up under a
 * {@link Blessing} is a player's instead.
 */
public final class NuncioBrood
{
    /** The harm of one's bite. */
    static final ResourceKey<DamageType> BITE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "nuncio_brood"));
    private static final Identifier HALVED = Identifier.fromNamespaceAndPath(MODID, "nuncio_brood");

    /** Its pace, as a movement speed, whatever its kind's own, how often it finds its way and looks round, in ticks, and how far it sees, in blocks. */
    private static final double HUNTS_AT = 0.27;
    private static final int    PATHS_EVERY = 8;
    static final int            LOOKS_EVERY = 10;
    private static final double SEES = 20;
    /** How near it bites, how often, in ticks, and how hard it leaps as it does. */
    private static final double BITES_AT = 1.2, LEAPS = 0.25;
    private static final int    BITES_EVERY = 25;
    /** From how near it runs straight at its foe once its way ends short of them, in blocks. */
    private static final double CLOSES_FROM = 4;
    /** How long it may be loaded with no Nuncio in sight, in ticks, and how unevenly they last. */
    private static final int    ALONE = 20, UNEVEN = 80;
    /** How far to either side the two that get up do, in blocks. */
    static final double APART = 0.45;

    /** What makes one kind's creatures look unlike each other. */
    private static final List<DataComponentType<?>> LOOKS = List.of(DataComponents.COW_VARIANT, DataComponents.PIG_VARIANT, DataComponents.CHICKEN_VARIANT, DataComponents.SHEEP_COLOR,
            DataComponents.FOX_VARIANT, DataComponents.RABBIT_VARIANT, DataComponents.HORSE_VARIANT, DataComponents.WOLF_VARIANT, DataComponents.CAT_VARIANT, DataComponents.LLAMA_VARIANT,
            DataComponents.MOOSHROOM_VARIANT, DataComponents.FROG_VARIANT, DataComponents.VILLAGER_VARIANT);
    /** What hatches out of an egg of a kind that couldn't walk. */
    private static final List<EntityType<? extends Mob>> INSTEAD = List.of(EntityTypes.COW, EntityTypes.SHEEP, EntityTypes.PIG);
    private static final Map<EntityType<?>, Boolean>     WALKS   = new HashMap<>();

    /** @param of whose it is, {@code born} when it hatched or got up, by game time, and {@code lent} whether that is a player */
    record Hatched(UUID of, long born, boolean lent)
    {
        private static final Codec<Hatched> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("of").forGetter(Hatched::of),
                Codec.LONG.fieldOf("born").forGetter(Hatched::born),
                Codec.BOOL.optionalFieldOf("lent", false).forGetter(Hatched::lent)
        ).apply(instance, Hatched::new));
        private static final StreamCodec<ByteBuf, Hatched> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Hatched::of,
                ByteBufCodecs.VAR_LONG, Hatched::born,
                ByteBufCodecs.BOOL, Hatched::lent,
                Hatched::new);
    }

    static final AttachmentType<Hatched> HATCHED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "nuncio_brood"),
            builder -> builder.persistent(Hatched.CODEC).syncWith(Hatched.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Whom one is after. Kept beside its target, which the kinds that go by a brain take from there and never from what they are told. */
    private static final AttachmentType<LivingEntity> AFTER = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "nuncio_brood_after"));

    private NuncioBrood()
    {
    }

    static void register()
    {
        Blessing.register();
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
        {
            if (!(entity instanceof Mob mob) || !holds(mob))
                return true;
            crumble(mob);
            return false;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity instanceof Mob mob && mob.level() instanceof ServerLevel level && !Blessing.getsUp(level, mob) && doubles(mob))
                getsUp(level, mob);
        });
    }

    public static boolean holds(Entity entity)
    {
        return entity.hasAttached(HATCHED);
    }

    /** Whether it is a Nuncio's own, after its foes, rather than one lent to a player. */
    static boolean hunts(Entity entity)
    {
        var hatched = entity.getAttached(HATCHED);
        return hatched != null && !hatched.lent();
    }

    /**
     * Whether a creature gets up as two when it dies near one: any of the world's own animals and monsters, a strain's or not, but nobody, nobody's, and
     * nothing with a name.
     */
    static boolean doubles(Mob mob)
    {
        return mob instanceof PathfinderMob && !holds(mob) && !mob.hasCustomName() && !(mob instanceof AbstractVillager) && !mob.isPassenger() && !mob.is(Sleepwalkers.UNCOURTED)
                && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(Identifier.DEFAULT_NAMESPACE)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null) && onFoot(mob);
    }

    /** Squid go by a walker's paths and yet only drift. */
    static boolean onFoot(Mob mob)
    {
        return mob.getNavigation().canNavigateGround() && !(mob instanceof AgeableWaterCreature);
    }

    private static void getsUp(ServerLevel level, Mob died)
    {
        var near = level.getEntitiesOfClass(Nuncio.class, died.getBoundingBox().inflate(NuncioRules.DOUBLES_WITHIN),
                nuncio -> nuncio.stands() && nuncio.distanceTo(died) <= NuncioRules.DOUBLES_WITHIN);
        near.stream().min(Comparator.comparingDouble(nuncio -> nuncio.distanceToSqr(died))).ifPresent(nuncio -> twins(level, nuncio, died));
    }

    /** Has two half its size get up where a creature fell, or one with room for no more. */
    private static void twins(ServerLevel level, Nuncio nuncio, Mob died)
    {
        int twins = Math.min(NuncioRules.TWINS, nuncio.room());
        for (int twin = 0; twin < twins; twin++)
        {
            var mob = twin(level, died, hatched(level, nuncio), twins == 1 ? 0 : twin == 0 ? 1 : -1);
            if (mob == null)
                return;
            nuncio.raises(mob, level.getGameTime() + NuncioRules.GETS_UP);
        }
        if (twins > 0)
            level.playSound(null, died.getX(), died.getY(), died.getZ(), VoidHeartSounds.NUNCIO_PARTS, SoundSource.HOSTILE, 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    /** One half the size of what died, looking as it did, to stand to that side of it, or null for a kind that is no creature. */
    static @Nullable Mob twin(ServerLevel level, Mob died, Hatched hatched, int side)
    {
        var mob = halved(level, died.getType(), NuncioRules.twin(died.getMaxHealth()), hatched);
        if (mob == null)
            return null;
        for (var look : LOOKS)
            copy(look, died, mob);
        stand(level, mob, died.position(), Blessing.aside(died.getYRot(), side), died.getYRot());
        return mob;
    }

    private static Hatched hatched(ServerLevel level, Nuncio nuncio)
    {
        return new Hatched(nuncio.getUUID(), level.getGameTime() - level.getRandom().nextInt(UNEVEN), false);
    }

    private static <T> void copy(DataComponentType<T> look, Mob from, Mob to)
    {
        T value = from.get(look);
        if (value != null)
            to.setComponent(look, value);
    }

    private static void stand(ServerLevel level, Mob mob, Vec3 at, Vec3 aside, float yaw)
    {
        mob.snapTo(at.add(aside), yaw, 0);
        if (!level.noCollision(mob))
            mob.snapTo(at, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** One of a kind at half its size, not in the world yet, or null for a kind that is none. */
    private static @Nullable Mob halved(ServerLevel level, EntityType<?> type, float health, Hatched hatched)
    {
        if (!(type.create(level, EntitySpawnReason.TRIGGERED) instanceof Mob mob))
            return null;
        var scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null)
            scale.addOrReplacePermanentModifier(new AttributeModifier(HALVED, NuncioRules.HALF - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        var most = mob.getAttribute(Attributes.MAX_HEALTH);
        if (most != null)
            most.setBaseValue(health);
        mob.setHealth(health);
        mob.refreshDimensions();
        mob.setAttached(HATCHED, hatched);
        return mob;
    }

    /** Has one of a kind hatch at a place. */
    static @Nullable Mob hatch(ServerLevel level, Nuncio nuncio, String kind, Vec3 at, float yaw)
    {
        var mob = halved(level, type(level, kind), NuncioRules.HATCHLING_HEALTH, hatched(level, nuncio));
        if (mob == null)
            return null;
        stand(level, mob, at, Vec3.ZERO, yaw);
        nuncio.raises(mob, level.getGameTime());
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.NUNCIO_HATCHES, SoundSource.HOSTILE, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.3F);
        shell(level, at.add(0, 0.25, 0), 10);
        return mob;
    }

    static void shell(ServerLevel level, Vec3 at, int many)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), at.x, at.y, at.z, many, 0.15, 0.15, 0.15, 0.03);
    }

    private static EntityType<?> type(Level level, String kind)
    {
        var id = Identifier.tryParse(kind);
        var type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        return type != null && walks(level, type) ? type : INSTEAD.get(Math.floorMod(kind.hashCode(), INSTEAD.size()));
    }

    /** Whether a kind can hunt on its own feet. */
    static boolean walks(Level level, EntityType<?> type)
    {
        return WALKS.computeIfAbsent(type, any -> BuiltInRegistries.ENTITY_TYPE.getKey(any).getNamespace().equals(Identifier.DEFAULT_NAMESPACE)
                && any.create(level, EntitySpawnReason.TRIGGERED) instanceof PathfinderMob mob && onFoot(mob));
    }

    /** It is gone, and leaves nothing. */
    static void crumble(Mob mob)
    {
        if (mob.isRemoved() || !(mob.level() instanceof ServerLevel level))
            return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PALE_MOSS_BLOCK.defaultBlockState()), mob.getX(), mob.getY(0.5), mob.getZ(), 14, mob.getBbWidth() / 3,
                mob.getBbHeight() / 4, mob.getBbWidth() / 3, 0.03);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), VoidHeartSounds.NUNCIO_CRUMBLES, SoundSource.HOSTILE, 0.6F, 1.1F + level.getRandom().nextFloat() * 0.3F);
        mob.discard();
    }

    /** Whether it is one's, moved for it this tick in place of its own goals. */
    public static boolean walk(Mob mob)
    {
        var hatched = mob.getAttached(HATCHED);
        if (hatched == null || !(mob.level() instanceof ServerLevel level))
            return false;
        long age = level.getGameTime() - hatched.born();
        if (hatched.lent())
        {
            Blessing.walk(level, mob, hatched, age);
            return true;
        }
        var nuncio = level.getEntity(hatched.of()) instanceof Nuncio one && one.stands() ? one : null;
        if (age < 0 || age >= NuncioRules.LASTS + UNEVEN || nuncio == null && mob.tickCount > ALONE)
        {
            crumble(mob);
            return true;
        }
        mob.getSensing().tick();
        if ((mob.tickCount + mob.getId()) % LOOKS_EVERY == 0)
            after(mob, foe(level, mob, nuncio));
        var foe = after(mob);
        if (foe != null)
            hunt(level, mob, foe, NuncioRules.BITES);
        else
            mob.getNavigation().stop();
        steps(mob);
        return true;
    }

    static void after(Mob mob, @Nullable LivingEntity foe)
    {
        mob.setAttached(AFTER, foe);
        mob.setTarget(foe);
    }

    static @Nullable LivingEntity after(Mob mob)
    {
        var foe = mob.getAttached(AFTER);
        return foe != null && foe.isAlive() && foe.level() == mob.level() ? foe : null;
    }

    /** Moves it as it was bidden, in place of its own goals. */
    static void steps(Mob mob)
    {
        // Some kinds steer by what their own goals set, and stand still without them
        if (mob.getMoveControl().getClass() != MoveControl.class)
            ((MobMoveControlAccessor) mob).voidheart$moveControl(new MoveControl<>(mob));
        if (mob instanceof Rabbit && mob.onGround() && mob.getMoveControl().hasWanted())
            mob.getJumpControl().jump();
        if (mob.isInWater())
            mob.getJumpControl().jump();
        mob.getNavigation().tick();
        mob.getMoveControl().tick();
        mob.getLookControl().tick();
        mob.getJumpControl().tick();
    }

    /** The nearest its Nuncio would go for, or whoever that is after. */
    private static @Nullable LivingEntity foe(ServerLevel level, Mob mob, @Nullable Nuncio nuncio)
    {
        var its = nuncio == null ? null : nuncio.getTarget();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(mob.position(), mob.position()).inflate(SEES),
                        living -> living != mob && (living == its || Changelings.hunts(level, living)) && mob.canAttack(living)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    static void goTo(Mob mob, LivingEntity to)
    {
        if ((mob.tickCount + mob.getId()) % PATHS_EVERY == 0)
            mob.getNavigation().moveTo(to, pace(mob));
    }

    private static double pace(Mob mob)
    {
        return HUNTS_AT / Math.max(mob.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.01);
    }

    /** Runs at somebody and strikes them. True as a blow lands. */
    static boolean hunt(ServerLevel level, Mob mob, LivingEntity foe, float harm)
    {
        mob.getLookControl().setLookAt(foe, 30, 30);
        double away = Math.sqrt(mob.getBoundingBox().distanceToSqr(foe.getBoundingBox()));
        if (away > BITES_AT)
        {
            goTo(mob, foe);
            if (away < CLOSES_FROM && mob.getNavigation().isDone() && mob.hasLineOfSight(foe))
                mob.getMoveControl().setWantedPosition(foe.getX(), foe.getY(), foe.getZ(), pace(mob));
            return false;
        }
        mob.getNavigation().stop();
        if ((mob.tickCount + mob.getId()) % BITES_EVERY != 0 || !mob.hasLineOfSight(foe))
            return false;
        mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        if (mob.onGround())
            mob.setDeltaMovement(foe.position().subtract(mob.position()).multiply(1, 0, 1).normalize().scale(LEAPS).add(0, LEAPS, 0));
        return foe.hurtServer(level, bite(level, mob), harm);
    }

    private static DamageSource bite(ServerLevel level, Mob mob)
    {
        return level.damageSources().source(BITE, mob);
    }
}
