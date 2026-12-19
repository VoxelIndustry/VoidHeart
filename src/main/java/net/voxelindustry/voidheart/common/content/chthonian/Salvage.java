package net.voxelindustry.voidheart.common.content.chthonian;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Salvaged Plating, torn from an Underway walker's wreck by a killer who knows what to make of it: now and then from a walker, always a few from a head unit.
 */
public final class Salvage
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "chthonian_armor");

    private Salvage()
    {
    }

    /** Called as a walker is wrecked. */
    public static void wrecked(ServerLevel level, LivingEntity unit, DamageSource source)
    {
        if (!level.getGameRules().get(GameRules.MOB_DROPS))
            return;
        var killer = killer(unit, source);
        if (killer == null || !Knowledge.hasCompleted(level.getServer(), killer, RESEARCH))
            return;
        int count = unit instanceof PartyBoss ? ChthonianBalance.HEAD_UNIT_SALVAGE : unit.getRandom().nextFloat() < ChthonianBalance.SALVAGE_CHANCE ? 1 : 0;
        if (count > 0)
            unit.spawnAtLocation(level, new ItemStack(ChthonianContent.SALVAGED_PLATING, count));
    }

    /** Whoever the kill counts for: the player who struck last, or the maker of the creature that did. */
    private static @Nullable UUID killer(LivingEntity unit, DamageSource source)
    {
        if (source.getEntity() instanceof Player player)
            return player.getUUID();
        if (source.getEntity() instanceof Abomination beast && beast.makerId() != null)
            return beast.makerId();
        var last = unit.getLastHurtByPlayer();
        return last == null ? null : last.getUUID();
    }
}
