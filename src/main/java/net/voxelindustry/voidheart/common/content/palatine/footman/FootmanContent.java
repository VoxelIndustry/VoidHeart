package net.voxelindustry.voidheart.common.content.palatine.footman;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The foot soldiers of the palatine halls, registered once at startup. */
public final class FootmanContent
{
    public static EntityType<Footman> FOOTMAN;

    private FootmanContent()
    {
    }

    public static void register()
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "footman"));
        FOOTMAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(Footman::new, MobCategory.MONSTER)
                .sized(FootmanBalance.WIDTH, FootmanBalance.HEIGHT)
                .eyeHeight(FootmanBalance.EYES)
                .clientTrackingRange(8)
                .fireImmune()
                .build(key));
        FabricDefaultAttributeRegistry.register(FOOTMAN, Footman.createAttributes());
        FootmanFight.register();
    }
}
