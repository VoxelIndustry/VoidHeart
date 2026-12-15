package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.energy.IVoidHolder;
import net.voxelindustry.voidheart.common.energy.PulseStruck;
import net.voxelindustry.voidheart.common.energy.grid.AzuriumPylonTile;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The pulse a failed reactor sends through its dead zone the moment it fails, like an EMP: every store of void energy in it is emptied, held,
 * socketed, in a container or carried, machines lose the work they had begun, some placed bundles foul, the nearer the likelier, and the players it
 * catches have their void-powered gear stalled a while. Only loaded chunks are struck.
 */
public final class ReactorPulse
{
    /**
     * What the pulse struck, for the arcs drawn on blocks and the sparks on players.
     *
     * @param shutDown blocks it emptied, set back or darkened
     * @param pylons   pylons and lanterns among them, which the dead zone keeps dark
     * @param fouled   bundles it fouled
     * @param stalled  players whose gear it stalled
     */
    public record Struck(List<BlockPos> shutDown, List<BlockPos> pylons, List<BlockPos> fouled, List<UUID> stalled)
    {
    }

    private ReactorPulse()
    {
    }

    public static Struck strike(ServerLevel level, ReactorScar scar)
    {
        return strike(level, scar, false);
    }

    /**
     * @param load whether to load the chunks it reaches first, for an exit scar coming out where nobody may be
     */
    public static Struck strike(ServerLevel level, ReactorScar scar, boolean load)
    {
        var shutDown = new ArrayList<BlockPos>();
        var pylons = new ArrayList<BlockPos>();
        var fouled = new ArrayList<BlockPos>();
        var stalled = new ArrayList<UUID>();
        var radius = scar.radius();
        if (radius <= 0)
            return new Struck(shutDown, pylons, fouled, stalled);

        int reach = (int) Math.ceil(radius);
        int minChunkX = (scar.x() - reach) >> 4;
        int maxChunkX = (scar.x() + reach) >> 4;
        int minChunkZ = (scar.z() - reach) >> 4;
        int maxChunkZ = (scar.z() + reach) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++)
        {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++)
            {
                var chunk = load ? level.getChunk(chunkX, chunkZ) : level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var blockEntity : List.copyOf(chunk.getBlockEntities().values()))
                {
                    var pos = blockEntity.getBlockPos();
                    if (!covers(scar, pos))
                        continue;
                    if (strikeBlockEntity(blockEntity))
                        shutDown.add(pos.immutable());
                    if (blockEntity instanceof AzuriumPylonTile)
                        pylons.add(pos.immutable());
                }
                foul(level, chunk, scar, fouled);
            }
        }

        for (var player : level.players())
        {
            if (player.isSpectator() || !covers(scar, player.blockPosition()))
                continue;
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                drain(inventory.getItem(slot));
            inventory.setChanged();
            if (ArmorWear.wearing(player))
                ArmorWear.setCharge(player, 0);
            player.addEffect(new MobEffectInstance(VoidHeartEffects.VOID_STALL, ReactorBalance.PULSE_STALL_TICKS, 0, false, false, true));
            stalled.add(player.getUUID());
        }
        var struck = new Struck(shutDown, pylons, fouled, stalled);
        ReactorPulsePayload.send(level, scar, struck);
        return struck;
    }

    private static boolean covers(ReactorScar scar, BlockPos pos)
    {
        return scar.deadCovers(pos.getX(), pos.getY(), pos.getZ(), scar.start());
    }

    /**
     * @return whether it held or did anything the pulse could take
     */
    private static boolean strikeBlockEntity(BlockEntity blockEntity)
    {
        var struck = false;
        if (blockEntity instanceof IVoidHolder holder)
        {
            struck = holder.stored() > 0 || holder.capacity() > 0;
            holder.discharge();
        }
        if (blockEntity instanceof PulseStruck machine)
        {
            machine.struckByPulse();
            struck = true;
        }
        if (blockEntity instanceof AzuriumPylonTile)
            struck = true;
        if (blockEntity instanceof Container container)
        {
            var drained = false;
            for (int slot = 0; slot < container.getContainerSize(); slot++)
                drained |= drain(container.getItem(slot));
            if (drained)
            {
                container.setChanged();
                struck = true;
            }
        }
        return struck;
    }

    /**
     * Empties a charged item: a rubrum cell, an armor frame or anything else keeping void energy on itself.
     */
    static boolean drain(ItemStack stack)
    {
        if (stack.isEmpty() || stack.getOrDefault(RubrumContent.VOID_CHARGE, 0L) <= 0)
            return false;
        if (stack.getItem() instanceof RubrumCellItem)
            RubrumCellItem.setCharge(stack, 0);
        else
            stack.set(RubrumContent.VOID_CHARGE, 0L);
        return true;
    }

    private static void foul(ServerLevel level, LevelChunk chunk, ReactorScar scar, List<BlockPos> fouled)
    {
        var radius = scar.radius();
        var sections = chunk.getSections();
        var cursor = new BlockPos.MutableBlockPos();
        for (int index = 0; index < sections.length; index++)
        {
            var section = sections[index];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof CrystalBundleBlock))
                continue;
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            if (baseY + 15 < scar.y() - radius || baseY > scar.y() + radius)
                continue;
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < 16; y++)
            {
                for (int z = 0; z < 16; z++)
                {
                    for (int x = 0; x < 16; x++)
                    {
                        var state = section.getBlockState(x, y, z);
                        if (!(state.getBlock() instanceof CrystalBundleBlock) || !state.hasProperty(CrystalBundleBlock.HABIT))
                            continue;
                        var kind = CrystalBundles.kindOfBundle(state.getBlock());
                        if (kind == null || !CrystalHabit.FOULED.takenBy(kind) || state.getValue(CrystalBundleBlock.HABIT) == CrystalHabit.FOULED)
                            continue;
                        cursor.set(baseX + x, baseY + y, baseZ + z);
                        double dx = cursor.getX() - scar.x();
                        double dy = cursor.getY() - scar.y();
                        double dz = cursor.getZ() - scar.z();
                        var chance = scar.foulChance(Math.sqrt(dx * dx + dy * dy + dz * dz));
                        if (chance <= 0 || level.getRandom().nextFloat() >= chance)
                            continue;
                        level.setBlock(cursor, state.setValue(CrystalBundleBlock.HABIT, CrystalHabit.FOULED).setValue(CrystalBundleBlock.SOAKED, 0),
                                Block.UPDATE_ALL);
                        fouled.add(cursor.immutable());
                    }
                }
            }
        }
    }
}
