package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.content.blight.HarvestWraith;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.tags.TagAppender;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.concurrent.CompletableFuture;

import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent;
import net.voxelindustry.voidheart.common.invasion.worm.WormContent;

import static net.voxelindustry.voidheart.common.setup.VoidHeartEntities.*;

public class EntityTypeTagsProvider extends FabricTagsProvider.EntityTypeTagsProvider
{
    /** Automatons, engines, statues and things of stone, glass, wood or wreck, bones and spirits, beside the constructs' and wraiths' own tags. */
    private static final EntityType<?>[] NON_LIVING = {VOID_SKELETON, MALEFICENT_WISP, KERNACIAN_DRAGOON, KERNACIAN_MESS, CONDUCTOR, CRIER, DIVER, REGISTRAR, PENDULUM,
            ARMORED_CONVOY, SENTINEL_EYE, TURRET_CUPOLA, EMBRASURE_GUN, AUTOMATON, TRIPWIRE, TURRET_WELL, SEARCHLIGHT, MANTLET, RAM_CART, SAPPER,
            FITTER, STOKER, MARSHAL, GUNLAYER, SENTINEL_STATUE, FOREMAN, SANDCLAD, UNDERSTUDY, UNDERTOW, PEACOCK, WRECK_ENGINE, WRECKBOUND, BACKWASH,
            UNRAISED_HUSK, KEEP_BALLISTA, KEEP_TURRET, KEEP_SIEGE_RAM, WYVERN, SENESCHAL, TREANT, HARVEST_WRAITH};

    public EntityTypeTagsProvider(FabricPackOutput output, CompletableFuture<Provider> registriesFuture)
    {
        super(output, registriesFuture);
    }

