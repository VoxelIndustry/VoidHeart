package net.voxelindustry.voidheart.common.content.palatine.quickening;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningBalance.*;

/** What grows at the Seat's foot and the way to it, registered once at startup. */
public final class QuickeningContent
{
    public static EntityType<Quickening>     QUICKENING;
    public static EntityType<QuickeningMark> MARK;
    public static EntityType<SeatGate>       GATE;

    private QuickeningContent()
    {
    }

    public static void register()
    {
        Quickenings.register();
    }

    private static ResourceKey<EntityType<?>> key(String name)
    {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name));
    }

    public static void registerEntities()
    {
        var quickening = key("quickening");
        QUICKENING = Registry.register(BuiltInRegistries.ENTITY_TYPE, quickening, EntityType.Builder.of(Quickening::new, MobCategory.MONSTER)
                .sized(WIDE, TALL)
                .eyeHeight(TALL * 0.7F)
                .clientTrackingRange(12)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(quickening));
        FabricDefaultAttributeRegistry.register(QUICKENING, Quickening.createAttributes());
        var mark = key("quickening_mark");
        MARK = Registry.register(BuiltInRegistries.ENTITY_TYPE, mark, EntityType.Builder.<QuickeningMark>of(QuickeningMark::new, MobCategory.MISC)
                .sized(1, 1)
                .clientTrackingRange(8)
                .fireImmune()
                .noSave()
                .build(mark));
        var gate = key("seat_gate");
        GATE = Registry.register(BuiltInRegistries.ENTITY_TYPE, gate, EntityType.Builder.<SeatGate>of(SeatGate::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(12)
                .fireImmune()
                .noSave()
                .build(gate));
    }
}
