package net.voxelindustry.voidheart.common.content.body.bearing;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.Hunts;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What The Bearing does: lesser monsters that see its bearer come near go down on their knees and hunt nobody while they stay there, and each lights one of the
 * splinters behind their head. A blow on one has all that saw it up and after them for a minute.
 */
public final class Bearing
{
    public static final double REACH = 12;
    public static final int    GRUDGE_TICKS = 1200;

    private static final double LETS_GO = 14, SAW = 16;
    private static final int    LOOKS_EVERY = 4;
    private static final int    BRIEF = 80, GREETS_AGAIN = 1200, STARTLED = 200;
    private static final float  TURNS = 12, SHUFFLES = 3, SHUFFLES_PAST = 25;
    /** How fast something may be rising or falling and still go down where it is. */
    private static final double STEADY = 0.1;
    private static final int    RISES_WITHIN = 8;

    public static final AttachmentType<Kneel> KNEEL = AttachmentRegistry.create(id("kneel"),
            builder -> builder.syncWith(Kneel.STREAM_CODEC, AttachmentSyncPredicate.all()));
    /** The splinters lit behind a bearer's head, a bit each. */
    public static final AttachmentType<Integer> LIT = AttachmentRegistry.create(id("splinters_lit"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    private static final AttachmentType<Homage>    HOMAGE    = AttachmentRegistry.create(id("homage"));
    private static final AttachmentType<Grudge>    GRUDGE    = AttachmentRegistry.create(id("grudge"));
    private static final AttachmentType<Long>      GREETED   = AttachmentRegistry.create(id("greeted"));
    private static final AttachmentType<Splinters> SPLINTERS = AttachmentRegistry.create(id("splinters"));

    private Bearing()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Bearing::tick));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer player && source.getDirectEntity() instanceof Mob mob && spares(mob, player)));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, dealt, blocked) -> struck(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(Bearing::struck);
    }

    public static boolean isKneeling(Mob mob)
    {
        var kneel = mob.getAttached(KNEEL);
        return kneel != null && !kneel.rising();
    }

    private static boolean isSeen(ServerPlayer player)
    {
        return Body.bears(player, BodyExtension.BEARING) && player.isAlive() && !player.isSpectator() && !player.isInvisible();
    }

    private static void tick(ServerPlayer player)
    {
        if ((player.tickCount + player.getId()) % LOOKS_EVERY != 0)
            return;
        var kneeling = isSeen(player) ? receive(player) : List.<Integer>of();
        if (kneeling.isEmpty() && !player.hasAttached(LIT))
            return;
        int lit = player.getAttachedOrCreate(SPLINTERS, Splinters::new).light(kneeling);
        if (lit == 0)
            player.removeAttached(LIT);
        else if (lit != player.getAttachedOrElse(LIT, 0))
            player.setAttached(LIT, lit);
    }

    /** Has whatever sees them come near kneel, and tells who is down before them. */
    private static List<Integer> receive(ServerPlayer player)
    {
        var level = player.level();
        long now = level.getGameTime();
        return level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LETS_GO), mob -> kneels(level, mob, player, now))
                .stream().map(Mob::getId).sorted().toList();
    }

    private static boolean kneels(ServerLevel level, Mob mob, ServerPlayer player, long now)
    {
        var homage = mob.getAttached(HOMAGE);
        if (homage != null)
        {
            if (!homage.to(player.getUUID()))
                return false;
            if (mob.distanceToSqr(player) <= LETS_GO * LETS_GO && mob.hasLineOfSight(player))
                mob.setAttached(HOMAGE, homage.seeing(now));
            return true;
        }
        var manner = Manner.of(mob);
        if (manner == Manner.NEVER || mob.distanceToSqr(player) > REACH * REACH || !mob.hasLineOfSight(player) || !mayKneel(level, mob, player, now))
            return false;
        if (manner == Manner.BRIEFLY)
        {
            long greeted = mob.getAttachedOrElse(GREETED, now - GREETS_AGAIN);
            mob.setAttached(GREETED, now);
            if (now - greeted < GREETS_AGAIN)
                return false;
        }
        goDown(level, mob, player, now, manner == Manner.BRIEFLY ? now + BRIEF : Long.MAX_VALUE);
        return true;
    }

    private static boolean mayKneel(ServerLevel level, Mob mob, Player player, long now)
    {
        if (!mob.isAlive() || mob.isNoAi() || mob.isSleeping() || mob.hasAttached(KNEEL) || Changelings.asleep(mob))
            return false;
        var grudge = mob.getAttached(GRUDGE);
        if (grudge != null && grudge.holds(now))
            return false;
        // What would drown on its knees swims on, and what is in the air comes down first
        if (mob.isInWater() && !mob.canBreatheUnderwater() || !mob.onGround() && Math.abs(mob.getDeltaMovement().y) > STEADY)
            return false;
        return !isBusy(mob) && !RuneAllies.allied(level, player.getUUID(), mob);
    }

    private static boolean isBusy(Mob mob)
    {
        return mob instanceof AbstractVillager villager && villager.isTrading() || mob instanceof Creeper creeper && creeper.isIgnited();
    }

    @SuppressWarnings("unchecked")
    private static void goDown(ServerLevel level, Mob mob, ServerPlayer player, long now, long until)
    {
        mob.setAttached(HOMAGE, new Homage(player.getUUID(), now, until));
        // Not all at once, as no crowd does
        mob.setAttached(KNEEL, Kneel.down(now + Math.floorMod(mob.getId() * 7, LOOKS_EVERY * 2)));
        mob.getNavigation().stop();
        ((Brain<LivingEntity>) mob.getBrain()).stopAll(level, mob);
        Hunts.drop(mob);
        mob.stopUsingItem();
        mob.setAggressive(false);
        if (mob instanceof Creeper creeper)
            creeper.setSwellDir(-1);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), VoidHeartSounds.BEARING_KNEELS, mob.getSoundSource(), 0.5F,
                0.85F + mob.getRandom().nextFloat() * 0.3F);
    }

    private static void getUp(Mob mob, long now)
    {
        var kneel = mob.getAttached(KNEEL);
        if (kneel != null)
            mob.setAttached(KNEEL, kneel.up(now));
        mob.removeAttached(HOMAGE);
    }

    /** Whether a creature is down or getting up, and so does nothing of its own this tick. */
    public static boolean holds(Mob mob, GoalSelector goals, GoalSelector targets)
    {
        var kneel = mob.getAttached(KNEEL);
        if (kneel == null || !(mob.level() instanceof ServerLevel level))
            return false;
        long now = level.getGameTime();
        if (kneel.over(now))
        {
            mob.removeAttached(KNEEL);
            return false;
        }
        if (!kneel.rising())
        {
            goals.getAvailableGoals().forEach(WrappedGoal::stop);
            targets.getAvailableGoals().forEach(WrappedGoal::stop);
            var homage = mob.getAttached(HOMAGE);
            var lord = homage != null && homage.lasts(now) && !isBusy(mob) ? level.getPlayerByUUID(homage.lord()) : null;
            if (lord == null)
                getUp(mob, now);
            else
                face(mob, lord, now < kneel.since() + Kneel.BOWS);
        }
        mob.setXxa(0);
        mob.setYya(0);
        mob.setZza(0);
        mob.setSpeed(0);
        mob.setJumping(false);
        return true;
    }

    private static void face(Mob mob, LivingEntity lord, boolean goingDown)
    {
        float toward = (float) Math.toDegrees(Mth.atan2(lord.getZ() - mob.getZ(), lord.getX() - mob.getX())) - 90;
        float off = Math.abs(Mth.wrapDegrees(toward - mob.getYRot()));
        if (!goingDown && off < SHUFFLES_PAST)
            return;
        float yaw = Mth.approachDegrees(mob.getYRot(), toward, goingDown ? TURNS : SHUFFLES);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setXRot(0);
    }

    /** Whether a creature leaves this player be, down before them or about to be. */
    public static boolean spares(Mob mob, LivingEntity hunted)
    {
        if (!(hunted instanceof ServerPlayer player) || !isSeen(player) || !Manner.fights(mob))
            return false;
        var grudge = mob.getAttached(GRUDGE);
        if (grudge != null && grudge.holds(player.getUUID(), player.level().getGameTime()))
            return false;
        var homage = mob.getAttached(HOMAGE);
        return homage != null && homage.to(player.getUUID())
                || mob.distanceToSqr(player) <= REACH * REACH && mob.getSensing().hasLineOfSight(player);
    }

    private static void struck(LivingEntity victim, DamageSource source)
    {
        if (!(victim instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity striker))
            return;
        long now = level.getGameTime();
        if (striker instanceof ServerPlayer player && isSeen(player))
        {
            if (Manner.fights(mob))
                rouse(level, mob, player, now);
        }
        else if (mob.hasAttached(HOMAGE))
        {
            mob.setAttached(GRUDGE, new Grudge(null, now + STARTLED));
            getUp(mob, now);
        }
    }

    /** All that saw the blow are on their feet and after whoever struck it. */
    private static void rouse(ServerLevel level, Mob victim, ServerPlayer player, long now)
    {
        Set<Mob> saw = new HashSet<>();
        for (var near : List.of(victim, player))
            saw.addAll(level.getEntitiesOfClass(Mob.class, near.getBoundingBox().inflate(SAW), mob ->
                    Manner.fights(mob) && (mob == victim || mob.hasLineOfSight(victim) || mob.hasLineOfSight(player))));
        boolean rose = false;
        for (var mob : saw)
        {
            mob.setAttached(GRUDGE, new Grudge(player.getUUID(), now + GRUDGE_TICKS));
            if (isKneeling(mob))
            {
                getUp(mob, mob == victim ? now : now + 1 + mob.getRandom().nextInt(RISES_WITHIN));
                rose = true;
            }
            if (mob.isAlive() && player.canBeSeenAsEnemy())
                Hunts.turn(mob, player);
        }
        if (!rose)
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".bearing.roused"));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.BEARING_ROUSED, SoundSource.PLAYERS, 1, 1);
    }

    /** Has every grudge near a player forgotten, for review. */
    public static void forgive(ServerPlayer player)
    {
        for (var mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SAW * 2)))
        {
            mob.removeAttached(GRUDGE);
            mob.removeAttached(GREETED);
        }
    }
}
