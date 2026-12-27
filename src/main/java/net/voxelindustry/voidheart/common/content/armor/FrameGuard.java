package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;

/**
 * The worn frame's own protection: it takes a share of each blow once armour and enchantments have had it, before the socketed apparatus, and pays for it
 * from its charge by the point. It lasts until the frame goes limp, and lets through what the apparatus lets through.
 */
public final class FrameGuard
{
    private FrameGuard()
    {
    }

    /**
     * @return what is left for the socketed apparatus
     */
    public static float absorb(Player player, DamageSource source, float damage)
    {
        if (!(player instanceof ServerPlayer server) || damage <= 0 || source.is(ShieldingApparatus.BYPASSES))
            return damage;
        var worn = ArmorWear.worn(server);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN)
            return damage;
        float taken = ArmorDrain.guardTaken(damage, ArmorWear.charge(server));
        ArmorWear.draw(server, ArmorDrain.guardCost(taken));
        return damage - taken;
    }
}
