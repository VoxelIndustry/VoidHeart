package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.BlockFamilies;
import net.minecraft.data.BlockFamily.Variant;
import net.minecraft.tags.BlockTags;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.data.VoidHeartDataGenerator;
import net.voxelindustry.voidheart.data.energy.EnergyDatagen;

import java.util.concurrent.CompletableFuture;

public class BlockTagsProvider extends FabricTagsProvider.BlockTagsProvider
{
    public BlockTagsProvider(FabricPackOutput output, CompletableFuture<Provider> registriesFuture)
    {
        super(output, registriesFuture);
    }

    @Override
    protected void addTags(Provider arg)
    {
        var pickaxeMineable = builder(BlockTags.MINEABLE_WITH_PICKAXE)
                .setReplace(false);

        var axeMineable = builder(BlockTags.MINEABLE_WITH_AXE)
                .setReplace(false)
                .add(VoidHeartBlocks.DORMANT_TREANT.builtInRegistryHolder().key());
        for (var block : java.util.List.of(MonasteryContent.GALLERY_PLANKS, MonasteryContent.GALLERY_BEAM, MonasteryContent.GALLERY_FENCE,
                MonasteryContent.ICON_PANEL, MonasteryContent.BELL_YOKE))
            axeMineable.add(block.builtInRegistryHolder().key());
        builder(BlockTags.WOODEN_FENCES).setReplace(false).add(MonasteryContent.GALLERY_FENCE.builtInRegistryHolder().key());
        builder(BlockTags.PLANKS).setReplace(false).add(MonasteryContent.GALLERY_PLANKS.builtInRegistryHolder().key());
        for (var timber : java.util.List.of(TheatreContent.STAGE_BOARDS, TheatreContent.STAGE_BOARD_STAIRS, TheatreContent.STAGE_BOARD_SLAB, TheatreContent.STAGE_TRAP,
                TheatreContent.STAGE_LIFT, TheatreContent.LIFT_WINCH, TheatreContent.FLY_TIMBER, TheatreContent.FLY_TIMBER_BEAM))
            axeMineable.add(timber.builtInRegistryHolder().key());

        // A snare's roots and its tangle are cut quickest with an axe, and a sword goes through a tangle at once
        axeMineable.add(net.voxelindustry.voidheart.common.content.forest.ForestContent.SNARE_ROOT.builtInRegistryHolder().key());
        axeMineable.add(net.voxelindustry.voidheart.common.content.forest.ForestContent.SNARE_TANGLE.builtInRegistryHolder().key());
        builder(BlockTags.SWORD_INSTANTLY_MINES)
                .setReplace(false)
                .add(net.voxelindustry.voidheart.common.content.forest.ForestContent.SNARE_TANGLE.builtInRegistryHolder().key());

        builder(BlockTags.MINEABLE_WITH_SHOVEL)
                .setReplace(false)
                .add(net.voxelindustry.voidheart.common.content.forest.ForestContent.TIDE_SPRING.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.ABYSSAL_SILT.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.LEY_SEARED_SOIL.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.LEY_SEARED_SAND.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.VOID_SAND.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.SINKING_SAND.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.CRAB_MOUND.builtInRegistryHolder().key());
        // Glass breaks to any tool, as vanilla's does, but a pickaxe takes it fastest
        for (var glass : java.util.List.of(VoidHeartBlocks.FUSED_GLASS, VoidHeartBlocks.BRITTLE_GLASS, VoidHeartBlocks.SHADOWED_GLASS))
            pickaxeMineable.add(glass.builtInRegistryHolder().key());
        // The Geode Reliquary's crystal and glass come away fastest to a pickaxe, as amethyst does
        for (var crystal : java.util.List.of(net.voxelindustry.voidheart.common.content.geode.GeodeContent.GEODE_CLUSTER,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.RESONANT_CRYSTAL,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.SINGING_CRYSTAL,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CRYSTAL_SPIKES,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CANOPY_GLASS,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CANOPY_GLASS_PANE))
            pickaxeMineable.add(crystal.builtInRegistryHolder().key());

        builder(BlockTags.MINEABLE_WITH_HOE)
                .setReplace(false)
                .add(VoidHeartBlocks.VILE_FLESH.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.VILE_FLESH_BRUISED.builtInRegistryHolder().key());

        // Water washes laid salt off the floor
        builder(BlockTags.WASHED_AWAY_BY_FLUIDS)
                .setReplace(false)
                .add(VoidHeartBlocks.SALT_WARD.builtInRegistryHolder().key());

        builder(BlockTags.ENCHANTMENT_POWER_PROVIDER)
                .setReplace(false)
                .add(VoidHeartBlocks.VOIDSTONE_BOOKSHELF.builtInRegistryHolder().key())
                .add(VoidHeartBlocks.RUINED_VOIDSTONE_BOOKSHELF.builtInRegistryHolder().key());

        var walls = builder(BlockTags.WALLS)
                .setReplace(false);

        // A railing joins the railings beside it as a fence does
        builder(BlockTags.FENCES)
                .setReplace(false)
                .add(VoidHeartBlocks.ATELIER_RAILING.builtInRegistryHolder().key());

        for (var block : VoidHeartBlocks.MINEABLE_BLOCKS)
        {
            pickaxeMineable.add(block.builtInRegistryHolder().key());
        }
        // Crystal bundles and void ice drop in the hand, as amethyst and ice do, but a pickaxe takes them fastest
        for (var block : java.util.List.of(VoidHeartBlocks.SMALL_AZURIUM_BUNDLE, VoidHeartBlocks.MEDIUM_AZURIUM_BUNDLE, VoidHeartBlocks.LARGE_AZURIUM_BUNDLE,
                VoidHeartBlocks.SMALL_RUBRUM_BUNDLE, VoidHeartBlocks.MEDIUM_RUBRUM_BUNDLE, VoidHeartBlocks.LARGE_RUBRUM_BUNDLE,
                VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE, VoidHeartBlocks.LARGE_MEMORIAM_BUNDLE,
                net.voxelindustry.voidheart.common.content.rime.RimeContent.VOID_ICE))
            pickaxeMineable.add(block.builtInRegistryHolder().key());
        // Props that drop in the hand still come away fastest to the tool their material suits
        var props = new java.util.ArrayList<net.minecraft.world.level.block.Block>();
        for (var prop : net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp.values())
            props.add(VoidHeartBlocks.daedalusProp(prop));
        for (var prop : net.voxelindustry.voidheart.common.world.underway.UnderwayProp.values())
            props.add(VoidHeartBlocks.underwayProp(prop));
        for (var prop : net.voxelindustry.voidheart.common.world.atelier.AtelierProp.values())
            props.add(net.voxelindustry.voidheart.common.content.atelier.AtelierContent.prop(prop));
        for (var prop : props)
        {
            if (prop.defaultBlockState().requiresCorrectToolForDrops() || prop.defaultDestroyTime() < 0)
                continue;
            var sound = prop.defaultBlockState().getSoundType();
            if (sound == net.minecraft.world.level.block.SoundType.WOOD)
                axeMineable.add(prop.builtInRegistryHolder().key());
            else if (sound == net.minecraft.world.level.block.SoundType.GLASS || sound == net.minecraft.world.level.block.SoundType.BONE_BLOCK)
                pickaxeMineable.add(prop.builtInRegistryHolder().key());
            else if (sound == net.minecraft.world.level.block.SoundType.SLIME_BLOCK)
                builder(BlockTags.MINEABLE_WITH_HOE).setReplace(false).add(prop.builtInRegistryHolder().key());
        }

        BlockFamilies.getAllFamilies().filter(VoidHeartDataGenerator::isVoidHeartFamily).forEachOrdered(family ->
        {
            if (family.get(Variant.WALL) != null)
                walls.add(family.get(Variant.WALL).builtInRegistryHolder().key());
        });

        var aspectStillness = builder(VoidHeartTags.ASPECT_STILLNESS_TAG)
                .setReplace(false);
        aspectStillness.add(Blocks.WATER.builtInRegistryHolder().key());

        var aspectFiery = builder(VoidHeartTags.ASPECT_FIERY_TAG)
                .setReplace(false);
        aspectFiery.add(Blocks.LAVA.builtInRegistryHolder().key());

        EnergyDatagen.tags(this::builder);

        // A breach's flesh: heightmaps only see blocks in this tag since 26.3, and the breach plans its pools on them
        var motion = builder(BlockTags.BLOCKS_MOTION_NO_LEAVES).setReplace(false);
        for (var block : java.util.List.of(InvasionContent.BREACH_FLESH, InvasionContent.BREACH_GRISTLE, InvasionContent.BREACH_BONE,
                InvasionContent.BREACH_MEMBRANE, InvasionContent.RIB_SINEW, InvasionContent.RIB_BONE, InvasionContent.BREACH_TENTACLE))
            motion.add(block.builtInRegistryHolder().key());
        // Seared ground is the overworld's surface, so rain, snow and spawning should stand on it as on the soil it replaced
        for (var block : java.util.List.of(VoidHeartBlocks.LEY_SEARED_SOIL, VoidHeartBlocks.LEY_SEARED_STONE, VoidHeartBlocks.LEY_SEARED_SAND,
                VoidHeartBlocks.LEY_VEINED_STONE))
            motion.add(block.builtInRegistryHolder().key());
        // Salt Pits: salt bars a wraith's way through walls, timber and carts come away to an axe, spilled ore to a shovel
        var wraithProof = builder(SaltPitsContent.WRAITH_PROOF).setReplace(false);
        for (var block : java.util.List.of(SaltPitsContent.ROCK_SALT, SaltPitsContent.SALT_BRICKS, SaltPitsContent.SALT_BRICK_STAIRS, SaltPitsContent.SALT_BRICK_SLAB,
                SaltPitsContent.SALT_BRICK_WALL, SaltPitsContent.CUT_SALT, SaltPitsContent.CARVED_SALT, SaltPitsContent.SALT_PILLAR, SaltPitsContent.SALT_GLOW,
                SaltPitsContent.FIREDAMP_SEEP))
            wraithProof.add(block.builtInRegistryHolder().key());
        var axe = builder(BlockTags.MINEABLE_WITH_AXE).setReplace(false);
        for (var block : java.util.List.of(SaltPitsContent.ROTTEN_TIMBER, SaltPitsContent.ORE_CART, SaltPitsContent.CART_WRECK))
            axe.add(block.builtInRegistryHolder().key());
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false).add(SaltPitsContent.SPILLED_ORE.builtInRegistryHolder().key());
        pickaxeMineable.add(SaltPitsContent.SALT_CHANDELIER.builtInRegistryHolder().key());
        var hoe = builder(BlockTags.MINEABLE_WITH_HOE).setReplace(false);
        for (var block : java.util.List.of(InvasionContent.BREACH_FLESH, InvasionContent.BREACH_MEMBRANE, InvasionContent.RIB_SINEW, InvasionContent.BREACH_TENTACLE,
                InvasionContent.BREACH_VEIN, InvasionContent.BREACH_PUSTULE, InvasionContent.FLESH_NEXUS))
            hoe.add(block.builtInRegistryHolder().key());
        for (var block : java.util.List.of(InvasionContent.BREACH_GRISTLE, InvasionContent.BREACH_BONE, InvasionContent.RIB_BONE))
            pickaxeMineable.add(block.builtInRegistryHolder().key());
    }
}
