package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.GRAFT;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.CUT;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.KNEELING;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.REGARDING;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.WALKING;

/**
 * Creatures a strain took and walks in their sleep. A host keeps everything it is, its goals and its trades only put aside while {@link ChangelingMind}
 * moves it, so that cutting the graft out gives it back whole. Beaten under a quarter of its health it kneels, and a sickle cuts it free; killed instead, it
 * is lost.
 */
public final class Changelings
{
    /** The harm of a Changeling's blow. */
    static final ResourceKey<DamageType> BLOW = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "changeling"));

    private static final Identifier HARDIER = Identifier.fromNamespaceAndPath(MODID, "changeling_graft");
    /** How often one looks whether its overgrowth's closing has come to it, in ticks. */
    private static final int    AUTUMN_EVERY = 10;
    private static final String STANDING_KEY = "voidheart.changeling.standing";
    private static final String BORNE_KEY    = "voidheart.changeling.borne";

    /** The kinds of creature a strain can take, those it can be drawn on. */
    static final Set<EntityType<?>> HOSTS = Set.of(EntityTypes.COW, EntityTypes.SHEEP, EntityTypes.PIG, EntityTypes.VILLAGER, EntityTypes.ZOMBIE);

    /** What it is about to do, never saved: loaded again, it looks round it afresh. */
    private static final AttachmentType<ChangelingMind> MIND = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "changeling_mind"));

    private Changelings()
    {
    }

    public static void register()
    {
        ChangelingGraft.register();
        GardenBuds.register();
        Sleepwalkers.register();
        Suitors.register();
        OvergrowthRewards.register();
        Espalier.register();
        NuncioBrood.register();
        GardenSigns.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !untouchable(entity, source));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) ->
        {
            if (entity instanceof Mob host && holds(host) && taken > 0)
                struck(host, source);
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
        {
            if (!(entity instanceof Mob host) || !holds(host))
                return true;
            struck(host, source);
            if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || host.getAttachedOrThrow(GRAFT).down())
                return true;
            // No blow kills one still standing, however hard, or a strong sword could never spare its host
            host.setHealth(host.getMaxHealth() * ChangelingRules.SPARED_AT);
            kneel(host);
            return false;
        });
    }

    /** Whether a strain holds this creature. */
    public static boolean holds(Entity entity)
    {
        var graft = entity.getAttached(GRAFT);
        return graft != null && graft.holds();
    }

    /** Whether the overgrowth has a creature hunt, whatever its kind does of its own: a strain's host or a Nuncio's own brood, never one lent to a player. */
    public static boolean hostile(Entity entity)
    {
        return holds(entity) || NuncioBrood.hunts(entity);
    }

    /** Whether a creature is asleep on its feet or in a pod, a strain's or a Suitor's, or of a Nuncio's brood, and so does nothing of its own. */
    public static boolean asleep(Entity entity)
    {
        return holds(entity) || Sleepwalkers.holds(entity) || NuncioBrood.holds(entity);
    }

    /** Whether a strain could take this creature: never a young one, a pet, or one it has already. */
    public static boolean takes(Mob mob)
    {
        return HOSTS.contains(mob.getType()) && mob.isAlive() && !mob.isBaby() && !mob.hasAttached(GRAFT)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }

    /** Roots a strain in a creature, putting whatever it was doing aside. */
    public static boolean graft(ServerLevel level, Mob host, Genome strain)
    {
        if (!takes(host))
            return false;
        settle(level, host);
        host.removeAttached(Dusted.DUSTED);
        host.setAttached(GRAFT, ChangelingGraft.rooted(strain, level.getRandom().nextInt(), level.getGameTime()));
        float share = host.getHealth() / host.getMaxHealth();
        var most = host.getAttribute(Attributes.MAX_HEALTH);
        if (most != null)
            most.addOrReplacePermanentModifier(new AttributeModifier(HARDIER, ChangelingRules.HARDIER - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        host.setHealth(host.getMaxHealth() * share);
        return true;
    }

    /** Puts whatever a creature was doing aside, for one about to be moved in its sleep. */
    static void settle(ServerLevel level, Mob host)
    {
        host.stopRiding();
        host.ejectPassengers();
        host.dropLeash();
        host.getNavigation().stop();
        host.setTarget(null);
        if (host instanceof Villager villager)
        {
            villager.setTradingPlayer(null);
            if (villager.isSleeping())
                villager.stopSleeping();
            villager.getBrain().stopAll(level, villager);
        }
        if (host instanceof Creeper creeper)
            creeper.setSwellDir(-1);
    }

    /** Whether the strain moves this creature this tick, in place of its own goals. */
    public static boolean walk(Mob host)
    {
        var graft = host.getAttached(GRAFT);
        if (graft == null || !(host.level() instanceof ServerLevel level))
            return false;
        if (graft.borne())
        {
            // Its tree does everything for it, and gone, leaves it a Changeling like any other
            if (host.getVehicle() instanceof Espalier)
                return true;
            turn(host, WALKING);
            graft = host.getAttachedOrThrow(GRAFT);
        }
        if (graft.holds() && host.tickCount % AUTUMN_EVERY == 0 && Autumns.frees(level, host, graft))
        {
            wake(host);
            graft = host.getAttachedOrThrow(GRAFT);
        }
        host.getSensing().tick();
        host.getAttachedOrCreate(MIND, ChangelingMind::new).tick(level, host, graft);
        host.getNavigation().tick();
        host.getMoveControl().tick();
        host.getLookControl().tick();
        host.getJumpControl().tick();
        return true;
    }

    static void turn(Mob host, ChangelingGraft.Mood mood)
    {
        var graft = host.getAttached(GRAFT);
        if (graft != null && graft.mood() != mood)
            host.setAttached(GRAFT, graft.turned(mood, host.level().getGameTime()));
    }

    /** Brings one to its knees, its stem slumped off the collar. */
    public static void kneel(Mob host)
    {
        var graft = host.getAttached(GRAFT);
        if (graft == null || !graft.holds() || graft.down())
            return;
        if (host.getVehicle() instanceof Espalier tree)
        {
            tree.droop(host);
            return;
        }
        turn(host, KNEELING);
        host.getNavigation().stop();
        host.setTarget(null);
        host.removeAttached(MIND);
        sound(host, VoidHeartSounds.CHANGELING_KNEEL);
    }

    /** Whether one has nobody to go for and nothing to do, so that it may be called to where an Espalier is to rise. */
    static boolean idles(Mob host)
    {
        var graft = host.getAttached(GRAFT);
        return graft != null && (graft.mood() == WALKING || graft.mood() == REGARDING) && !host.isPassenger() && !host.isVehicle() && host.isAlive()
                && (!host.hasAttached(MIND) || host.getAttachedOrThrow(MIND).idles());
    }

    /** Has an idle one walk to a place and wait there, or go about as it likes again for null. */
    static void bid(Mob host, @Nullable Vec3 to)
    {
        if (to != null || host.hasAttached(MIND))
            host.getAttachedOrCreate(MIND, ChangelingMind::new).bidden = to;
    }

    static void rise(Mob host)
    {
        host.setHealth(Math.max(host.getHealth(), host.getMaxHealth() * ChangelingRules.RISES_AT));
        turn(host, WALKING);
        sound(host, VoidHeartSounds.CHANGELING_ROUSE);
    }

    /** What a sickle does to one: on its knees, its graft comes off; standing, whoever holds the sickle is told why it doesn't. */
    public static InteractionResult sickle(Player player, Mob host, InteractionHand hand)
    {
        var graft = host.getAttached(GRAFT);
        if (graft == null || !graft.holds())
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer cutter))
            return InteractionResult.SUCCESS;
        if (!graft.down())
        {
            cutter.sendOverlayMessage(Component.translatable(graft.borne() ? BORNE_KEY : STANDING_KEY, host.getDisplayName()));
            return InteractionResult.FAIL;
        }
        cut(host);
        Milestone.CHANGELING_FREED.reach(cutter);
        OvergrowthTruce.get(cutter.level()).breaks(cutter);
        player.getItemInHand(hand).hurtAndBreak(1, player, hand.asEquipmentSlot());
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Cuts the graft off its host, which wakes with half its own health as the plant withers and falls. */
    public static void cut(Mob host)
    {
        boolean borne = host.getVehicle() instanceof Espalier;
        // One an Espalier bore was only ever struck through it
        free(host, borne ? 1 : ChangelingRules.WAKES_AT);
        sound(host, SoundEvents.SHEEP_SHEAR);
    }

    /** What holds it withers with the overgrowth it was of, and it wakes as whole as it was, or half so at the least. */
    static void wake(Mob host)
    {
        free(host, Math.max(ChangelingRules.WAKES_AT, host.getHealth() / host.getMaxHealth()));
    }

    private static void free(Mob host, float whole)
    {
        if (host.getVehicle() instanceof Espalier tree)
            tree.letDown(host);
        turn(host, CUT);
        host.removeAttached(MIND);
        host.setTarget(null);
        host.setLastHurtByMob(null);
        soften(host);
        host.setHealth(host.getMaxHealth() * whole);
        sound(host, VoidHeartSounds.CHANGELING_CUT);
    }

    /** The plant has fallen: nothing of it is left. */
    static void release(ServerLevel level, Mob host)
    {
        host.removeAttached(MIND);
        host.removeAttached(GRAFT);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), host.getX(), host.getY() + 0.2, host.getZ(), 14,
                0.5, 0.1, 0.5, 0.02);
    }

    private static void soften(Mob host)
    {
        var most = host.getAttribute(Attributes.MAX_HEALTH);
        if (most != null)
            most.removeModifier(HARDIER);
    }

    /** One just gone down is past being killed a moment, and one just cut past being hurt until the plant is off it. */
    private static boolean untouchable(LivingEntity entity, DamageSource source)
    {
        var graft = entity.getAttached(GRAFT);
        if (graft == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        long age = entity.level().getGameTime() - graft.since();
        // An arm swings its host through whatever is in the way
        return graft.mood() == CUT || graft.down() && age >= 0 && age < ChangelingRules.GRACE_TICKS
                || graft.borne() && (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypeTags.IS_FALL));
    }

    private static void struck(Mob host, DamageSource source)
    {
        if (source.getEntity() instanceof ServerPlayer player)
            OvergrowthTruce.get(player.level()).breaks(player);
        if (host.getAttachedOrThrow(GRAFT).down())
            return;
        if (source.getEntity() instanceof LivingEntity striker && striker != host && !holds(striker) && !(striker instanceof Espalier) && !(striker instanceof Nuncio) && (!NuncioBrood.holds(striker) || Blessing.lent(striker)))
        {
            if (host.getVehicle() instanceof Espalier tree)
                tree.struckBy(striker);
            else
                host.getAttachedOrCreate(MIND, ChangelingMind::new).struckBy(host, striker);
        }
        if (host.isAlive() && ChangelingRules.kneels(host.getHealth(), host.getMaxHealth()))
            kneel(host);
    }

    /** Has one go for a player who struck what it serves. */
    static void rouse(Mob host, Player player)
    {
        if (host.getVehicle() instanceof Espalier tree)
            tree.struckBy(player);
        else if (!host.getAttachedOrThrow(GRAFT).down() && host.getAttachedOrThrow(GRAFT).holds())
            host.getAttachedOrCreate(MIND, ChangelingMind::new).struckBy(host, player);
    }

    /** Whether it goes for a creature it was given no reason to: players it doesn't spare, and what fights at a player's side. */
    static boolean hunts(ServerLevel level, @Nullable LivingEntity living)
    {
        if (living == null || !living.isAlive() || living.isInvulnerable() || holds(living))
            return false;
        if (living instanceof Player player)
            return harms(level, player) && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL;
        return living instanceof OwnableEntity pet && pet.getOwnerReference() != null || Blessing.lent(living);
    }

    static boolean harms(ServerLevel level, Player player)
    {
        return !player.isCreative() && !player.isSpectator() && !OvergrowthTruce.get(level).spares(player.getUUID());
    }

    static void sound(Mob host, SoundEvent sound)
    {
        host.level().playSound(null, host.getX(), host.getY(), host.getZ(), sound, SoundSource.HOSTILE, 1, 0.9F + host.getRandom().nextFloat() * 0.2F);
    }
}
