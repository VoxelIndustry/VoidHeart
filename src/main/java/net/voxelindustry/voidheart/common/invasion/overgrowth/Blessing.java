package net.voxelindustry.voidheart.common.invasion.overgrowth;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.LitanyWorks;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Nuncio's Blessing as a player lays it: a creature that dies under it gets up as two half its size, which fight for whoever blessed it and then
 * crumble. They are moved as a {@link NuncioBrood} is, and stand with their lender wherever sides are asked about ({@link RuneAllies}).
 */
public final class Blessing
{
    /** @param by who laid it, and {@code from} and {@code until} when, by game time */
    public record Laid(UUID by, long from, long until)
    {
        static final StreamCodec<ByteBuf, Laid> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Laid::by,
                ByteBufCodecs.VAR_LONG, Laid::from,
                ByteBufCodecs.VAR_LONG, Laid::until,
                Laid::new);
    }

    /** Every client is told, to draw what hangs over it. */
    public static final AttachmentType<Laid> LAID = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "blessing"),
            builder -> builder.syncWith(Laid.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The void's own creatures that bear one, all of flesh or once so, going on foot and with nothing of a fight or a post hanging on them. */
    public static final TagKey<EntityType<?>> BEARS_TWINS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "bears_twins"));

    private Blessing()
    {
    }

    /** Loads the class, so what it attaches is registered with the rest at startup. */
    static void register()
    {
        // Before what it leaves is worked out, which a first blow that kills would otherwise be too late for
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
        {
            if (entity.level() instanceof ServerLevel level && source.getEntity() instanceof Mob mob)
                credits(level, mob, entity);
            return true;
        });
    }

    /** What one lent to somebody strikes is theirs, as what a wolf strikes is. */
    private static void credits(ServerLevel level, Mob mob, LivingEntity struck)
    {
        var hatched = mob.getAttached(NuncioBrood.HATCHED);
        var lender = hatched == null || !hatched.lent() ? null : near(level, hatched.of());
        if (lender != null)
            struck.setLastHurtByPlayer(lender, BlessingRules.GRUDGE);
    }

    /**
     * Whether a creature would get up again: whatever of the world's goes on foot and what the void's own tag names, but no boss, nobody, nobody's,
     * nothing with a name and nothing that got up already.
     */
    public static boolean bears(LivingEntity creature)
    {
        return creature instanceof PathfinderMob mob && mob.isAlive() && !NuncioBrood.holds(mob) && !mob.hasCustomName() && !(mob instanceof AbstractVillager)
                && !mob.is(Sleepwalkers.UNCOURTED) && !RuneAct.boss(mob) && !(mob instanceof Headed) && ours(mob)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerReference() != null) && NuncioBrood.onFoot(mob);
    }

    private static boolean ours(Mob mob)
    {
        return mob.is(BEARS_TWINS) || BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    public static void lay(ServerLevel level, Player by, LivingEntity on)
    {
        long now = level.getGameTime();
        on.setAttached(LAID, new Laid(by.getUUID(), now, now + BlessingRules.BLESSED));
    }

    /** Whose blessing something died under, still about to be stood by, or null. */
    private static @Nullable ServerPlayer lender(ServerLevel level, Mob died)
    {
        var laid = died.getAttached(LAID);
        return laid == null || level.getGameTime() > laid.until() ? null : near(level, laid.by());
    }

    private static @Nullable ServerPlayer near(ServerLevel level, UUID id)
    {
        return level.getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() ? player : null;
    }

    /** Has a creature get up as two if it died blessed. False if it wasn't. */
    static boolean getsUp(ServerLevel level, Mob died)
    {
        var lender = lender(level, died);
        if (lender == null)
            return false;
        var twins = new ArrayList<Mob>();
        for (int twin = 0; twin < NuncioRules.TWINS; twin++)
        {
            var mob = NuncioBrood.twin(level, died, new NuncioBrood.Hatched(lender.getUUID(), level.getGameTime(), true), twin == 0 ? 1 : -1);
            if (mob != null)
                twins.add(mob);
        }
        level.playSound(null, died.getX(), died.getY(), died.getZ(), VoidHeartSounds.NUNCIO_PARTS, SoundSource.PLAYERS, 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
        LitanyWorks.start(new Rising(level, twins, level.getGameTime() + NuncioRules.GETS_UP));
        return true;
    }

    /** Two on their way up, while what they get up out of still falls. */
    private record Rising(ServerLevel level, List<Mob> twins, long at) implements LitanyWorks.Work
    {
        @Override
        public boolean tick()
        {
            if (level.getGameTime() < at)
                return true;
            for (var mob : twins)
            {
                level.addFreshEntity(mob);
                NuncioBrood.shell(level, mob.position().add(0, 0.2, 0), 8);
            }
            return false;
        }
    }

    /** Moves one lent to somebody: at their foes, or after them. */
    static void walk(ServerLevel level, Mob mob, NuncioBrood.Hatched hatched, long age)
    {
        var lender = near(level, hatched.of());
        if (age < 0 || age >= BlessingRules.LASTS || lender == null)
        {
            NuncioBrood.crumble(mob);
            return;
        }
        mob.getSensing().tick();
        if ((mob.tickCount + mob.getId()) % NuncioBrood.LOOKS_EVERY == 0)
            NuncioBrood.after(mob, foe(level, mob, lender));
        var foe = NuncioBrood.after(mob);
        if (foe != null)
        {
            if (NuncioBrood.hunt(level, mob, foe, BlessingRules.blow(attack(mob))))
                credits(level, mob, foe);
        }
        else if (mob.distanceTo(lender) > BlessingRules.KEEPS_BY)
            NuncioBrood.goTo(mob, lender);
        else
            mob.getNavigation().stop();
        NuncioBrood.steps(mob);
    }

    private static double attack(Mob mob)
    {
        return mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? mob.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
    }

    private static @Nullable LivingEntity foe(ServerLevel level, Mob mob, ServerPlayer lender)
    {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(mob.position(), mob.position()).inflate(BlessingRules.SEES),
                        living -> living != mob && foe(level, living, lender) && mob.canAttack(living)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    static boolean foe(ServerLevel level, LivingEntity living, ServerPlayer lender)
    {
        if (!living.isAlive() || living.isInvulnerable() || living.isSpectator() || RuneAllies.allied(level, lender.getUUID(), living))
            return false;
        // Whom the overgrowth spares keeps its peace through them too
        boolean its = Changelings.asleep(living) && !lent(living) || living instanceof Nuncio || living instanceof Espalier || living instanceof Suitor;
        if (its && OvergrowthTruce.get(level).spares(lender.getUUID()))
            return false;
        boolean fought = living == lender.getLastHurtMob() && lender.tickCount - lender.getLastHurtMobTimestamp() < BlessingRules.GRUDGE
                || living == lender.getLastHurtByMob() && lender.tickCount - lender.getLastHurtByMobTimestamp() < BlessingRules.GRUDGE;
        if (living instanceof Player player)
            return fought && RuneAllies.mayHarm(level, lender.getUUID(), player);
        boolean hunting = living instanceof Mob hunter && hunter.getTarget() != null && RuneAllies.allied(level, lender.getUUID(), hunter.getTarget());
        return BlessingRules.foe(fought, hunting, living instanceof Enemy || its, living instanceof NeutralMob);
    }

    /** Whether a creature got up for a player, on either side. */
    public static boolean lent(Entity entity)
    {
        return lentTo(entity) != null;
    }

    /** Which player a creature got up for, or null. */
    public static @Nullable UUID lentTo(Entity entity)
    {
        var hatched = entity.getAttached(NuncioBrood.HATCHED);
        return hatched == null || !hatched.lent() ? null : hatched.of();
    }

    /** For how much longer one that got up for a player lasts, in ticks. */
    public static long left(Entity entity)
    {
        var hatched = entity.getAttached(NuncioBrood.HATCHED);
        return hatched == null ? 0 : hatched.born() + BlessingRules.LASTS - entity.level().getGameTime();
    }

    /** Where one of the two gets up, off where what they were fell. */
    static Vec3 aside(float yaw, int side)
    {
        return Vec3.directionFromRotation(0, yaw + 90).scale(NuncioBrood.APART * side);
    }
}
