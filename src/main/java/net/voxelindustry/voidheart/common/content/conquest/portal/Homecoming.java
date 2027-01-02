package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.creation.CreationStrandItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.HeadSeed;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Brings what a war pays to the hold of the portals it is fought through, whether any of them is loaded or not. */
public final class Homecoming
{
    private Homecoming()
    {
    }

    /** Brings one payment, or once its haul is called all of them, after which the chains go out. */
    public static void bring(MinecraftServer server, Waged waged)
    {
        var hold = Holds.of(server, waged.hold());
        if (hold == null)
            return;
        pay(server, waged, hold);
        if (!waged.haul().called() || waged.haul().begun())
            return;
        while (!hold.full() && !waged.spoils().over(waged.war()))
            pay(server, waged, hold);
        waged.haul().stick(hold.full());
        if (!hold.full())
            Wars.throwChains(server, waged);
    }

    private static void pay(MinecraftServer server, Waged waged, Hold hold)
    {
        var spoils = waged.spoils();
        if (spoils.championOwed(waged.war()))
        {
            spoils.championPaid();
            waged.slayers().forEach(hold::share);
        }
        hold.settle();
        if (hold.full() || spoils.owing().isEmpty())
            return;
        int territory = spoils.owing().getFirst();
        spoils.paid(territory);
        var plan = waged.war().plan();
        var paid = new ArrayList<>(roll(server, "land/" + plan.spec().land().name()));
        if (plan.territory(territory).site() != Site.NONE)
            paid.addAll(roll(server, "site/" + plan.territory(territory).site().name()));
        hold.bring(paid);
    }

    /** What a world leaves once it has given in. */
    public static void leave(MinecraftServer server, Waged waged)
    {
        var hold = Holds.of(server, waged.hold());
        if (hold == null)
            return;
        hold.bring(List.of(new ItemStack(HaulContent.FIRSTLIGHT, HaulBalance.gives(waged.war().plan().spec().size()))));
        hold.setHauled(true);
    }

    /** Hands a player what was kept for them of the champions their soldiers fought. */
    static void share(ServerPlayer player, Hold hold)
    {
        int kept = hold.collect(player.getUUID());
        if (kept == 0)
            return;
        for (int share = 0; share < kept; share++)
            champion(player.level()).forEach(stack -> player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY));
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.2F);
        player.sendSystemMessage(Component.translatable(MODID + ".gate.share"));
    }

    static List<ItemStack> champion(ServerLevel level)
    {
        return roll(level.getServer(), "champion");
    }

    private static List<ItemStack> roll(MinecraftServer server, String table)
    {
        var level = server.overworld();
        var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "conquest/" + table.toLowerCase(Locale.ROOT)));
        var rolled = server.reloadableRegistries().getLootTable(key).getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
        rolled.replaceAll(stack -> stack.is(GlebeContent.SCION) ? strange(level)
                : stack.is(CreationContent.STRAND_OF_CREATION) ? CreationStrandItem.fresh(stack, level.getGameTime()) : stack);
        return rolled;
    }

    /** What grows on a world nobody of this one has seen: a weed's strain that bred true for one gene few ever find. */
    private static ItemStack strange(ServerLevel level)
    {
        var random = new SplittableRandom(level.getRandom().nextLong());
        return ScionItem.of(WildStock.seed(HeadSeed.values()[random.nextInt(HeadSeed.values().length)].gene, random));
    }
}
