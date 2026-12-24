package net.voxelindustry.voidheart.common.content.repair;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.altar.AltarItemParticleEffect;
import net.voxelindustry.voidheart.common.content.altar.AltarStreams;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.pillar.PillarLinkedTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.works.Purse;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Mends the damaged tool laid on it, first with repair materials eaten from the Void Pillars beside it, then with Offering, which relays and the
 * collectors and stores that see it feed it like any machine, and what those leave lacking out of the hoards of whoever laid the tool. It takes in only
 * the Offering the tool still needs, and keeps mending until the tool is whole or taken back.
 */
public class MendingAltarTile extends TileBase implements PillarLinkedTile, IEssenceReceiver
{
    public static final int ITEM_EATING_TIME     = 60;
    public static final int OFFERING_GULP_TIME = 10;
    /** Experience points' worth of Offering spent on the tool each gulp, at {@link OfferingHarvest#PRICE_PER_POINT} each. */
    public static final int OFFERING_GULP      = 20;
    /**
     * How often an altar mending from Offering looks again for materials, which are cheaper.
     */
    public static final int SEARCH_INTERVAL = 20;

    @Getter
    private ItemStack tool = ItemStack.EMPTY;

    @Getter
    private boolean repairing;

    private int consumeProgress;

    private BlockPos  consumingPillarPos = BlockPos.ZERO;
    private ItemStack cachedToConsume    = ItemStack.EMPTY;

    /** Offering fed to it and not yet spent on the tool. */
    @Getter
    private int offering;
    private int gulpProgress;

    /** Who laid the tool, whose hoards make up the Offering it lacks. */
    private @Nullable UUID mender;
    /** Whether the last gulp drew on their hoards, which leaves none held for clients to see being spent. */
    @Getter
    private boolean        hoardFed;
    /** Not saved: whether the last gulp was short of what it was fed, so its feeds have had their turn before a hoard is drawn on. */
    private boolean        wentShort;

    // The stream of Offering spent: motes per tick, and where each starts, swings out and turns in, as a radius from the altar's centre and a height
    // over its foot
    private static final int    OFFERING_MOTES_PER_TICK = 1;
    private static final double OFFERING_START_RADIUS   = 0.7;
    private static final double OFFERING_START_HEIGHT   = 0.15;
    private static final double OFFERING_SWING_RADIUS   = 1.0;
    private static final double OFFERING_SWING_HEIGHT   = 0.6;
    private static final double OFFERING_INNER_RADIUS   = 0.5;
    private static final double OFFERING_INNER_HEIGHT   = 1.1;

    private final List<VoidPillarTile> pillars = new ArrayList<>(4);

    ////////////
    // CLIENT //
    ////////////

    private Vector3f @Nullable [] itemStream;

