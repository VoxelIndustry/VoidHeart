package net.voxelindustry.voidheart.common.content.chthonian;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.curse.Corruption;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What Firmament armour does while worn: each piece comes back on its wearer through death, slows how fast their corruption climbs, and feeds the rune
 * graved on it while they stand in the void. That it never wears is its own {@code unbreakable} component.
 */
public final class Firmament
{
    /**
     * The pieces a death took off its wearer, in slot order head first, put back on once they stand again. Kept on the dead player and read from it at
     * respawn, never copied across: Fabric copies attachments in a respawn listener of its own, which may run before or after this one.
     */
    public static final AttachmentType<List<ItemStack>> KEPT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "firmament_kept"),
            builder -> builder.persistent(ItemStack.OPTIONAL_CODEC.listOf()));

    private static final int FEED_EVERY = 20;

    private Firmament()
    {
    }

    public static void register()
    {
        Corruption.addModifier(player -> FirmamentRules.corruptionFactor(piecesWorn(player)));
        ServerPlayerEvents.AFTER_RESPAWN.register(Firmament::restore);
        ServerTickEvents.END_SERVER_TICK.register(Firmament::tick);
    }

    /** How many Firmament pieces the player wears. */
    public static int piecesWorn(Player player)
    {
        int worn = 0;
        for (var type : ChthonianContent.PIECES)
            if (ChthonianContent.isFirmament(player.getItemBySlot(type.getSlot())))
                worn++;
        return worn;
    }

    /**
     * Called as a death takes its wearer's things, before anything drops: the Firmament pieces worn go aside to be put back on after. One cursed to vanish
     * vanishes as it would have.
     */
    public static void stow(Player player)
    {
        var kept = new ArrayList<ItemStack>(ChthonianContent.PIECES.size());
        boolean any = false;
        for (var type : ChthonianContent.PIECES)
        {
            var slot = type.getSlot();
            var stack = player.getItemBySlot(slot);
            if (ChthonianContent.isFirmament(stack) && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP))
            {
                kept.add(stack.copy());
                player.setItemSlot(slot, ItemStack.EMPTY);
                any = true;
            }
            else
                kept.add(ItemStack.EMPTY);
        }
        if (any)
            player.setAttached(KEPT, List.copyOf(kept));
    }

    /** Puts the pieces a death took back on, or in the pack where something already took the slot, or at the player's feet. */
    public static void restore(ServerPlayer dead, ServerPlayer player, boolean alive)
    {
        var kept = dead.getAttached(KEPT);
        dead.removeAttached(KEPT);
        if (kept == null)
            return;
        for (int i = 0; i < kept.size() && i < ChthonianContent.PIECES.size(); i++)
        {
            var stack = kept.get(i);
            if (stack.isEmpty())
                continue;
            var slot = ChthonianContent.PIECES.get(i).getSlot();
            if (player.getItemBySlot(slot).isEmpty())
                player.setItemSlot(slot, stack.copy());
            else if (!player.getInventory().add(stack.copy()))
                player.spawnAtLocation(player.level(), stack.copy());
        }
    }

    private static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % FEED_EVERY != 0 || !server.tickRateManager().runsNormally())
            return;
        for (var player : server.getPlayerList().getPlayers())
            if (!player.isSpectator() && VoidGrafts.isVoid(player.level().dimension()))
                feedRunes(player);
    }

    /** A second in the void pours into the rune of every Firmament piece worn. */
    static void feedRunes(Player player)
    {
        for (var type : ChthonianContent.PIECES)
        {
            var stack = player.getItemBySlot(type.getSlot());
            if (!ChthonianContent.isFirmament(stack))
                continue;
            var element = RuneHolders.element(stack);
            if (element == null)
                continue;
            int charge = RuneHolders.charge(stack);
            int refill = FirmamentRules.runeRefill(charge, RuneHolders.capacity(stack));
            if (refill > 0)
                RuneHolders.setCharge(stack, element, charge + refill);
        }
    }
}
