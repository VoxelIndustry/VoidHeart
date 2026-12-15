package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Tallyman's Ledger, carried in the relic slot ({@link PilgrimRelics}): it keeps count of its carrier's blows on one foe, a stroke over the foe's head
 * for each ({@link TallyMark}), and the fifth strikes again a moment later, as hard as it struck. Only blows struck by hand count, never a projectile's;
 * a blow on another foe, or a pause past the count's lapse, starts it over ({@link LedgerCount}).
 */
public final class TallymansLedger
{
    private static final int GLINT = 0x9CF6B5;
    private static final int MOTES = 10;

    /** Each carrier's count, by who they are, and the tick their last blow was counted. */
    private static final Map<UUID, TallyMark> COUNTS    = new HashMap<>();
    private static final Map<UUID, Long>      COUNTED_AT = new HashMap<>();
    /** Set while a count strikes again, so that blow isn't counted itself. */
    private static boolean striking;

    private TallymansLedger()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(TallymansLedger::onHurt);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            COUNTS.clear();
            COUNTED_AT.clear();
        });
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.TALLYMANS_LEDGER);
    }

    private static void onHurt(LivingEntity foe, DamageSource source, float baseDamage, float damageTaken, boolean blocked)
    {
        if (striking || blocked || damageTaken <= 0 || !(source.getEntity() instanceof ServerPlayer carrier) || source.getDirectEntity() != carrier
            || source.is(DamageTypes.THORNS) || foe == carrier || !carries(carrier))
            return;
        var level = (ServerLevel) carrier.level();
        long now = level.getGameTime();
        var mark = COUNTS.get(carrier.getUUID());
        boolean sameFoe = mark != null && mark.counts(carrier, foe);
        Long countedAt = COUNTED_AT.get(carrier.getUUID());
        if (countedAt != null && LedgerCount.passes(sameFoe, now - countedAt))
            return;
        int count = LedgerCount.next(sameFoe && !mark.closed() ? mark.strokes() : 0, sameFoe, sameFoe ? now - mark.lastBlow() : 0);
        if (count == 1)
        {
            if (mark != null && !mark.owesAgain())
                mark.discard();
            mark = TallyMark.ledger(level, carrier, foe);
            COUNTS.put(carrier.getUUID(), mark);
        }
        else
            mark.counted(count, now);
        COUNTED_AT.put(carrier.getUUID(), now);
        level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), VoidHeartSounds.TALLY_STROKE, SoundSource.PLAYERS, 0.8F, 1 + count * 0.1F);
        if (LedgerCount.strikesAgain(count))
            mark.close(now, baseDamage);
    }

    /** A count's fifth blow lands again, as hard, through the foe's brief guard after the first. */
    static void strikeAgain(ServerLevel level, Player carrier, LivingEntity foe, float damage)
    {
        striking = true;
        try
        {
            foe.damageCooldownTime = 0;
            OilCoating.bladeless(() -> foe.hurtServer(level, level.damageSources().playerAttack(carrier), damage));
        }
        finally
        {
            striking = false;
        }
        double y = foe.getY() + foe.getBbHeight() * 0.6;
        level.sendParticles(ParticleTypes.CRIT, foe.getX(), y, foe.getZ(), MOTES, foe.getBbWidth() * 0.4, foe.getBbHeight() * 0.25, foe.getBbWidth() * 0.4, 0.2);
        level.sendParticles(new DustParticleOptions(GLINT, 1), foe.getX(), y, foe.getZ(), MOTES, foe.getBbWidth() * 0.4, foe.getBbHeight() * 0.25,
                foe.getBbWidth() * 0.4, 0.02);
        level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), VoidHeartSounds.TALLYMANS_LEDGER_AGAIN, SoundSource.PLAYERS, 1, 0.8F);
    }
}
