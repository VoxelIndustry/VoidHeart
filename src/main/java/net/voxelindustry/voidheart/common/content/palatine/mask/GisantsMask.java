package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Gisant's Mask, of the keepers that lie two and two. A blow by hand on a foe stands its wearer's {@link SteelReflection} across it from them, and every
 * third blow it strikes with them ({@link MirrorStance}), at the foe and at all else before it. The blow that fells a foe isn't counted, since nothing is
 * left for it to stand across.
 */
public final class GisantsMask
{
    private static final class Pair
    {
        private @Nullable SteelReflection reflection;
        private int blows;
        /** The foe the last blow counted fell on, and when. */
        private int foe;
        private long countedAt = -1;
    }

    private static final Map<UUID, Pair> PAIRS = new HashMap<>();
    /** Set while a reflection strikes, so its blow isn't answered itself. */
    private static boolean answering;

    private GisantsMask()
    {
    }

    static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(GisantsMask::onHurt);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PAIRS.clear());
    }

    private static void onHurt(LivingEntity foe, DamageSource source, float baseDamage, float damageTaken, boolean blocked)
    {
        if (answering || blocked || damageTaken <= 0 || !KeeperMasks.byHand(source, foe) || !(source.getEntity() instanceof ServerPlayer wearer)
                || !KeeperMasks.wears(wearer, KeeperMask.GISANT) || !KeeperMasks.mayStrike((ServerLevel) wearer.level(), wearer, foe, true))
            return;
        var pair = PAIRS.computeIfAbsent(wearer.getUUID(), id -> new Pair());
        long now = wearer.level().getGameTime();
        if (MirrorStance.passes(pair.foe == foe.getId(), now - pair.countedAt))
            return;
        pair.foe = foe.getId();
        pair.countedAt = now;
        if (pair.reflection == null || pair.reflection.isRemoved())
            pair.blows = 0;
        if (pair.reflection == null || !pair.reflection.faces(foe))
        {
            // It goes over to another foe, still counting
            if (pair.reflection != null && !pair.reflection.isRemoved())
                pair.reflection.sink();
            pair.reflection = SteelReflection.stand(wearer.level(), wearer, foe);
        }
        pair.reflection.struck(MirrorStance.strikes(++pair.blows) ? baseDamage : 0);
    }

    /** A reflection's blow lands as its wearer's, through the guard their own has just left a foe. */
    static void answer(ServerLevel level, ServerPlayer wearer, LivingEntity foe, float damage)
    {
        answering = true;
        try
        {
            foe.damageCooldownTime = 0;
            OilCoating.bladeless(() -> foe.hurtServer(level, level.damageSources().playerAttack(wearer), damage));
        }
        finally
        {
            answering = false;
        }
    }
}
