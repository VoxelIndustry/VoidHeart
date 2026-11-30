package net.voxelindustry.voidheart.common.content.recollection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Startup registrar for recollection: the corners a Boundless Memoriam is set to record between, the recording it then carries, and the projector it
 * becomes once placed, which shows the building as a ghost in front of it for an Officiant beneath to rebuild from the hoard.
 */
public final class RecollectionContent
{
    /** The research that teaches recording and projecting. */
    public static final Identifier RESEARCH  = Identifier.fromNamespaceAndPath(MODID, "recollection");
    /** The research an Officiant's owner needs for it to rebuild. */
    public static final Identifier OFFICIANTS = Identifier.fromNamespaceAndPath(MODID, "officiants");

    /**
     * The corners a memoriam is set to record between: the first, then the second once set, in one dimension.
     */
    public record Corners(ResourceKey<Level> dimension, BlockPos first, Optional<BlockPos> second)
    {
        public static final Codec<Corners> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Corners::dimension),
                BlockPos.CODEC.fieldOf("first").forGetter(Corners::first),
                BlockPos.CODEC.optionalFieldOf("second").forGetter(Corners::second)
        ).apply(instance, Corners::new));
    }

    public static DataComponentType<Corners> RECORD_CORNERS;
    public static DataComponentType<UUID>    BUILD_RECORDING;

    public static Block                                 BUILD_PROJECTOR;
    public static BlockEntityType<BuildProjectorTile>   BUILD_PROJECTOR_TILE;

    private RecollectionContent()
    {
    }

    public static void register()
    {
        RECORD_CORNERS = component("record_corners", Corners.CODEC);
        BUILD_RECORDING = component("build_recording", UUIDUtil.CODEC);

        // No item of its own: it is a Boundless Memoriam set down, and breaks back into it
        var id = Identifier.fromNamespaceAndPath(MODID, "build_projector");
        BUILD_PROJECTOR = Registry.register(BuiltInRegistries.BLOCK, id, new BuildProjectorBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_BLACK)
                .strength(1.5F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(state -> 6)));
        VoidHeartTiles.registerTile(BUILD_PROJECTOR_TILE = FabricBlockEntityTypeBuilder.create(BuildProjectorTile::new, BUILD_PROJECTOR).build(),
                "build_projector");
    }

    private static <T> DataComponentType<T> component(String name, Codec<T> codec)
    {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, name),
                DataComponentType.<T>builder()
                        .persistent(codec)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(codec))
                        .build());
    }
}
