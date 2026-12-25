package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskEntities;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The keepers of the palatine halls and their limbs, registered once at startup. */
public final class KeeperContent
{
    public static EntityType<Pallbearer> PALLBEARER;
    public static EntityType<Verger>     VERGER;
    public static EntityType<Nightjar>   NIGHTJAR;
    public static EntityType<Gisant>     GISANT;
    public static EntityType<Handmaiden> HANDMAIDEN;
    public static EntityType<KeeperPart> PART;

    private KeeperContent()
    {
    }

    public static void register()
    {
        var bearerKey = key("pallbearer");
        PALLBEARER = Registry.register(BuiltInRegistries.ENTITY_TYPE, bearerKey, EntityType.Builder.of(Pallbearer::new, MobCategory.MONSTER)
                .sized(PallbearerBalance.BODY_WIDTH, PallbearerBalance.BODY_HEIGHT)
                .eyeHeight((float) (PallbearerBalance.STAND_HEIGHT - PallbearerBalance.MASK_DROP))
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(bearerKey));
        FabricDefaultAttributeRegistry.register(PALLBEARER, Pallbearer.createAttributes());

        var vergerKey = key("verger");
        VERGER = Registry.register(BuiltInRegistries.ENTITY_TYPE, vergerKey, EntityType.Builder.of(Verger::new, MobCategory.MONSTER)
                .sized(VergerBalance.THICK, VergerBalance.THICK)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(vergerKey));
        FabricDefaultAttributeRegistry.register(VERGER, Verger.createAttributes());

        var jarKey = key("nightjar");
        NIGHTJAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, jarKey, EntityType.Builder.of(Nightjar::new, MobCategory.MONSTER)
                .sized(NightjarBalance.BODY, NightjarBalance.BODY)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(jarKey));
        FabricDefaultAttributeRegistry.register(NIGHTJAR, Nightjar.createAttributes());

        var gisantKey = key("gisant");
        GISANT = Registry.register(BuiltInRegistries.ENTITY_TYPE, gisantKey, EntityType.Builder.of(Gisant::new, MobCategory.MONSTER)
                .sized(GisantBalance.WIDTH, GisantBalance.HEIGHT)
                .eyeHeight((float) GisantBalance.MASK_UP + GisantBalance.MASK_SIZE / 2)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(gisantKey));
        FabricDefaultAttributeRegistry.register(GISANT, Gisant.createAttributes());
        Gisant.register();
        KeeperHearing.register();

        var maidenKey = key("handmaiden");
        HANDMAIDEN = Registry.register(BuiltInRegistries.ENTITY_TYPE, maidenKey, EntityType.Builder.of(Handmaiden::new, MobCategory.MONSTER)
                .sized(HandmaidenBalance.MASK, HandmaidenBalance.MASK)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(maidenKey));
        FabricDefaultAttributeRegistry.register(HANDMAIDEN, Handmaiden.createAttributes());

        var partKey = key("palatine_keeper_part");
        PART = Registry.register(BuiltInRegistries.ENTITY_TYPE, partKey, EntityType.Builder.<KeeperPart>of(KeeperPart::new, MobCategory.MISC)
                .sized(1, 1)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(partKey));
        MaskEntities.register();
    }

    private static ResourceKey<EntityType<?>> key(String name)
    {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name));
    }
}
