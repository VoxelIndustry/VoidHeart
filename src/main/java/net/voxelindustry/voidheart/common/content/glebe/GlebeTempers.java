package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.mixin.LivingEntityLastHurtAccessor;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How a glebe treats what touches it, by its temper ({@link TemperTouch}), once a cell is past sprouting and more once it is ripe. Snaring slows, Thorned
 * pricks what moves, Soporific dulls, all sparing the planter's side as runes count allies: the planter, their covenant and the pets and creatures of
 * either. Nourishing mends that side alone. Hungry gnaws whatever stands in it and eats items left lying on it a while, which feeds it as a death would a Carrion strain, and the drops of a creature dying on it at once. A ripe Spores
 * cell now and then puffs its temper over the creatures round it.
 */
public final class GlebeTempers
{
    /** The harm of thorns and hunger, naming no player. */
    static final ResourceKey<DamageType> TOUCH = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "glebe_touch"));

    /** How little a creature moves in a tick to be standing still. */
    private static final double STILL = 0.003;

    /** When thorns and hunger next take from a creature, by game time, and how much of it was gnawed since that last fed a glebe. Never saved. */
    private static final class Worn
    {
        private long  nextPrick;
        private long  nextGnaw;
        private float gnawed;
    }

    private static final AttachmentType<Worn> WORN = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "glebe_worn"));

    private GlebeTempers()
    {
    }

    /** Something stands in or on a cell. */
    static void touch(ServerLevel level, BlockPos pos, Entity entity)
    {
        var glebe = GlebeState.get(level);
        var cell = glebe.glebe().cell(pos.asLong());
        if (cell == null)
            return;
        wear(level, glebe, pos, entity);
        if (cell.stage() == Glebe.Stage.SPROUT)
            return;
        var planting = glebe.glebe().planting(cell.planting());
        if (planting == null)
            return;
        var temper = planting.genome().expressed(Locus.TEMPER);
        if (temper == Allele.INERT)
            return;
        var owner = glebe.ownerOf(planting.lineage());
        if (entity instanceof ItemEntity item)
        {
            if (temper == Allele.HUNGRY && item.getAge() >= GlebeBalance.HUNGRY_ITEM_AGE && !item.isRemoved())
            {
                item.discard();
                level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.6F, 0.7F);
                glebe.died(level, pos);
            }
            return;
        }
        if (entity instanceof LivingEntity living)
        {
            var touch = new TemperTouch(temper, cell.stage() == Glebe.Stage.RIPE, TerrainFire.shrugsOff(living));
            lay(level, owner, touch, living);
            hurt(level, owner, touch, living, pos);
            brought(level, owner, touch, living, TemperContact.Source.CELL);
        }
    }

    /**
     * What passes over a cell marks it: a creature walking there, no player, so tending a glebe never shapes it, and anything left lying a while.
     */
    private static void wear(ServerLevel level, GlebeState glebe, BlockPos pos, Entity entity)
    {
        if (entity instanceof ItemEntity item)
        {
            if (item.getAge() >= GlebeBalance.LITTER_AGE)
                glebe.mark(level, pos, Pressure.LITTER, 1);
        }
        else if (entity instanceof LivingEntity living && !(living instanceof Player) && moves(living))
            glebe.mark(level, pos, Pressure.TREAD, 1);
    }

    /** Has an addon's temper do what it does to a creature, the planter's side or a foe it may harm; nothing for the mod's own. */
    public static void brought(ServerLevel level, @Nullable UUID owner, TemperTouch touch, LivingEntity living, TemperContact.Source source)
    {
        var gene = touch.temper().brought();
        if (gene == null || untouchable(living))
            return;
        boolean ally = owner != null && RuneAllies.allied(level, owner, living);
        if (ally || harms(level, owner, living))
            gene.effect().touch(new TemperContact(level, living, ally, touch.ripe(), touch.boss(), 1, source));
    }

    /** What already lay round a creature over a Hungry cell as it was about to die, so only what it drops is eaten. */
    private static final Map<LivingEntity, Set<UUID>> LYING = new WeakHashMap<>();

    /** Notes what lies round a creature about to die over a Hungry cell, before its drops fall. */
    static void beforeDeath(ServerLevel level, LivingEntity entity)
    {
        if (entity instanceof Player || hungryUnder(GlebeState.get(level), entity.blockPosition()) == null)
            return;
        var lying = new HashSet<UUID>();
        for (var item : level.getEntitiesOfClass(ItemEntity.class, corpseBox(entity), item -> !item.isRemoved()))
            lying.add(item.getUUID());
        LYING.put(entity, lying);
    }

    /**
     * A creature died over a Hungry cell past sprouting, in it or on it, or over a root under it: the cell eats what it dropped at once and comes on a
     * stage. Players' deaths are never eaten, nor anything that lay there before it died.
     */
    static void eatCorpse(ServerLevel level, LivingEntity entity)
    {
        var lying = LYING.remove(entity);
        if (lying == null)
            return;
        var state = GlebeState.get(level);
        var at = hungryUnder(state, entity.blockPosition());
        if (at == null)
            return;
        var drops = level.getEntitiesOfClass(ItemEntity.class, corpseBox(entity),
                item -> !item.isRemoved() && item.getAge() <= GlebeBalance.CORPSE_DROP_AGE && !lying.contains(item.getUUID()));
        if (drops.isEmpty())
            return;
        drops.forEach(Entity::discard);
        level.playSound(null, at, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.9F, 0.5F);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0);
        state.quicken(level, at);
    }

    private static AABB corpseBox(LivingEntity entity)
    {
        return entity.getBoundingBox().inflate(1);
    }

    /** The Hungry cell past sprouting at a creature's feet or under them, or null. */
    private static @Nullable BlockPos hungryUnder(GlebeState state, BlockPos feet)
    {
        for (var pos : new BlockPos[] { feet, feet.below() })
        {
            var cell = state.glebe().cell(pos.asLong());
            if (cell == null || cell.stage() == Glebe.Stage.SPROUT)
                continue;
            var planting = state.glebe().planting(cell.planting());
            if (planting != null && planting.genome().expressed(Locus.TEMPER) == Allele.HUNGRY)
                return pos;
        }
        return null;
    }

    /** Lays a temper's touch on a creature, all but its thorns and teeth, sparing or mending the planter's side. */
    public static void lay(ServerLevel level, @Nullable UUID owner, TemperTouch touch, LivingEntity living)
    {
        if (touch.mends())
        {
            if (owner != null && !untouchable(living) && RuneAllies.allied(level, owner, living))
                renew(living, new MobEffectInstance(MobEffects.REGENERATION, GlebeBalance.TEMPER_TICKS, 0));
            return;
        }
        if (!harms(level, owner, living))
            return;
        if (touch.slowness() > 0)
            renew(living, new MobEffectInstance(MobEffects.SLOWNESS, GlebeBalance.TEMPER_TICKS, touch.slowness() - 1));
        if (touch.weakens())
            renew(living, new MobEffectInstance(MobEffects.WEAKNESS, GlebeBalance.TEMPER_TICKS, 0));
        if (touch.drowses() && living instanceof Mob)
            renew(living, new MobEffectInstance(VoidHeartEffects.DROWSY, GlebeBalance.TEMPER_TICKS, 0));
        if (touch.starves())
            renew(living, new MobEffectInstance(MobEffects.HUNGER, GlebeBalance.TEMPER_TICKS, 0));
    }

    /**
     * Whether a harsh temper touches a creature: anything but its planter's side, beasts included, and players only where they may be harmed. What nobody
     * planted touches everyone.
     */
    public static boolean harms(ServerLevel level, @Nullable UUID owner, LivingEntity living)
    {
        if (untouchable(living))
            return false;
        if (owner == null)
            return true;
        return !RuneAllies.allied(level, owner, living) && (!(living instanceof Player player) || RuneAllies.mayHarm(level, owner, player));
    }

    private static boolean untouchable(LivingEntity living)
    {
        return living instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    /** Dulls a mob's sight a while, as a ripe Soporific cell does. */
    static void drowse(Mob mob)
    {
        renew(mob, new MobEffectInstance(VoidHeartEffects.DROWSY, GlebeBalance.TEMPER_TICKS, 0));
    }

    /** Pricks a foe moving through thorns and gnaws one standing on hunger, each at its own pace however many cells touch it. */
    public static void hurt(ServerLevel level, @Nullable UUID owner, TemperTouch touch, LivingEntity living, BlockPos pos)
    {
        float prick = touch.prick();
        float gnaw = touch.gnaw();
        if (prick <= 0 && gnaw <= 0)
            return;
        long now = level.getGameTime();
        var worn = living.getAttachedOrCreate(WORN, Worn::new);
        if (prick > 0 && now >= worn.nextPrick && moves(living) && harms(level, owner, living))
        {
            worn.nextPrick = now + GlebeBalance.PRICK_EVERY;
            take(level, living, prick);
        }
        if (gnaw > 0 && now >= worn.nextGnaw && harms(level, owner, living))
        {
            worn.nextGnaw = now + GlebeBalance.GNAW_EVERY;
            if (!take(level, living, gnaw))
                return;
            worn.gnawed += gnaw;
            if (worn.gnawed < GlebeBalance.GNAW_FEEDS)
                return;
            worn.gnawed -= GlebeBalance.GNAW_FEEDS;
            GlebeState.get(level).died(level, pos);
            level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.6F, 0.7F);
        }
    }

    /** Whether it moved this tick, a player by what their client last sent, as a sweet berry bush asks. */
    private static boolean moves(LivingEntity living)
    {
        var moved = living.isClientAuthoritative() ? living.getKnownMovement() : living.oldPosition().subtract(living.position());
        return moved.lengthSqr() >= STILL * STILL;
    }

    /** Hurts a creature and leaves its grace against other blows as it was, so a glebe never blunts its planter's sword. */
    public static boolean take(ServerLevel level, LivingEntity living, float harm)
    {
        var last = (LivingEntityLastHurtAccessor) living;
        int grace = living.damageCooldownTime;
        float worst = last.voidheart$getLastHurt();
        living.damageCooldownTime = 0;
        boolean hurt = living.hurtServer(level, level.damageSources().source(TOUCH), harm);
        living.damageCooldownTime = grace;
        last.voidheart$setLastHurt(worst);
        return hurt;
    }

    /** Puffs the ripe Spores cells of a planting, each by chance, over whatever stands round it. */
    static void puff(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting, GlebeGround ground)
    {
        if (planting == null || planting.genome().expressed(Locus.YIELD) != Allele.SPORES)
            return;
        var temper = planting.genome().expressed(Locus.TEMPER);
        var owner = state.ownerOf(planting.lineage());
        var random = level.getRandom();
        double odds = GlebeBalance.SPORE_PUFF_ODDS * state.glebe().turns(planting, ground);
        for (long position : planting.cells())
        {
            var cell = state.glebe().cell(position);
            if (cell == null || cell.stage() != Glebe.Stage.RIPE || random.nextDouble() >= odds)
                continue;
            var pos = BlockPos.of(position);
            if (!level.isLoaded(pos))
                continue;
            // The cloud takes its temper's colour, with a few of the spores drifting on
            level.sendParticles(new DustParticleOptions(StrainSketch.temperColour(temper), 1.6F), pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 30,
                    GlebeBalance.SPORE_CLOUD * 0.4, 0.5, GlebeBalance.SPORE_CLOUD * 0.4, 0.01);
            level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10, 1, 0.6, 1, 0.02);
            level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.BLOCKS, 0.4F, 1.4F);
            if (temper == Allele.INERT)
                continue;
            for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(GlebeBalance.SPORE_CLOUD)))
            {
                var touch = TemperTouch.grown(temper, TerrainFire.shrugsOff(living));
                lay(level, owner, touch, living);
                hurt(level, owner, touch, living, pos);
                brought(level, owner, touch, living, TemperContact.Source.SPORES);
            }
        }
    }

    private static void renew(LivingEntity living, MobEffectInstance effect)
    {
        var held = living.getEffect(effect.getEffect());
        if (held == null || held.getDuration() < GlebeBalance.TEMPER_TICKS / 2 || held.getAmplifier() < effect.getAmplifier())
            living.addEffect(effect);
    }
}
