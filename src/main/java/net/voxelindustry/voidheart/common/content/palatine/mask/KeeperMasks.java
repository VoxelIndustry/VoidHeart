package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonersPurse;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * The keepers' masks, carried where a pilgrim's relic is ({@link PilgrimRelics}), so a player goes under one or the other. A keeper's fall owes its mask to
 * everyone who fought it, once each, handed over as soon as they are about.
 */
public final class KeeperMasks
{
    private static final int DELIVER_TICKS = 20;

    private static final Map<KeeperMask, KeeperMaskItem> ITEMS = new EnumMap<>(KeeperMask.class);

    private KeeperMasks()
    {
    }

    public static void registerItems()
    {
        for (var mask : KeeperMask.values())
            ITEMS.put(mask, VoidHeartItems.registerItem(mask.id(), properties -> new KeeperMaskItem(properties, mask)));
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(KeeperMasks::deliver);
        NightjarsMask.register();
        GisantsMask.register();
        HandmaidensMask.register();
    }

    public static KeeperMaskItem item(KeeperMask mask)
    {
        return ITEMS.get(mask);
    }

    public static boolean wears(LivingEntity entity, KeeperMask mask)
    {
        return PilgrimRelics.carries(entity, item(mask));
    }

    /** A keeper fell to those who fought it. */
    public static void fell(MinecraftServer server, KeeperMask mask, Collection<UUID> fighters)
    {
        MaskState.get(server).owe(fighters, mask);
    }

    private static void deliver(MinecraftServer server)
    {
        if (server.getTickCount() % DELIVER_TICKS != 0)
            return;
        var state = MaskState.get(server);
        for (var player : server.getPlayerList().getPlayers())
        {
            if (!player.isAlive() || !state.owes(player.getUUID()))
                continue;
            for (var mask : state.give(player.getUUID()))
                player.getInventory().placeItemBackInInventory(new ItemStack(item(mask)), Prediction.SERVER_ONLY);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.PILGRIM_RELIC, SoundSource.PLAYERS, 1, 0.8F);
        }
    }

    /** What the masks of the one struck and of whoever struck make of a blow, before anything else weighs it. */
    public static float weigh(ServerLevel level, LivingEntity struck, DamageSource source, float amount)
    {
        if (amount <= 0)
            return amount;
        return VergersMask.weigh(level, struck, source, PallbearersMask.weigh(level, struck, source, amount));
    }

    /** Whether a blow was struck by hand, at someone else, and not in its striker's name by a relic, a mask or thorns. */
    static boolean byHand(DamageSource source, LivingEntity struck)
    {
        return source.getEntity() instanceof Player striker && source.getDirectEntity() == striker && striker != struck && !source.is(DamageTypes.THORNS)
                && !OilCoating.isBladeless();
    }

    /** Whether what a mask does may strike a creature: a foe of players', or a player its wearer may harm. */
    static boolean mayStrike(ServerLevel level, Player wearer, LivingEntity struck)
    {
        return mayStrike(level, wearer, struck, false);
    }

    /** The same, where its wearer meant the creature by striking it themselves: any mob then, peaceful or not, that nobody keeps. */
    static boolean mayStrike(ServerLevel level, Player wearer, LivingEntity struck, boolean meant)
    {
        if (struck == wearer || !meant && !struck.isAlive() || struck.isSpectator())
            return false;
        return struck instanceof Player player ? RuneAllies.mayHarm(level, wearer.getUUID(), player) && !RuneAllies.allied(level, wearer.getUUID(), player)
                : AlmonersPurse.foe(struck) || meant && struck instanceof Mob && !(struck instanceof OwnableEntity owned && owned.getOwnerReference() != null);
    }

    /** Whether a creature is too great to be thrown down or held. */
    static boolean unmoved(LivingEntity creature)
    {
        return RuneAct.boss(creature) || creature instanceof PartyBoss || creature instanceof PalatineKeeper
                || creature.getType().builtInRegistryHolder().is(VoidHeartTags.SHRUGS_OFF_CREATURES);
    }

    /** Whether nothing an entity does makes a noise now. */
    public static boolean hushes(Entity entity)
    {
        return entity instanceof Player player && PallbearersMask.hushed(player);
    }
}
