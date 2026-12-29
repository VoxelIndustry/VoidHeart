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
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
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
        // The anvil menu and a falling anvil's blow both go by this tag
        var anvils = builder(BlockTags.ANVIL).setReplace(false);
        for (var anvil : java.util.List.of(VoidHeartBlocks.ARROGANT_IRON_ANVIL, VoidHeartBlocks.CHIPPED_ARROGANT_IRON_ANVIL, VoidHeartBlocks.DAMAGED_ARROGANT_IRON_ANVIL,
                VoidHeartBlocks.SEETHING_STEEL_ANVIL, VoidHeartBlocks.CHIPPED_SEETHING_STEEL_ANVIL, VoidHeartBlocks.DAMAGED_SEETHING_STEEL_ANVIL))
            anvils.add(anvil.builtInRegistryHolder().key());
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
        // The palatine halls' glass and light strips break to any tool and drop by hand, but a pickaxe takes them fastest
        for (var glass : java.util.List.of(net.voxelindustry.voidheart.common.content.palatine.PalatineContent.GLASS,
                net.voxelindustry.voidheart.common.content.palatine.PalatineContent.CONDUIT,
                net.voxelindustry.voidheart.common.content.palatine.PalatineContent.LIGHT,
                net.voxelindustry.voidheart.common.content.palatine.PalatineContent.LIGHT_DARK))
            pickaxeMineable.add(glass.builtInRegistryHolder().key());
        // The Geode Reliquary's crystal and glass come away fastest to a pickaxe, as amethyst does
        for (var crystal : java.util.List.of(net.voxelindustry.voidheart.common.content.geode.GeodeContent.GEODE_CLUSTER,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.RESONANT_CRYSTAL,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.SINGING_CRYSTAL,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CRYSTAL_SPIKES,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CANOPY_GLASS,
                net.voxelindustry.voidheart.common.content.geode.GeodeContent.CANOPY_GLASS_PANE))
            pickaxeMineable.add(crystal.builtInRegistryHolder().key());
        pickaxeMineable.add(net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.LEADED_GLASS.builtInRegistryHolder().key());
        pickaxeMineable.add(net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.LEADED_GLASS_PANE.builtInRegistryHolder().key());
        for (var window : net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass.ALL)
            pickaxeMineable.add(net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.window(window).builtInRegistryHolder().key());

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
        for (var block : net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.bundles())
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

        // What a Suitor carries the pollen of: what somebody grows or a land is known by, no grass
        builder(net.voxelindustry.voidheart.common.invasion.overgrowth.Suitors.POLLEN)
                .addOptionalTag(BlockTags.FLOWERS)
                .addOptionalTag(BlockTags.SAPLINGS)
                .addOptionalTag(BlockTags.LEAVES)
                .addOptionalTag(BlockTags.CROPS)
                .addOptionalTag(BlockTags.BEE_GROWABLES)
                .add(Blocks.CACTUS.builtInRegistryHolder().key())
                .add(Blocks.SUGAR_CANE.builtInRegistryHolder().key())
                .add(Blocks.BAMBOO.builtInRegistryHolder().key())
                .add(Blocks.PUMPKIN.builtInRegistryHolder().key())
                .add(Blocks.MELON.builtInRegistryHolder().key())
                .add(Blocks.LILY_PAD.builtInRegistryHolder().key());

        var aspectStillness = builder(VoidHeartTags.ASPECT_STILLNESS_TAG)
                .setReplace(false);
        aspectStillness.add(Blocks.WATER.builtInRegistryHolder().key());

        var aspectFiery = builder(VoidHeartTags.ASPECT_FIERY_TAG)
                .setReplace(false);
        aspectFiery.add(Blocks.LAVA.builtInRegistryHolder().key());

        EnergyDatagen.tags(this::builder);

        // Heightmaps only see blocks in this tag since 26.3, so every solid block of ours is swept in below: a breach's flesh,
        // the seared ground that replaces the overworld's surface, the Shores' land
        var motion = builder(BlockTags.BLOCKS_MOTION_NO_LEAVES).setReplace(false);
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false).add(InvasionContent.HARVESTED_GROUND.builtInRegistryHolder().key());
        // The Underway's ribs, plate, pillars, gates, shutters, hatches and armoured doors, off which a Gunlayer banks its rounds
        var ricochets = builder(VoidHeartTags.RICOCHETS);
        for (var block : java.util.List.of(VoidHeartBlocks.UNDERWAY_ARMOUR, VoidHeartBlocks.UNDERWAY_HAZARD_ARMOUR, VoidHeartBlocks.UNDERWAY_BLAST_GATE,
                VoidHeartBlocks.UNDERWAY_SHUTTER, VoidHeartBlocks.UNDERWAY_HATCH, VoidHeartBlocks.UNDERWAY_DOOR, VoidHeartBlocks.UNDERWAY_SURGE_DOOR))
            ricochets.add(block.builtInRegistryHolder().key());
        // The void's stone and masonry, the dungeons', the Daedalus' and the Underway's, which an Earth creature mends on
        // What a glebe grows on with no Trellis near: the land's own soil and stone, never anything built or the void's own stone. Sandstone, terracotta and snow lie in deserts, badlands and slopes;
        // cobblestone and packed mud are left out as mostly laid by hand. Vanilla's tags are
        // only known to datagen as optional references
        var glebeGround = builder(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_GROUND)
                .addOptionalTag(BlockTags.SUBSTRATE_OVERWORLD)
                .addOptionalTag(BlockTags.BASE_STONE_OVERWORLD)
                .addOptionalTag(BlockTags.BASE_STONE_NETHER)
                .addOptionalTag(BlockTags.SAND)
                .addOptionalTag(BlockTags.NYLIUM);
        for (var block : java.util.List.of(net.minecraft.world.level.block.Blocks.GRAVEL, net.minecraft.world.level.block.Blocks.CLAY,
                net.minecraft.world.level.block.Blocks.MUD, net.minecraft.world.level.block.Blocks.MOSS_BLOCK, net.minecraft.world.level.block.Blocks.PALE_MOSS_BLOCK,
                net.minecraft.world.level.block.Blocks.CALCITE, net.minecraft.world.level.block.Blocks.DRIPSTONE_BLOCK, net.minecraft.world.level.block.Blocks.SNOW_BLOCK,
                net.minecraft.world.level.block.Blocks.SANDSTONE, net.minecraft.world.level.block.Blocks.RED_SANDSTONE, net.minecraft.world.level.block.Blocks.END_STONE,
                net.minecraft.world.level.block.Blocks.SOUL_SAND, net.minecraft.world.level.block.Blocks.SOUL_SOIL, net.minecraft.world.level.block.Blocks.TERRACOTTA))
            glebeGround.add(block.builtInRegistryHolder().key());
        // Soil still, whatever runs through it, so what a root feeds can grow over it
        glebeGround.add(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_ROOT.builtInRegistryHolder().key());
        // So that the field under a crop it took is a field still once it goes
        builder(BlockTags.MAINTAINS_FARMLAND).setReplace(false).add(net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures.VERDURE.builtInRegistryHolder().key());
        var earthGround = builder(VoidHeartTags.EARTH_GROUND);
        var masonry = java.util.regex.Pattern.compile("voidstone|rock|ashlar|flagstone|concrete|marble|sandstone|stone|brick|tile|plaster");
        var notGround = java.util.regex.Pattern.compile("bookshelf|creative|lamp|glass|door|ore$|button|pressure|ley_stone$|tally_stone|mosaic");
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.listElements()
                .filter(holder -> holder.key().identifier().getNamespace().equals(VoidHeart.MODID))
                .filter(holder -> masonry.matcher(holder.key().identifier().getPath()).find() && !notGround.matcher(holder.key().identifier().getPath()).find())
                .forEach(holder -> earthGround.add(holder.key()));
        // The Writhing's living stone; the dead eldritch stone in its walls holds nothing
        var engulfing = builder(VoidHeartTags.ENGULFING);
        for (var block : java.util.List.of(VoidHeartBlocks.VOIDSTONE_WRITHING, VoidHeartBlocks.VOIDSTONE_WRITHING_BLOSSOM, VoidHeartBlocks.VOIDSTONE_WRITHING_MAW,
                VoidHeartBlocks.INGROWN_RIDGE))
            engulfing.add(block.builtInRegistryHolder().key());
        // Salt Pits: salt bars a wraith's way through walls, timber and carts come away to an axe, spilled ore to a shovel
        var wraithProof = builder(SaltPitsContent.WRAITH_PROOF).setReplace(false);
        for (var block : java.util.List.of(SaltPitsContent.ROCK_SALT, SaltPitsContent.SALT_BRICKS, SaltPitsContent.SALT_BRICK_STAIRS, SaltPitsContent.SALT_BRICK_SLAB,
                SaltPitsContent.SALT_BRICK_WALL, SaltPitsContent.CUT_SALT, SaltPitsContent.CARVED_SALT, SaltPitsContent.SALT_PILLAR, SaltPitsContent.SALT_GLOW,
                SaltPitsContent.FIREDAMP_SEEP))
            wraithProof.add(block.builtInRegistryHolder().key());
        var axe = builder(BlockTags.MINEABLE_WITH_AXE).setReplace(false);
        for (var block : java.util.List.of(SaltPitsContent.ROTTEN_TIMBER, SaltPitsContent.ORE_CART, SaltPitsContent.CART_WRECK))
            axe.add(block.builtInRegistryHolder().key());
        axe.add(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_THICKET.builtInRegistryHolder().key());
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false).add(SaltPitsContent.SPILLED_ORE.builtInRegistryHolder().key());
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false).add(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_ROOT.builtInRegistryHolder().key());
        // The Shores: sand and ash to a shovel, glass fastest to a pickaxe though any tool breaks it, and all of it ground heightmaps stand on
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false)
                .add(ShoresContent.BONE_SAND.builtInRegistryHolder().key())
                .add(ShoresContent.ASH_SOIL.builtInRegistryHolder().key())
                .add(ShoresContent.TRODDEN_ASH.builtInRegistryHolder().key())
                .add(ShoresContent.TARN_CRUST.builtInRegistryHolder().key());
        pickaxeMineable.add(ShoresContent.BLACK_GLASS.builtInRegistryHolder().key());
        pickaxeMineable.add(ShoresContent.TIDE_GLASS.builtInRegistryHolder().key());
        pickaxeMineable.add(ShoresContent.TIDE_GLASS_PANE.builtInRegistryHolder().key());
        axeMineable.add(ShoresContent.SURVEY_STAKE.builtInRegistryHolder().key());
        // Since 26.3 blocks_motion is a tag, not a property: every solid block of ours must be in it, or suffocation,
        // teleport targets, rain, snow and heightmaps pass through it. A block counts if any of its states is solid, not only
        // its default, and a dynamic shape is never solid by state, so the sinking sand is named
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.listElements()
                .filter(holder -> holder.key().identifier().getNamespace().equals(VoidHeart.MODID))
                .filter(holder -> holder.value() == VoidHeartBlocks.SINKING_SAND
                        || holder.value().getStateDefinition().getPossibleStates().stream().anyMatch(net.minecraft.world.level.block.state.BlockState::isSolid))
                .forEach(holder -> motion.add(holder.key()));
        pickaxeMineable.add(SaltPitsContent.SALT_CHANDELIER.builtInRegistryHolder().key());
        var hoe = builder(BlockTags.MINEABLE_WITH_HOE).setReplace(false);
        for (var block : java.util.List.of(InvasionContent.BREACH_FLESH, InvasionContent.BREACH_MEMBRANE, InvasionContent.BREACH_BLOAT, InvasionContent.RIB_SINEW,
                InvasionContent.BREACH_TENTACLE, InvasionContent.BREACH_VEIN, InvasionContent.BREACH_PUSTULE, InvasionContent.FLESH_NEXUS,
                InvasionContent.BREACH_CAPILLARY, InvasionContent.BREACH_ARTERY, InvasionContent.BREACH_ARTERY_DRAPE, InvasionContent.SEVERED_TISSUE))
            hoe.add(block.builtInRegistryHolder().key());
        for (var block : java.util.List.of(InvasionContent.BREACH_GRISTLE, InvasionContent.BREACH_BONE, InvasionContent.RIB_BONE, InvasionContent.OUTPOST_BEACON))
            pickaxeMineable.add(block.builtInRegistryHolder().key());
        // Knitted flesh is cut as flesh is, kneaded earth dug as clay is
        builder(BlockTags.MINEABLE_WITH_HOE).setReplace(false).add(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.KNITTED_FLESH_BLOCK
                .builtInRegistryHolder().key());
        builder(BlockTags.MINEABLE_WITH_SHOVEL).setReplace(false).add(net.voxelindustry.voidheart.common.content.abomination.AbominationContent
                .KNEADED_EARTH_BLOCK.builtInRegistryHolder().key());

        snowTags();
    }

    // Small heads, ornaments and spikes whose box isn't what is drawn: snow fills the whole floor and none lies on them
    private static final java.util.List<String> SNOW_ORNAMENTS = java.util.List.of(
            "void_skeleton_head", "marionette_soldier_head", "marionette_dancer_head", "marionette_jester_head",
            "small_azurium_bundle", "medium_azurium_bundle", "large_azurium_bundle",
            "small_rubrum_bundle", "medium_rubrum_bundle", "large_rubrum_bundle",
            "small_memoriam_bundle", "medium_memoriam_bundle", "large_memoriam_bundle",
            "geode_cluster", "resonant_crystal", "crystal_spikes",
            "eye_bottle", "placed_flasks", "votive_rack", "salt_ward", "gnawing_stake", "ley_ward", "broken_lancet");

    /**
     * Spirit of the Lands lets snow share a block with what stands in it. These tags only load with that mod, so they need nothing of it here.
     * Snow only lies at the foot of what is in falls_through; full_floor, bare_top and stays_under only shape that snow, so every block in them
     * is in falls_through too. Two-high spikes are plants instead, as its tall plants are.
     */
    private void snowTags()
    {
        snowTag("snowloggable/plants", "spore_puffball", "still_kelp", "pallid_coral", "violet_coral", "lumen_coral", "still_anemone",
                "giant_tube_worms", "singing_crystal", "azurium_spike");
        snowTag("snowloggable/no_snowfall", "still_kelp", "giant_tube_worms", "singing_crystal", "azurium_spike");

        var fallsThrough = new java.util.LinkedHashSet<>(java.util.List.of("void_door", "underway_door", "atelier_door", "rift_entry"));

        var fullFloor = new java.util.ArrayList<>(SNOW_ORNAMENTS);
        // Bars, hanging lamps and thin columns
        fullFloor.addAll(java.util.List.of("portcullis", "chandelier", "limelight", "ravenous_relay", "knowledge_column", "void_loom"));
        snowTag("snowloggable/full_floor", fullFloor.toArray(String[]::new));

        var bareTop = new java.util.ArrayList<>(SNOW_ORNAMENTS);
        // What shows items, or draws a render or moving parts, over its top
        bareTop.addAll(java.util.List.of("void_altar", "void_pillar", "shatter_forge", "graven_shatter_forge", "stellar_shatter_forge", "oculus_table", "mending_altar", "rune_pedestal",
                "cell_socket", "beam_focus", "void_armor_base", "conveyor", "crystal_cradle", "deep_siphon", "azurium_pylon",
                "wrought_anchor", "ley_stone", "gnawer", "beholder", "build_projector", "armillary_core", "ravenous_storage",
                "ravenous_engine", "sarcophagus"));
        // Vessels and basins, which keep snow out of them as a cauldron does
        var vessels = java.util.List.of("crucible", "alembic", "athanor", "ventricle_basin", "boundless_vessel", "blessed_cradle");
        bareTop.addAll(vessels);
        snowTag("snowloggable/bare_top", bareTop.toArray(String[]::new));
        snowTag("snowloggable/stays_under", vessels.toArray(String[]::new));

        fallsThrough.addAll(fullFloor);
        fallsThrough.addAll(bareTop);
        snowTag("snowloggable/falls_through", fallsThrough.toArray(String[]::new));

        snowTag("settles_on", "heart_cradle", "ore_cart", "large_rubrum_cell", "malignant_tormenter");
    }

    private void snowTag(String path, String... blocks)
    {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("spiritofthelands", path));
        var builder = builder(tag).setReplace(false);
        for (var name : blocks)
        {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(VoidHeart.MODID, name);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id))
                throw new IllegalStateException("No block " + id + " for snow tag " + path);
            builder.add(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK, id));
        }
    }
}
