package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mausoleum.Dullahan;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.content.sanctum.VileFleshMass;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Where the bottled bloods' rare reagents come from. A Void Clot forms in the mobs of the deep: any monster killed in a dungeon of depth 4 or deeper, in
 * a sanctum or a mausoleum, or anywhere in the Daedalus may leave one for a killer who knows Quickened Blood. A Gilded Clot is a boss's: the Dullahan,
 * the Kernacian Mess and the sanctum's flesh mass each give one to every player who fought it and knows Ichor.
 */
public final class BloodClots
{
    public static final Identifier QUICKENED_BLOOD = Identifier.fromNamespaceAndPath(MODID, "quickened_blood");
    public static final Identifier ICHOR           = Identifier.fromNamespaceAndPath(MODID, "ichor");

    private BloodClots()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DEATH.register(BloodClots::onDeath);
    }

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity.level() instanceof ServerLevel level))
            return;
        if (givesGildedClots(entity) && entity instanceof PartyBoss boss)
            gild(level, boss);
        else
            clot(level, entity, source);
    }

    /** The bosses whose fall gives a Gilded Clot. */
    public static boolean givesGildedClots(LivingEntity entity)
    {
        return entity instanceof Dullahan || entity instanceof KernacianMess || entity instanceof VileFleshMass;
    }

    private static void gild(ServerLevel level, PartyBoss boss)
    {
        var server = level.getServer();
        for (var id : boss.fightParty().participants())
        {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null)
                gild(player);
        }
    }

    /**
     * Gives a player their Gilded Clots for a great fall they took part in, if they know Ichor.
     */
    public static void gild(ServerPlayer player)
    {
        if (!Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), ICHOR))
            return;
        player.getInventory().placeItemBackInInventory(new ItemStack(AbominationContent.GILDED_CLOT, AbominationBalance.GILDED_CLOTS), net.minecraft.util.Prediction.SERVER_ONLY);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.5F);
        player.sendOverlayMessage(Component.translatable("voidheart.abomination.gilded_clot"));
    }

    private static void clot(ServerLevel level, LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof Enemy) || entity instanceof Abomination)
            return;
        var killer = killer(entity, source);
        if (killer == null || !Knowledge.hasCompleted(level.getServer(), killer, QUICKENED_BLOOD))
            return;
        if (!clotsForm(level.dimension(), entity.blockPosition()))
            return;
        if (level.getRandom().nextDouble() >= AbominationBalance.VOID_CLOT_CHANCE)
            return;
        entity.spawnAtLocation(level, new ItemStack(AbominationContent.VOID_CLOT));
    }

    /** Who a kill is credited to: the player who dealt it or last hurt the mob, or the maker of the creature that dealt it. */
    private static @Nullable UUID killer(LivingEntity entity, DamageSource source)
    {
        if (source.getEntity() instanceof ServerPlayer player)
            return player.getUUID();
        if (entity.getLastHurtByPlayer() instanceof ServerPlayer player)
            return player.getUUID();
        if (source.getEntity() instanceof Abomination beast)
            return beast.makerId();
        return null;
    }

    /** Whether Void Clots form in the mobs at this place: deep dungeons, sanctums, mausoleums and the whole Daedalus. */
    public static boolean clotsForm(ResourceKey<Level> dimension, BlockPos pos)
    {
        if (dimension == VoidDaedalus.WORLD_KEY)
            return true;
        if (dimension != VoidDungeons.WORLD_KEY)
            return false;
        return Sanctums.indexAt(pos) >= 0 || Mausoleums.indexAt(pos) >= 0 || deepDungeonAt(pos.getX(), pos.getZ());
    }

    /** Whether this column lies in a dungeon deep enough for Void Clots. */
    public static boolean deepDungeonAt(int x, int z)
    {
        var address = DungeonAddress.at(x, z);
        return address != null && address.difficulty() >= AbominationBalance.VOID_CLOT_DEPTH;
    }
}