    @Override
    protected void addTags(Provider registries)
    {
        builder(VoidHeartTags.MOBS)
                .addTag(VoidHeartTags.MOBS_VOID_DUNGEON)
                .addTag(VoidHeartTags.MOBS_DAEDALUS)
                .addTag(VoidHeartTags.MOBS_SANCTUM)
                .add(BuiltInRegistries.ENTITY_TYPE.getResourceKey(WormContent.JORMUNGANDR).orElseThrow())
                .add(BuiltInRegistries.ENTITY_TYPE.getResourceKey(WormContent.HEART).orElseThrow());

        tag(VoidHeartTags.MOBS_VOID_DUNGEON,
                VOID_SKELETON, VOID_GHOUL, WRAITH, WRAITH_SCARAB, WRAITH_BEAST,
                CORRUPTED_CRAB_SMALL, CORRUPTED_CRAB_MEDIUM, CORRUPTED_CRAB_LARGE, CORRUPTED_BARNACLE,
                FALLEN_NOVICE, FALLEN_ADEPT, FALLEN_ELDER,
                EYE_MAW, LARGE_EYE_MAW, ARCANE_EYE, TREANT);
        tag(VoidHeartTags.MOBS_DAEDALUS,
                STALKING_WRAITH, FALLEN_BISHOP, MALIGNANT_BOULDER, LEGIONARY, CENTURION, KERNACIAN_DRAGOON, INGROWN, CONDUCTOR, CRIER, DIVER,
                REGISTRAR, PENDULUM);
        tag(VoidHeartTags.MOBS_SANCTUM, LESSER_SHOGGOTH, VILE_FLESH_MASS);
        tag(VoidHeartTags.MOBS_PALATINE, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR, KeeperContent.GISANT, KeeperContent.HANDMAIDEN,
                FootmanContent.FOOTMAN, ForgeContent.MASTER, SeneschalContent.SENESCHAL, QuickeningContent.QUICKENING);

        tag(VoidHeartTags.MOBS_FALLEN, FALLEN_NOVICE, FALLEN_ADEPT, FALLEN_ELDER, FALLEN_BISHOP, FALLEN_GUARD, FALLEN_HALLEBARDIER, FALLEN_KNIGHT, APOSTLE, KEEP_SAPPER);
        tag(VoidHeartTags.MOBS_WRAITHS, WRAITH, STALKING_WRAITH, WRAITH_SCARAB, WRAITH_BEAST, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR, KeeperContent.GISANT, KeeperContent.HANDMAIDEN,
                net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent.FOOTMAN, SeneschalContent.SENESCHAL, ForgeContent.MASTER, QuickeningContent.QUICKENING);
        tag(VoidHeartTags.MOBS_CRABS, CORRUPTED_CRAB_SMALL, CORRUPTED_CRAB_MEDIUM, CORRUPTED_CRAB_LARGE);
        tag(VoidHeartTags.MOBS_PESTS, CORRUPTED_BARNACLE)
                .addTag(VoidHeartTags.MOBS_CRABS);
        tag(VoidHeartTags.MOBS_EYES, EYE_MAW, LARGE_EYE_MAW, ARCANE_EYE);
        tag(VoidHeartTags.MOBS_MARIONETTES, MARIONETTE_SOLDIER, MARIONETTE_DANCER, MARIONETTE_JESTER);
        tag(VoidHeartTags.MOBS_CONSTRUCTS, MALIGNANT_BOULDER, LEGIONARY, CENTURION)
                .addTag(VoidHeartTags.MOBS_MARIONETTES);
        tag(VoidHeartTags.MOBS_UNDEAD, VOID_SKELETON, VOID_GHOUL, DULLAHAN, TAKEN)
                .addTag(VoidHeartTags.MOBS_WRAITHS)
                .addTag(VoidHeartTags.MOBS_FALLEN);
        tag(VoidHeartTags.MOBS_BOSSES, APOSTLE, NUNCIO, KERNACIAN_DRAGOON, VILE_FLESH_MASS, WormContent.JORMUNGANDR, WormContent.HEART, SeneschalContent.SENESCHAL, ForgeContent.MASTER, QuickeningContent.QUICKENING);
        // The Dragoon is left out: its own hardening against each kind of blow already holds creatures off
        tag(VoidHeartTags.SHRUGS_OFF_CREATURES, INGROWN, CONDUCTOR, CRIER, DIVER, REGISTRAR, PENDULUM, DULLAHAN, KERNACIAN_MESS, VILE_FLESH_MASS,
                WormContent.JORMUNGANDR, WormContent.HEART, APOSTLE, NUNCIO, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR, KeeperContent.GISANT, KeeperContent.HANDMAIDEN,
                SeneschalContent.SENESCHAL, ForgeContent.MASTER, QuickeningContent.QUICKENING);
        // Every boss, the mod's own, vanilla's and other mods', takes a rune's pin as a brief slow
        tag(VoidHeartTags.RUNE_BOSSES, DULLAHAN, KERNACIAN_MESS, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR, KeeperContent.GISANT, KeeperContent.HANDMAIDEN)
                .addTag(VoidHeartTags.MOBS_BOSSES)
                .add(vanilla("ender_dragon"))
                .add(vanilla("wither"))
                .add(vanilla("warden"))
                .add(vanilla("elder_guardian"))
                .addOptionalTag(ConventionalEntityTypeTags.BOSSES);
        builder(VoidHeartTags.NEVER_KNEELS)
                .addTag(VoidHeartTags.RUNE_BOSSES);
        tag(VoidHeartTags.KNEELS_BRIEFLY, EntityTypes.VILLAGER, EntityTypes.WANDERING_TRADER, EntityTypes.PIGLIN);

        builder(EntityTypeTags.UNDEAD)
                .setReplace(false)
                .addTag(VoidHeartTags.MOBS_UNDEAD);
        builder(EntityTypeTags.ARTHROPOD)
                .setReplace(false)
                .addTag(VoidHeartTags.MOBS_PESTS);

        builder(VoidHeartTags.SALT_BURNED)
                .addTag(VoidHeartTags.MOBS_FALLEN);
        // A tormenter only takes the souls of common mobs with plain drops: no boss, no mob whose loot is a rare reward or bound to a structure
        // that runs out, such as the evoker's totem, no golem or villager, and none of the mod's own mobs
        tag(VoidHeartTags.TORMENTER_TAKES, EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.SKELETON,
                EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED, EntityTypes.CREEPER, EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER,
                EntityTypes.ENDERMAN, EntityTypes.ENDERMITE, EntityTypes.SILVERFISH, EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.WITCH,
                EntityTypes.PHANTOM, EntityTypes.GUARDIAN, EntityTypes.PILLAGER, EntityTypes.BLAZE, EntityTypes.GHAST, EntityTypes.ZOMBIFIED_PIGLIN,
                EntityTypes.HOGLIN, EntityTypes.ZOGLIN, EntityTypes.COW, EntityTypes.MOOSHROOM, EntityTypes.PIG, EntityTypes.SHEEP, EntityTypes.CHICKEN,
                EntityTypes.RABBIT, EntityTypes.HORSE, EntityTypes.DONKEY, EntityTypes.MULE, EntityTypes.LLAMA, EntityTypes.POLAR_BEAR,
                EntityTypes.PANDA, EntityTypes.STRIDER, EntityTypes.TURTLE, EntityTypes.SQUID, EntityTypes.GLOW_SQUID, EntityTypes.COD,
                EntityTypes.SALMON, EntityTypes.PUFFERFISH, EntityTypes.TROPICAL_FISH);

        // A pet that fights brings its share of a wave into a dungeon or district
        tag(VoidHeartTags.PETS_BRING_WAVES, EntityTypes.WOLF);
        // A Contravoid field sickens monsters, but no boss, warden, head mob or head unit, pilgrim or player's creature, so it never stands in for a fight
        tag(VoidHeartTags.RESISTS_VOID_SICKNESS, ARMORED_CONVOY, STOKER, MARSHAL, GUNLAYER, TREANT, CANTOR, FOREMAN, SENESCHAL, UNDERTOW, CAP_MOTHER, COLONY_BELL,
                AUROCHS, SANDCLAD, PENITENT, PEACOCK, UNDERSTUDY, LAMMERGEIER, WEEPER, FERRYMAN, LAMPLIGHTER, TALLYMAN, ALMONER, THURIFER, PRECENTOR, GLUTTON, GYRE, VOTARY, USHER,
                AbominationContent.SMALL_ABOMINATION, AbominationContent.MEDIUM_ABOMINATION, AbominationContent.LARGE_ABOMINATION)
                .addTag(VoidHeartTags.SHRUGS_OFF_CREATURES)
                .addTag(VoidHeartTags.RUNE_BOSSES);
        // Bosses never rise for the scythe blight
        tag(HarvestWraith.UNHARVESTABLE, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR, KeeperContent.GISANT, KeeperContent.HANDMAIDEN)
                .addTag(VoidHeartTags.MOBS_BOSSES)
                .add(vanilla("ender_dragon"))
                .add(vanilla("wither"))
                .add(vanilla("warden"))
                .add(vanilla("elder_guardian"));
        // Wraiths pass through the Writhing's walls, crawlers live on them, its warden grew out of them, and no boss or other warden is held by one
        tag(VoidHeartTags.SLIPS_WRITHING_WALLS, HARVEST_WRAITH, CORRUPTED_BARNACLE, CORRUPTED_CRAB_SMALL, CORRUPTED_CRAB_MEDIUM, CORRUPTED_CRAB_LARGE,
                KERNACIAN_DRAGOON, INGROWN, CONDUCTOR, CRIER, DIVER, REGISTRAR, PENDULUM, AbominationContent.SMALL_ABOMINATION,
                AbominationContent.MEDIUM_ABOMINATION, AbominationContent.LARGE_ABOMINATION)
                .addTag(VoidHeartTags.MOBS_WRAITHS)
                .addTag(VoidHeartTags.RUNE_BOSSES);
        // A Ravenous tool's chewing never calls a boss or the warden down on its wielder
        tag(VoidHeartTags.DEAF_TO_CHEWING).add(vanilla("warden")).add(vanilla("wither")).add(vanilla("ender_dragon")).addTag(VoidHeartTags.RUNE_BOSSES);
        // The same bosses stand fast against the spear blight's hole
        tag(ThrownBlightSpear.UNPULLABLE).addTag(HarvestWraith.UNHARVESTABLE);
        // What isn't alive takes neither Poison nor Regeneration. Vanilla's own golems and spirits are left as vanilla has them
        tag(EntityTypeTags.IGNORES_POISON_AND_REGEN, NON_LIVING)
                .setReplace(false)
                .addTag(VoidHeartTags.MOBS_CONSTRUCTS)
                .addTag(VoidHeartTags.MOBS_WRAITHS);
        // A boss is neither hurt nor mended by a potion, which would go round what its fight guards it with
        tag(VoidHeartTags.IGNORES_HEALING_AND_HARM, DULLAHAN, KERNACIAN_MESS, KeeperContent.PALLBEARER, KeeperContent.VERGER, KeeperContent.NIGHTJAR,
                KeeperContent.GISANT, KeeperContent.HANDMAIDEN, WEEPER, FERRYMAN, LAMPLIGHTER, TALLYMAN, ALMONER, THURIFER, PRECENTOR)
                .addTag(VoidHeartTags.MOBS_BOSSES);
        // Nothing without blood bleeds
        tag(VoidHeartTags.BLOODLESS, NON_LIVING)
                .addTag(VoidHeartTags.MOBS_CONSTRUCTS)
                .addTag(VoidHeartTags.MOBS_WRAITHS)
                .addOptionalTag(EntityTypeTags.SKELETONS)
                .add(vanilla("iron_golem"))
                .add(vanilla("snow_golem"))
                .add(vanilla("copper_golem"))
                .add(vanilla("creaking"))
                .add(vanilla("shulker"))
                .add(vanilla("blaze"))
                .add(vanilla("breeze"))
                .add(vanilla("vex"))
                .add(vanilla("allay"));
        // What of the void gets up as two under a blessing: creatures on foot, nothing made, no head mob or warden, and none bound to a post or a phase
        tag(net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing.BEARS_TWINS, VOID_SKELETON, VOID_GHOUL, WRAITH, STALKING_WRAITH, WRAITH_SCARAB,
                CORRUPTED_CRAB_SMALL, CORRUPTED_CRAB_MEDIUM, CORRUPTED_CRAB_LARGE, FALLEN_NOVICE, FALLEN_ADEPT, FALLEN_ELDER, FALLEN_BISHOP, FALLEN_GUARD,
                FALLEN_HALLEBARDIER, FALLEN_KNIGHT, TAKEN, GLEANER, InvasionContent.GORGER);
        // No Suitor courts a boss, anything made rather than born, or what hops and flies in a way of its own. The mod's own mobs are left out by it as well
        tag(net.voxelindustry.voidheart.common.invasion.overgrowth.Sleepwalkers.UNCOURTED)
                .addTag(HarvestWraith.UNHARVESTABLE)
                .add(vanilla("iron_golem"))
                .add(vanilla("snow_golem"))
                .add(vanilla("copper_golem"))
                .add(vanilla("slime"))
                .add(vanilla("magma_cube"))
                .add(vanilla("sulfur_cube"))
                .add(vanilla("ghast"))
                .add(vanilla("happy_ghast"))
                .add(vanilla("phantom"))
                .add(vanilla("vex"))
                .add(vanilla("allay"))
                .add(vanilla("shulker"))
                .add(vanilla("creaking"))
                .add(vanilla("breeze"))
                .add(vanilla("armor_stand"));
        // What flies into the warp spear's hole without being a projectile
        tag(ThrownBlightSpear.SWALLOWED, WRECK_DEBRIS, KICKED_BLOCK, BALLISTA_BOLT, HURLED_ANVIL);
    }

    private TagAppender<EntityType<?>> tag(TagKey<EntityType<?>> tag, EntityType<?>... types)
    {
        var appender = builder(tag);
        for (var type : types)
            appender.add(BuiltInRegistries.ENTITY_TYPE.getResourceKey(type).orElseThrow());
        return appender;
    }

    private static ResourceKey<EntityType<?>> vanilla(String name)
    {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.withDefaultNamespace(name));
    }
}
