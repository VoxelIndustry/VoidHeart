package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.secondheart.HeartRules;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A player who studied Impure Reincarnation and dies with no second heart to fire stands up out of one of their Medium or Large creatures nearby, which
 * bursts into flesh around them and is gone for good, those of the {@link Watch} aside. See {@link ReincarnationRules}.
 */
public final class ImpureReincarnation
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "impure_reincarnation");

    private ImpureReincarnation()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.ALLOW_DEATH.register(ImpureReincarnation::allowDeath);
    }

    private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount)
    {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator() || SecondHeart.verdict(player, source) != HeartRules.Verdict.DIE
            || source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)
            || !Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), RESEARCH))
            return true;
        var body = host(player);
        if (body == null)
            return true;
        reincarnate(player, body);
        return false;
    }

    /** The creature that would take this player's death now, if any. */
    public static Abomination host(ServerPlayer player)
    {
        var level = player.level();
        var candidates = new ArrayList<ReincarnationRules.Candidate<Abomination>>();
        for (var body : level.getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(ReincarnationRules.REACH), Abomination::isAlive))
            candidates.add(new ReincarnationRules.Candidate<>(body, body.design().size(), body.distanceTo(player), body.answersTo(player)
                    && !Watch.holds(level.getServer(), body.makerId(), body.getUUID())));
        return ReincarnationRules.pick(candidates).orElse(null);
    }

    private static void reincarnate(ServerPlayer player, Abomination body)
    {
        var level = (ServerLevel) player.level();
        // Halfway through a wall, it stands them up where it was to come out
        var exit = body.wraith().exit();
        var at = exit != null ? exit : body.position();
        double height = body.getBbHeight();

        player.stopRiding();
        body.ejectPassengers();
        burst(level, body, at, height);
        // Spent to save its player, it never grows back
        AbominationRoster.get(level.getServer()).witherSeed(body.getUUID());
        body.perish(level, AbominationDeaths.gaveItsBody(body.getDisplayName(), player.getDisplayName()));

        player.setDeltaMovement(Vec3.ZERO);
        // A creature lower than its player fits where they don't
        var spot = SecondHeart.safeSpot(player, level, at, null);
        player.connection.teleport(new PositionMoveRotation(spot, Vec3.ZERO, 0, 0), Relative.ROTATION);
        player.fallDistance = 0;
        player.setHealth(player.getMaxHealth() * ReincarnationRules.HEALTH_SHARE);
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, ReincarnationRules.GRACE_TICKS, 4));
        Milestone.IMPURE_REINCARNATION.reach(player);
    }

    /** The body coming apart round the player: its flesh and what it was built of, thrown out from its middle. */
    private static void burst(ServerLevel level, Abomination body, Vec3 at, double height)
    {
        double width = body.getBbWidth();
        double y = at.y + height * 0.5;
        var flesh = new BlockParticleOption(ParticleTypes.BLOCK, AbominationContent.KNITTED_FLESH_BLOCK.defaultBlockState());
        level.sendParticles(flesh, at.x, y, at.z, 90, width * 0.4, height * 0.35, width * 0.4, 0.35);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, frame(body)), at.x, y, at.z, 30, width * 0.4, height * 0.35, width * 0.4, 0.3);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.x, y, at.z, 12, width * 0.3, height * 0.3, width * 0.3, 0.2);
        level.playSound(null, at.x, y, at.z, SoundEvents.SLIME_DEATH, SoundSource.PLAYERS, 1.5F, 0.5F);
        level.playSound(null, at.x, y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.2F, 0.6F);
    }

    private static BlockState frame(Abomination body)
    {
        return switch (body.design().form().kind())
        {
            case null -> body.design().form().behaviour().burst();
            case FLESH -> Blocks.NETHER_WART_BLOCK.defaultBlockState();
            case EARTH -> AbominationContent.KNEADED_EARTH_BLOCK.defaultBlockState();
            case METAL -> Blocks.IRON_BLOCK.defaultBlockState();
            case WRAITH -> Blocks.WOOL.black().defaultBlockState();
        };
    }
}
