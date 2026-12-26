package net.voxelindustry.voidheart.common.content.secondheart.ventricle;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleCeremony.Conditions;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleCeremony.Ingredient;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleCeremony.Phase;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleLayout.Orientation;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.secondheart.ventricle.VentricleBalance.*;

/**
 * The Twin Ventricle's heart cradle, which runs the rite of the second heart. It takes the offering from one celebrant, drinks the Offering essence that
 * relays and the collectors and stores that see it feed it, then kindles the basins and beats while the celebrant stands in it, calling waves through tears, until the heart stops on them.
 * <p>
 * Clients get the phase, the progress and whether it is moving on, to draw the chamber's pulses, and count on between syncs.
 */
public class HeartCradleTile extends TileBase implements IEssenceReceiver
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "second_heart");

    private static final int CHECK_INTERVAL = 20;
    private static final int SYNC_INTERVAL  = 40;

    private VentricleCeremony ceremony = new VentricleCeremony();
    /** A blessed contraption offered before the offering took a Dark Amalgam instead, given back as it was if the offering is. */
    private ItemStack         legacyContraption = ItemStack.EMPTY;
    /** The core offered was a synthetic one, so a synthetic one is what goes back. */
    private boolean           syntheticCore;
    private Orientation       orientation = Orientation.ALL.getFirst();
    private boolean           complete;
    private int               missing = VentricleLayout.BLOCKS;
    private boolean           running;
    private boolean           checkRequested = true;
    private long              previewUntil;
    /** Offering drunk for an offering that was taken back or broken off, owed to the stores the cradle reaches until they have room for it. */
    private int               refund;
    /** Whose rite drank the refund, so it goes to their pocket reserve if the cradle is broken before the stores take it. */
    private @Nullable UUID    refundOwner;

    public HeartCradleTile(BlockPos pos, BlockState state)
    {
        super(TwinVentricleContent.HEART_CRADLE_TILE, pos, state);
    }

    public static @Nullable Ingredient ingredientOf(ItemStack stack)
    {
        if (stack.is(VoidHeartItems.KERNACIAN_CORE) || stack.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE))
            return Ingredient.KERNACIAN_CORE;
        if (stack.is(VoidHeartItems.DARK_AMALGAM))
            return Ingredient.DARK_AMALGAM;
        if (stack.is(VoidHeartItems.MEMORIAM_SHARD))
            return Ingredient.MEMORIAM;
        if (stack.is(VoidHeartItems.WRAITH_INK))
            return Ingredient.WRAITH_INK;
        return null;
    }

    public VentricleCeremony ceremony()
    {
        return ceremony;
    }

    public Orientation orientation()
    {
        return orientation;
    }

    public boolean isComplete()
    {
        return complete;
    }

    public boolean isRunning()
    {
        return running;
    }

    public boolean isPreviewing()
    {
        return level != null && level.getGameTime() < previewUntil;
    }

    /**
     * @return the blocks the chamber lacks, in the orientation the built ones fit best
     */
    public List<VentricleLayout.Expected> missingBlocks()
    {
        Function<BlockPos, VentricleLayout.@Nullable Part> partAt = offset -> TwinVentricleContent.partAt(level, worldPosition.offset(offset));
        return VentricleLayout.missing(VentricleLayout.bestFit(partAt), partAt);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HeartCradleTile tile)
    {
        if (level instanceof ServerLevel serverLevel)
            tile.serverTick(serverLevel);
        else
            tile.clientTick();
    }

    //
    // Server
    //

    private void serverTick(ServerLevel level)
    {
        if (checkRequested || level.getGameTime() % CHECK_INTERVAL == 0)
            checkStructure(level);

        boolean wasRunning = running;
        running = false;
        switch (ceremony.phase())
        {
            case KINDLING, BEATING -> runRite(level);
            default ->
            {
            }
        }
        if (running != wasRunning || running && level.getGameTime() % SYNC_INTERVAL == 0)
            sync();

        if (refund > 0 && level.getGameTime() % CHECK_INTERVAL == 0)
            returnRefund();
    }

    private void checkStructure(ServerLevel level)
    {
        checkRequested = false;
        orientation = VentricleLayout.bestFit(offset -> TwinVentricleContent.partAt(level, worldPosition.offset(offset)));
        int nowMissing = VentricleLayout.missing(orientation, offset -> TwinVentricleContent.partAt(level, worldPosition.offset(offset))).size();
        boolean nowComplete = nowMissing == 0;
        if (nowComplete != complete || nowMissing != missing)
        {
            complete = nowComplete;
            missing = nowMissing;
            // Or breaking a block of the finished chamber would bring the ghost back without a use
            if (complete)
                previewUntil = 0;
            sync();
        }
    }

    public void requestCheck()
    {
        checkRequested = true;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        if (type != EssenceRegistry.OFFERING || ceremony.phase() != Phase.OFFERING || !ceremony.itemsComplete())
            return 0;
        return Math.max(0, ceremony.offeringNeeded());
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        if (spaceFor(type) <= 0)
            return 0;
        int taken = ceremony.takeOffering(amount);
        if (taken <= 0)
            return 0;
        setChanged();
        if (ceremony.phase() == Phase.KINDLING)
        {
            level.playSound(null, worldPosition, VoidHeartSounds.VENTRICLE_KINDLE, SoundSource.BLOCKS, 1.5F, 1);
            sync();
        }
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    private void runRite(ServerLevel level)
    {
        var celebrantId = ceremony.celebrant();
        var celebrant = celebrantId == null ? null : level.getServer().getPlayerList().getPlayer(celebrantId);
        boolean lost = celebrant == null || !celebrant.isAlive();
        boolean here = !lost && celebrant.level() == level && inCradle(celebrant.position());

        var basins = basins(level);
        int fuel = ceremony.phase() == Phase.KINDLING ? KINDLING_FUEL_PER_TICK : BEATING_FUEL_PER_TICK;
        boolean fueled = basins != null && basins[0].holds(fuel) && basins[1].holds(fuel);
        boolean powered = false;
        if (ceremony.wantsPower(complete, here) && fueled && VoidEnergy.available(level, worldPosition) >= ENERGY_PER_TICK)
            powered = VoidEnergy.draw(level, worldPosition, ENERGY_PER_TICK) >= ENERGY_PER_TICK;
        if (powered)
        {
            basins[0].burn(fuel);
            basins[1].burn(fuel);
            running = true;
        }

        var events = ceremony.tick(new Conditions(complete, powered, fueled, here, lost));
        if (!events.isEmpty() || running)
            setChanged();
        for (var event : events)
        {
            switch (event)
            {
                case KINDLED -> sync();
                case BEAT -> level.playSound(null, worldPosition, VoidHeartSounds.VENTRICLE_BEAT, SoundSource.BLOCKS, 2, 1);
                case WAVE -> VentricleWaveSpawner.callWave(level, worldPosition, ceremony.waves() - 1, celebrantId);
                case RESTARTED -> sync();
                case STOPPED -> stopHeart(level, celebrant);
            }
        }
    }

    private void stopHeart(ServerLevel level, @Nullable ServerPlayer celebrant)
    {
        legacyContraption = ItemStack.EMPTY;
        syntheticCore = false;
        sync();
        level.playSound(null, worldPosition, VoidHeartSounds.VENTRICLE_STOP, SoundSource.BLOCKS, 2, 1);
        if (celebrant == null)
            return;
        Knowledge.attune(level.getServer(), celebrant.getUUID(), VoidGrafts.SECOND_HEART);
        SecondHeart.fireRite(celebrant);
        Milestone.SECOND_HEART.reach(celebrant);
        celebrant.sendSystemMessage(Component.translatable("voidheart.heart_cradle.stopped"));
    }

    public boolean inCradle(Vec3 feet)
    {
        double dx = feet.x - (worldPosition.getX() + 0.5), dz = feet.z - (worldPosition.getZ() + 0.5);
        return dx * dx + dz * dz <= CRADLE_REACH * CRADLE_REACH && feet.y >= worldPosition.getY() && feet.y <= worldPosition.getY() + 1.2;
    }

    /**
     * @return the essence basin then the Contravoid basin, or null while either is missing
     */
    public VentricleBasinTile @Nullable [] basins(Level level)
    {
        if (!(level.getBlockEntity(worldPosition.offset(orientation.basin(true))) instanceof VentricleBasinTile essence))
            return null;
        if (!(level.getBlockEntity(worldPosition.offset(orientation.basin(false))) instanceof VentricleBasinTile contravoid))
            return null;
        return new VentricleBasinTile[]{essence, contravoid};
    }

    //
    // Players
    //

    public void offer(ServerPlayer player, ItemStack stack)
    {
        var ingredient = ingredientOf(stack);
        if (ingredient == null)
            return;
        var refusal = refusalFor(player);
        if (refusal != null)
        {
            player.sendOverlayMessage(Component.translatable(refusal));
            return;
        }
        int taken = ceremony.offer(player.getUUID(), ingredient, stack.getCount());
        if (taken <= 0)
        {
            player.sendOverlayMessage(Component.translatable("voidheart.heart_cradle.has_enough"));
            return;
        }
        if (ingredient == Ingredient.KERNACIAN_CORE)
            syntheticCore = stack.is(VoidHeartItems.SYNTHETIC_KERNACIAN_CORE);
        stack.consume(taken, player);
        level.playSound(null, worldPosition, VoidHeartSounds.VENTRICLE_OFFER, SoundSource.BLOCKS, 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
        setChanged();
        sync();
    }

    private @Nullable String refusalFor(ServerPlayer player)
    {
        if (!ceremony.acceptsFrom(player.getUUID()))
            return "voidheart.heart_cradle.not_yours";
        if (SecondHeart.state(player).owned())
            return "voidheart.heart_cradle.already_beating";
        if (!Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), RESEARCH))
            return "voidheart.heart_cradle.unknown";
        if (VoidGrafts.attunementOf(player) < VoidGrafts.MARROW)
            return "voidheart.heart_cradle.not_attuned";
        return null;
    }

    public void withdraw(ServerPlayer player)
    {
        int drunk = ceremony.offeringDrunk();
        var back = ceremony.withdraw(player.getUUID());
        if (back.isEmpty())
        {
            tellStatus(player);
            return;
        }
        // What Offering was already drunk goes back to the stores the cradle reaches, as it does when the cradle is broken
        owe(drunk, player.getUUID());
        for (var entry : back.entrySet())
            for (var stack : stacksOf(entry.getKey(), entry.getValue()))
                if (!player.getInventory().add(stack))
                    Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), stack);
        legacyContraption = ItemStack.EMPTY;
        syntheticCore = false;
        setChanged();
        sync();
    }

    private List<ItemStack> stacksOf(Ingredient ingredient, int count)
    {
        var stacks = new ArrayList<ItemStack>();
        if (count <= 0)
            return stacks;
        switch (ingredient)
        {
            case KERNACIAN_CORE -> stacks.add(new ItemStack(syntheticCore ? VoidHeartItems.SYNTHETIC_KERNACIAN_CORE : VoidHeartItems.KERNACIAN_CORE, count));
            case DARK_AMALGAM -> stacks.add(legacyContraption.isEmpty() ? new ItemStack(VoidHeartItems.DARK_AMALGAM, count) : legacyContraption.copy());
            case MEMORIAM -> stacks.add(new ItemStack(VoidHeartItems.MEMORIAM_SHARD, count));
            case WRAITH_INK -> stacks.add(new ItemStack(VoidHeartItems.WRAITH_INK, count));
        }
        return stacks;
    }

    void tellStatus(ServerPlayer player)
    {
        checkStructure(player.level());
        if (!complete)
        {
            previewUntil = level.getGameTime() + PREVIEW_TICKS;
            setChanged();
            sync();
            // In chat, as the list is too long for one line over the hotbar
            player.sendSystemMessage(Component.translatable("voidheart.heart_cradle.incomplete", lackingBlocks()));
            return;
        }
        Component message = switch (ceremony.phase())
            {
                case IDLE -> Component.translatable("voidheart.heart_cradle.idle");
                case OFFERING -> ceremony.itemsComplete()
                        ? Component.translatable("voidheart.heart_cradle.drinking")
                        : Component.translatable("voidheart.heart_cradle.waiting", lacking());
                case KINDLING -> Component.translatable(running ? "voidheart.heart_cradle.kindling" : "voidheart.heart_cradle.starved");
                case BEATING -> Component.translatable(running ? "voidheart.heart_cradle.beating" : "voidheart.heart_cradle.waiting_celebrant");
            };
        player.sendOverlayMessage(message);
    }

    private Component lackingBlocks()
    {
        var counts = new EnumMap<VentricleLayout.Part, Integer>(VentricleLayout.Part.class);
        for (var expected : missingBlocks())
            counts.merge(expected.part(), 1, Integer::sum);

        var text = Component.empty();
        counts.forEach((part, count) ->
        {
            if (!text.getSiblings().isEmpty())
                text.append(", ");
            text.append(Component.translatable("voidheart.heart_cradle.lacking_block", count, TwinVentricleContent.blockOf(part).getName()));
        });
        return text;
    }

    private Component lacking()
    {
        var text = Component.empty();
        boolean first = true;
        for (var ingredient : Ingredient.values())
        {
            int needed = ceremony.stillNeeded(ingredient);
            if (needed <= 0)
                continue;
            if (!first)
                text.append(", ");
            first = false;
            text.append(Component.translatable("voidheart.heart_cradle.ingredient." + ingredient.name().toLowerCase(), needed));
        }
        return text;
    }

    /** For commands and tests. */
    public void skipTo(Phase phase, int ticksIn, @Nullable ServerPlayer celebrant)
    {
        if (celebrant != null)
            ceremony.setCelebrant(celebrant.getUUID());
        ceremony.skipTo(phase, ticksIn);
        setChanged();
        sync();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide() && ceremony.phase() != Phase.IDLE)
        {
            for (var ingredient : Ingredient.values())
                for (var stack : stacksOf(ingredient, ceremony.offered(ingredient)))
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            legacyContraption = ItemStack.EMPTY;
            syntheticCore = false;
            if (ceremony.phase() == Phase.OFFERING)
                owe(ceremony.offeringDrunk(), ceremony.celebrant());
        }
        refundToReserve();
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * Owes Offering a stopped offering drank back to the stores the cradle reaches. Another player's pending refund is settled to their reserve first, so
     * each gets back what their own offering drank.
     */
    private void owe(int amount, @Nullable UUID owner)
    {
        if (amount <= 0)
            return;
        if (refund > 0 && refundOwner != null && !refundOwner.equals(owner))
            refundToReserve();
        refund += amount;
        refundOwner = owner;
        returnRefund();
        setChanged();
    }

    /**
     * Gives the refund back to the stores the cradle's relays reach or that see it, keeping what none of them can take for later.
     */
    private void returnRefund()
    {
        if (refund <= 0 || !(level instanceof ServerLevel))
            return;
        int left = refund;
        for (var store : RelayNetwork.storesWithRoomOfReceiver(level, worldPosition, EssenceRegistry.OFFERING).values())
        {
            left -= store.receive(EssenceRegistry.OFFERING, Math.min(left, store.spaceFor(EssenceRegistry.OFFERING)));
            if (left <= 0)
                break;
        }
        left = Math.max(0, left);
        if (left == refund)
            return;
        refund = left;
        if (refund == 0)
            refundOwner = null;
        setChanged();
    }

    /**
     * The cradle is going: what is still owed goes to the pocket reserve of whoever's offering drank it, all of it.
     */
    private void refundToReserve()
    {
        if (refund > 0 && refundOwner != null && level instanceof ServerLevel server && !HoardReach.forbidden(server))
            PocketHoard.get(server.getServer()).of(refundOwner).restoreEssence(EssenceRegistry.OFFERING, refund);
        refund = 0;
        refundOwner = null;
    }

    //
    // Client
    //

    private int clientTicks;

    private void clientTick()
    {
        // Counts on between syncs, so the pulses stay smooth
        if (running)
            clientTicks++;
    }

    /**
     * @return ticks of kindling or beating the client has seen, synced progress plus what it counted since
     */
    public int clientProgress()
    {
        return (ceremony.phase() == Phase.KINDLING ? ceremony.kindling() : ceremony.beating()) + clientTicks;
    }

    //
    // Saving
    //

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        ceremony = tag.read("ceremony", VentricleCeremony.CODEC).orElseGet(VentricleCeremony::new);
        legacyContraption = tag.read("contraption", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        // Only kept while the offering still counts it, or a stale one would be given back for a Dark Amalgam offered since
        if (ceremony.offered(Ingredient.DARK_AMALGAM) == 0)
            legacyContraption = ItemStack.EMPTY;
        syntheticCore = ceremony.offered(Ingredient.KERNACIAN_CORE) > 0 && tag.getBooleanOr("synthetic_core", false);
        complete = tag.getBooleanOr("complete", false);
        refund = Math.max(0, tag.getIntOr("refund", 0));
        refundOwner = tag.read("refund_owner", UUIDUtil.CODEC).orElse(null);
        missing = tag.getIntOr("missing", VentricleLayout.BLOCKS);
        running = tag.getBooleanOr("running", false);
        previewUntil = tag.getLongOr("preview_until", 0L);
        var axis = tag.getStringOr("axis", "x").equals("z") ? Direction.Axis.Z : Direction.Axis.X;
        orientation = new Orientation(axis, tag.getBooleanOr("rubrumPositive", true));
        clientTicks = 0;
        checkRequested = true;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("ceremony", VentricleCeremony.CODEC, ceremony);
        if (!legacyContraption.isEmpty())
            tag.store("contraption", ItemStack.CODEC, legacyContraption);
        if (syntheticCore)
            tag.putBoolean("synthetic_core", true);
        tag.putBoolean("complete", complete);
        if (refund > 0)
            tag.putInt("refund", refund);
        if (refundOwner != null)
            tag.store("refund_owner", UUIDUtil.CODEC, refundOwner);
        tag.putInt("missing", missing);
        tag.putBoolean("running", running);
        tag.putLong("preview_until", previewUntil);
        tag.putString("axis", orientation.axis() == Direction.Axis.Z ? "z" : "x");
        tag.putBoolean("rubrumPositive", orientation.rubrumPositive());
    }
}
