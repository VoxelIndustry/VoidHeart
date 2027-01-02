package net.voxelindustry.voidheart.common.content.oculus;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Fronts;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.Optional;
import java.util.UUID;

/**
 * Every block of a table keeps a copy of the shared view, so the table survives losing any of its blocks.
 */
public class OculusTableTile extends TileBase implements IEssenceReceiver, Daylit
{
    private static final int FOLLOW_CHECK_INTERVAL = 20;

    @Getter
    private OculusView view = OculusView.DEFAULT;
    /**
     * Who placed this block, whose beholders the table looks through. Blocks placed by no one share the beholders
     * placed by no one.
     */
    @Getter
    private Optional<UUID> owner = Optional.empty();

    public OculusTableTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.OCULUS_TABLE, pos, state);
    }

    /**
     * Once a second, the table's anchor block stops following a player who left range, the dimension or the game.
     */
    public static void serverTick(Level level, BlockPos pos, BlockState state, OculusTableTile tile)
    {
        if (tile.view.follow().isEmpty() || (level.getGameTime() + pos.asLong()) % FOLLOW_CHECK_INTERVAL != 0 || !(level instanceof ServerLevel serverLevel))
            return;

        var footprint = OculusTableStructure.footprint(level, pos);
        if (footprint.isPresent() && !footprint.get().anchor().equals(pos))
            return;

        var target = serverLevel.getServer().getPlayerList().getPlayer(tile.view.follow().get());
        boolean inRange = footprint.isPresent() && target != null && target.level() == level && !target.isSpectator()
                && OculusControlPayload.horizontalDistanceSq(target, footprint.get()) <= square(VoidHeartConfig.get().oculusTableFollowRange);
        if (!inRange)
            OculusTableStructure.updateView(level, pos, view -> view.following(Optional.empty()));
    }

    private static double square(double value)
    {
        return value * value;
    }

    /**
     * Breaking any block of a table lets the memory set on it fall, and the rest of the table shows its own land again.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof net.minecraft.server.level.ServerLevel server && view.memory().isPresent())
        {
            var memory = view.memory().get();
            // Through every neighbor and past the size a table projects at, so no block of what remains keeps a copy beside the dropped bundle
            OculusTableStructure.remember(server, pos, java.util.Optional.empty());
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                OculusTableStructure.remember(server, pos.relative(direction), java.util.Optional.empty());
            net.minecraft.world.Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, memory.toStack());
        }
        // The lens falls the same way, and the rest of the table goes back to its land
        if (level instanceof net.minecraft.server.level.ServerLevel server && view.reckoning())
        {
            OculusTableStructure.updateView(server, pos, current -> current.withReckoning(false));
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                OculusTableStructure.updateView(server, pos.relative(direction), current -> current.withReckoning(false));
            net.minecraft.world.Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    new net.minecraft.world.item.ItemStack(net.voxelindustry.voidheart.common.content.works.WorksContent.MEMORIAM_LENS));
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server && view.windows())
        {
            OculusTableStructure.updateView(server, pos, current -> current.withWindows(false));
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                OculusTableStructure.updateView(server, pos.relative(direction), current -> current.withWindows(false));
            net.minecraft.world.Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    new net.minecraft.world.item.ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.TIDE_LENS));
        }
        if (level instanceof ServerLevel server && view.dominion())
        {
            Daylight.giveBack(server, pos, daylight());
            OculusTableStructure.updateView(server, pos, current -> current.withDominion(false));
            for (var direction : Direction.Plane.HORIZONTAL)
                OculusTableStructure.updateView(server, pos.relative(direction), current -> current.withDominion(false));
            Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, new ItemStack(ConquestContent.DOMINION_LENS));
        }
        super.preRemoveSideEffects(pos, state);
    }

    public void setView(OculusView view)
    {
        if (this.view.equals(view))
            return;
        this.view = view;
        setChanged();
        sync();
    }

    public void setOwner(Optional<UUID> owner)
    {
        this.owner = owner;
        setChanged();
    }

    @Override
    public Betterment betterment()
    {
        return Betterment.LENS;
    }

    /** What is set in its Dominion Lens. */
    @Override
    public int daylight()
    {
        return view.fronts().daylight();
    }

    @Override
    public void setDaylight(int daylight)
    {
        OculusTableStructure.updateView(level, worldPosition, current -> current.withFronts(current.fronts().with(daylight)));
    }

    /** With a Dominion Lens in it, relays bound to it by hand pour in the essence that draws the next world near, or in a war what its rites cost. */
    @Override
    public int spaceFor(EssenceType type)
    {
        return view.dominion() && !view.asleep() && owner.isPresent() && level instanceof ServerLevel server
                ? AdriftWorlds.room(server.getServer(), owner.get(), type, Fronts.fights(owner.get(), view.fronts())) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        if (spaceFor(type) <= 0)
            return 0;
        return AdriftWorlds.pour(((ServerLevel) level).getServer(), owner.get(), type, amount, Fronts.fights(owner.get(), view.fronts()));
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

    @Override
    public boolean linkable()
    {
        return view.dominion();
    }

    @Override
    public boolean bindsDeliberately()
    {
        return true;
    }

    @Override
    public boolean directlyFed()
    {
        return false;
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        view = nbt.read("view", OculusView.CODEC).orElse(OculusView.DEFAULT);
        owner = nbt.read("owner", UUIDUtil.CODEC);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.store("view", OculusView.CODEC, view);
        owner.ifPresent(id -> nbt.store("owner", UUIDUtil.CODEC, id));
    }
}