    public MendingAltarTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.MENDING_ALTAR, pos, state);
    }

    @Override
    public void setLevel(Level world)
    {
        super.setLevel(world);

        // Called on world load
        sync();
    }

    public static void tick(Level world, BlockPos pos, BlockState state, MendingAltarTile altar)
    {
        if (world.isClientSide())
        {
            altar.playParticleEffects();
            return;
        }

        if (!altar.repairing)
            return;

        if (altar.tool.isEmpty() || !altar.tool.isDamaged())
        {
            altar.stopRepairing();
            if (!altar.tool.isEmpty())
                world.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.4F, 1.4F);
            altar.sync();
            return;
        }

        if (!altar.consumingPillarPos.equals(BlockPos.ZERO))
            altar.eatMaterial();
        else
        {
            altar.spendOffering();
            if (world.getGameTime() % SEARCH_INTERVAL == 0)
                altar.chooseSource();
        }
    }

    public void setTool(Player player, ItemStack stack)
    {
        if (repairing)
            stopRepairing();

        tool = stack;
        mender = stack.isEmpty() ? null : player.getUUID();

        if (!stack.isEmpty() && stack.isDamaged())
        {
            startRepairing();
            if (!chooseSource() && !offeringReaches())
                player.sendOverlayMessage(Component.translatable(MODID + ".mending_altar.no_source"));
        }

        setChanged();
        sync();
    }

    /**
     * @return whether a repair material was found to mend from
     */
    private boolean chooseSource()
    {
        var hadSource = !consumingPillarPos.equals(BlockPos.ZERO);
        resetConsumption();

        var pillar = findMaterialPillar();
        if (pillar != null)
        {
            consumingPillarPos = pillar.getBlockPos().immutable();
            cachedToConsume = pillar.getStack().copyWithCount(1);
            hoardFed = false;
            wentShort = false;
            sync();
            return true;
        }

        // Clients would otherwise keep streaming from the source just lost
        if (hadSource)
            sync();
        return false;
    }

    private @Nullable VoidPillarTile findMaterialPillar()
    {
        searchPillars();
        for (var pillar : pillars)
        {
            if (!pillar.getStack().isEmpty() && tool.isValidRepairItem(pillar.getStack()))
                return pillar;
        }
        return null;
    }

    private void eatMaterial()
    {
        var pillar = pillarAt(consumingPillarPos);
        if (pillar == null || !ItemStack.isSameItemSameComponents(pillar.getStack(), cachedToConsume))
        {
            chooseSource();
            return;
        }

        if (++consumeProgress < ITEM_EATING_TIME)
            return;

        var repaired = MendingRepair.materialRepair(tool.getMaxDamage(), tool.getDamageValue());
        tool.setDamageValue(tool.getDamageValue() - repaired);
        var left = pillar.getStack().copy();
        left.shrink(1);
        pillar.setStack(left);
        getLevel().playSound(null, getBlockPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.3F, getLevel().getRandom().nextFloat() * 0.2F + 1.2F);

        setChanged();
        if (tool.isDamaged())
            chooseSource();
        else
            resetConsumption();
        sync();
    }

    /**
     * Spends Offering on the tool, a gulp at a time: what it was fed, then what the gulp still lacks from the hoards of whoever laid the tool.
     */
    private void spendOffering()
    {
        if (++gulpProgress < OFFERING_GULP_TIME)
            return;
        gulpProgress = 0;

        // A repair material laid while drinking is cheaper, so it is eaten first
        if (findMaterialPillar() != null)
        {
            chooseSource();
            return;
        }

        var wasHoardFed = hoardFed;
        hoardFed = drawOnHoards(MendingRepair.experienceToDrain(tool.getDamageValue(), OFFERING_GULP, OFFERING_GULP) * OfferingHarvest.PRICE_PER_POINT);
        var spent = MendingRepair.experienceToDrain(tool.getDamageValue(), offering / OfferingHarvest.PRICE_PER_POINT, OFFERING_GULP);
        if (spent <= 0)
        {
            // Clients would otherwise keep streaming from the hoard just emptied
            if (wasHoardFed)
                sync();
            return;
        }
        offering -= spent * OfferingHarvest.PRICE_PER_POINT;
        tool.setDamageValue(MendingRepair.damageAfterExperience(tool.getDamageValue(), spent));
        getLevel().playSound(null, getBlockPos(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.3F, getLevel().getRandom().nextFloat() * 0.4F + 0.8F);

        setChanged();
        sync();
    }

    /**
     * Makes up the Offering a gulp lacks out of the hoards of whoever laid the tool, only as far as it pays for whole points, so none is left over.
     * The first gulp to go short draws nothing: relays and stores bring theirs as often as it gulps, so by the next one they have had their turn.
     *
     * @return whether any was drawn
     */
    private boolean drawOnHoards(int gulp)
    {
        var hadTurn = wentShort;
        wentShort = offering < gulp;
        if (!wentShort || !hadTurn)
            return false;
        var purse = purse();
        if (purse.isEmpty())
            return false;
        long payable = Math.min(gulp, offering + purse.get().essence(EssenceRegistry.OFFERING));
        long lacking = payable - payable % OfferingHarvest.PRICE_PER_POINT - offering;
        if (lacking <= 0)
            return false;
        offering += (int) purse.get().takeEssence(EssenceRegistry.OFFERING, lacking);
        return true;
    }

    private Optional<Purse> purse()
    {
        return mender != null && getLevel() instanceof ServerLevel server ? Purse.of(server, mender) : Optional.empty();
    }

    /**
     * @return whether a store or collector in its reach or the hoards of whoever laid the tool hold Offering, or it holds enough itself, so a tool laid
     * with no material still mends
     */
    private boolean offeringReaches()
    {
        if (offering >= OfferingHarvest.PRICE_PER_POINT)
            return true;
        var aspect = EssenceRegistry.OFFERING;
        if (purse().filter(purse -> purse.essence(aspect) >= OfferingHarvest.PRICE_PER_POINT).isPresent())
            return true;
        return RelayNetwork.heldBy(RelayNetwork.suppliersOfReceiver(getLevel(), getBlockPos(), aspect).values(), aspect) > 0
               || !RelayNetwork.collectorsOfReceiver(getLevel(), getBlockPos(), aspect).isEmpty();
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        // Materials are cheaper, so it drinks only while it has none to eat
        if (type != EssenceRegistry.OFFERING || !repairing || tool.isEmpty() || !tool.isDamaged() || !consumingPillarPos.equals(BlockPos.ZERO))
            return 0;
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, MendingRepair.offeringFor(tool.getDamageValue())) - offering);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        offering += taken;
        setChanged();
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

    private void searchPillars()
    {
        pillars.removeIf(VoidPillarTile::isRemoved);
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            if (getLevel().getBlockEntity(getBlockPos().relative(direction)) instanceof VoidPillarTile pillar && !pillars.contains(pillar))
            {
                pillars.add(pillar);
                if (repairing)
                    pillar.addAltar(getBlockPos());
            }
        }
    }

    private @Nullable VoidPillarTile pillarAt(BlockPos pos)
    {
        return pillars.stream().filter(pillar -> !pillar.isRemoved() && pillar.getBlockPos().equals(pos)).findFirst().orElse(null);
    }

    private void startRepairing()
    {
        repairing = true;
        setLit(true);
        searchPillars();
    }

    private void stopRepairing()
    {
        repairing = false;
        hoardFed = false;
        wentShort = false;
        resetConsumption();
        setLit(false);
        pillars.forEach(pillar -> pillar.removeAltar(getBlockPos()));
        pillars.clear();
        setChanged();
    }

    private void resetConsumption()
    {
        consumeProgress = 0;
        consumingPillarPos = BlockPos.ZERO;
        cachedToConsume = ItemStack.EMPTY;
        gulpProgress = 0;
    }

    private void setLit(boolean lit)
    {
        var state = getBlockState();
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != lit)
            getLevel().setBlockAndUpdate(getBlockPos(), state.setValue(BlockStateProperties.LIT, lit));
    }

    @Override
    public void onPillarStackChanged(VoidPillarTile pillar)
    {
        if (pillar.getBlockPos().equals(consumingPillarPos) && !ItemStack.isSameItemSameComponents(pillar.getStack(), cachedToConsume))
        {
            resetConsumption();
            sync();
        }
    }

    @Override
    public void removePillar(VoidPillarTile pillar)
    {
        if (pillar.getBlockPos().equals(consumingPillarPos))
            resetConsumption();
        pillars.remove(pillar);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        pillars.forEach(pillar -> pillar.removeAltar(pos));
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, tool);
        returnOffering();
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * The altar is going: the Offering fed to it and not yet spent goes back to the stores it reaches, as far as they have room.
     */
    private void returnOffering()
    {
        if (offering <= 0 || !(level instanceof ServerLevel))
            return;
        for (var store : RelayNetwork.storesWithRoomOfReceiver(level, worldPosition, EssenceRegistry.OFFERING).values())
        {
            offering -= store.receive(EssenceRegistry.OFFERING, Math.min(offering, store.spaceFor(EssenceRegistry.OFFERING)));
            if (offering <= 0)
                break;
        }
        offering = 0;
    }

    private void playParticleEffects()
    {
        if (!repairing)
            return;

        var end = AltarStreams.altarTop(getBlockPos());
        if (!consumingPillarPos.equals(BlockPos.ZERO) && itemStream != null)
        {
            for (int index = 0; index < 3; index++)
                getLevel().addParticle(new AltarItemParticleEffect(cachedToConsume, itemStream[0], itemStream[1]),
                        consumingPillarPos.getX() + 0.5, consumingPillarPos.getY() + 1 + 4 / 16D, consumingPillarPos.getZ() + 0.5,
                        end.x(), end.y(), end.z());
        }
        else if ((hoardFed || offering >= OfferingHarvest.PRICE_PER_POINT) && !tool.isEmpty())
        {
            for (int index = 0; index < OFFERING_MOTES_PER_TICK; index++)
                spawnOfferingMote(end);
        }
    }

    /**
     * A mote of the Offering being spent curls up out of the altar into the tool: from low beside the altar, half around it, and in from above.
     */
    private void spawnOfferingMote(Vector3f end)
    {
        var random = getLevel().getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double turn = (random.nextBoolean() ? 1 : -1) * Math.PI;
        var center = Vec3.atCenterOf(getBlockPos());
        var first = aroundAltar(center, angle + turn * 0.4, OFFERING_SWING_RADIUS, OFFERING_SWING_HEIGHT);
        var second = aroundAltar(center, angle + turn * 0.8, OFFERING_INNER_RADIUS, OFFERING_INNER_HEIGHT);
        var start = aroundAltar(center, angle, OFFERING_START_RADIUS, OFFERING_START_HEIGHT);
        getLevel().addParticle(new OfferingStreamParticleEffect(first, second), start.x(), start.y(), start.z(), end.x(), end.y(), end.z());
    }

    private static Vector3f aroundAltar(Vec3 center, double angle, double radius, double height)
    {
        return new Vector3f((float) (center.x() + Math.cos(angle) * radius), (float) (center.y() - 0.5 + height), (float) (center.z() + Math.sin(angle) * radius));
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        tool = tag.read("tool", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        repairing = tag.getBooleanOr("repairing", false);
        consumeProgress = tag.getIntOr("consumeProgress", 0);
        offering = Math.max(0, tag.getIntOr("offering", 0));
        gulpProgress = tag.getIntOr("gulpProgress", 0);
        mender = tag.read("mender", UUIDUtil.CODEC).orElse(null);
        hoardFed = tag.getBooleanOr("hoardFed", false);
        cachedToConsume = tag.read("cachedToConsume", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);

        var previousPillar = consumingPillarPos;
        consumingPillarPos = BlockPos.of(tag.getLongOr("consumingPillarPos", BlockPos.ZERO.asLong()));

        if (isClient())
        {
            if (!consumingPillarPos.equals(previousPillar))
                itemStream = consumingPillarPos.equals(BlockPos.ZERO) ? null : streamFrom(new Vector3f(consumingPillarPos.getX() + 0.5F,
                        consumingPillarPos.getY() + 1 + 4 / 16F, consumingPillarPos.getZ() + 0.5F));
        }
    }

    private Vector3f[] streamFrom(Vector3f start)
    {
        return AltarStreams.controlPoints(getLevel().getRandom(), start, AltarStreams.altarTop(getBlockPos()));
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);

        tag.store("tool", ItemStack.OPTIONAL_CODEC, tool);
        tag.putBoolean("repairing", repairing);
        tag.putInt("consumeProgress", consumeProgress);
        tag.putInt("offering", offering);
        tag.putInt("gulpProgress", gulpProgress);
        if (mender != null)
            tag.store("mender", UUIDUtil.CODEC, mender);
        tag.putBoolean("hoardFed", hoardFed);
        tag.store("cachedToConsume", ItemStack.OPTIONAL_CODEC, cachedToConsume);
        tag.putLong("consumingPillarPos", consumingPillarPos.asLong());
    }
}
