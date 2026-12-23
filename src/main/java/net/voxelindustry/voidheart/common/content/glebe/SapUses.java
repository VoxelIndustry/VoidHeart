package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import net.voxelindustry.voidheart.common.content.sin.appetite.RubbedSap;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

/**
 * What sap does as it is, by its temper. Hungry sap rubbed on a Ravenous tool is eaten before its wielder's hunger, and Nourishing sap mends a creature
 * that mends by itself, poured on it or into its jar. In an inventory either is used on the other, as an oil is on a blade.
 */
public final class SapUses
{
    private SapUses()
    {
    }

    public static boolean nourishes(ItemStack stack)
    {
        return stack.is(GlebeContent.GLEBE_SAP) && stack.get(GlebeContent.SAP_TEMPER) == SapTemper.NOURISHING;
    }

    /** Whether sap does a body of this design any good: whatever mends by itself, so flesh and earth, never metal. */
    public static boolean feeds(AbominationDesign design)
    {
        return AbominationStats.of(design).regen() > 0;
    }

    /** The health a bottle leaves a body with. */
    public static float mended(float health, float most)
    {
        return Math.min(most, health + most * GlebeBalance.SAP_MEND);
    }

    /**
     * Uses sap on another item in an inventory.
     *
     * @return whether that item is one it is used on, used up or not
     */
    static boolean use(ItemStack sap, ItemStack on, Player player)
    {
        var temper = sap.get(GlebeContent.SAP_TEMPER);
        if (temper == SapTemper.HUNGRY && RavenousBite.bites(on))
        {
            // One as thick with it as it gets keeps the bottle
            if (Appetites.sapOn(on).left() >= RubbedSap.fresh().left())
                return true;
            on.set(VoidHeartDataComponents.RUBBED_SAP, RubbedSap.fresh());
            player.playSound(SoundEvents.HONEYCOMB_WAX_ON, 0.8F, 0.6F + player.level().getRandom().nextFloat() * 0.2F);
            useUp(sap, player);
            return true;
        }
        var jarred = temper == SapTemper.NOURISHING ? GlassJarItem.jarred(on) : null;
        if (jarred == null || jarred.saved().isEmpty() || !feeds(jarred.design()))
            return false;
        // Nothing to mend keeps its sap
        if (jarred.health() < jarred.mostHealth())
        {
            on.set(VoidHeartDataComponents.JARRED, jarred.atHealth(mended(jarred.health(), jarred.mostHealth())));
            player.playSound(SoundEvents.BOTTLE_EMPTY, 0.8F, 0.7F + player.level().getRandom().nextFloat() * 0.2F);
            useUp(sap, player);
        }
        return true;
    }

    /** Takes a bottle of sap, giving the empty one back. The client leaves that to the server. */
    public static void useUp(ItemStack sap, Player player)
    {
        sap.shrink(1);
        if (player instanceof ServerPlayer)
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), Prediction.SERVER_ONLY);
    }
}
