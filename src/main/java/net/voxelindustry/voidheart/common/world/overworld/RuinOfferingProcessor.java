package net.voxelindustry.voidheart.common.world.overworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Leaves an offering on the empty pillars of an overworld ruin, rolled from {@link #LOOT} once as the ruin generates.
 * Pillars the template already furnished keep what they hold.
 */
public final class RuinOfferingProcessor implements StructureProcessor
{
    public static final RuinOfferingProcessor INSTANCE = new RuinOfferingProcessor();
    public static final MapCodec<RuinOfferingProcessor> CODEC = MapCodec.unit(() -> INSTANCE);
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/ruin_offering"));

    private RuinOfferingProcessor()
    {
    }

    @Override
    public MapCodec<RuinOfferingProcessor> codec()
    {
        return CODEC;
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos position, BlockPos referencePos,
                                                      List<StructureBlockInfo> originalBlockInfoList, List<StructureBlockInfo> processedBlockInfoList,
                                                      StructurePlaceSettings settings)
    {
        var serverLevel = level.getLevel();
        var table = serverLevel.getServer().reloadableRegistries().getLootTable(LOOT);
        var ops = serverLevel.registryAccess().createSerializationContext(NbtOps.INSTANCE);

        var processed = new ArrayList<StructureBlockInfo>(processedBlockInfoList.size());
        for (var info : processedBlockInfoList)
        {
            if (!info.state().is(VoidHeartBlocks.VOID_PILLAR) || info.nbt() == null || holds(info.nbt(), ops))
            {
                processed.add(info);
                continue;
            }

            var params = new LootParams.Builder(serverLevel)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(info.pos()))
                    .create(LootContextParamSets.CHEST);
            var offering = table.getRandomItems(params, settings.getRandom(info.pos())).stream().filter(stack -> !stack.isEmpty()).findFirst();
            if (offering.isEmpty())
            {
                processed.add(info);
                continue;
            }

            CompoundTag nbt = info.nbt().copy();
            ItemStack.CODEC.encodeStart(ops, offering.get()).result().ifPresent(tag -> nbt.put("stack", tag));
            processed.add(new StructureBlockInfo(info.pos(), info.state(), nbt));
        }
        return processed;
    }

    /**
     * Whether the template furnished this pillar. A pillar saved from the world writes an empty stack too, which is no offering.
     */
    private static boolean holds(CompoundTag nbt, net.minecraft.resources.RegistryOps<net.minecraft.nbt.Tag> ops)
    {
        var stack = nbt.get("stack");
        return stack != null && ItemStack.OPTIONAL_CODEC.parse(ops, stack).result().filter(item -> !item.isEmpty()).isPresent();
    }
}
