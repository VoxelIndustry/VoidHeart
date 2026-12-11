package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AnchorChargeTest
{
    private static final UUID CROWN = new UUID(7, 11);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static GlobalPos trawler()
    {
        return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld")), new BlockPos(3, 70, -5));
    }

    /** How anchors were saved before crowns were told apart. */
    private static Codec<AnchorCharge> beforeCrowns()
    {
        return RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("trawler").forGetter(AnchorCharge::trawler),
                Codec.INT.fieldOf("serial").forGetter(AnchorCharge::serial),
                Codec.intRange(0, TrawlBalance.MAX_CONTRAVOID).optionalFieldOf("contravoid", 0).forGetter(AnchorCharge::contravoid)
        ).apply(instance, AnchorCharge::new));
    }

    @Test
    void anAnchorSavedBeforeCrownsWereToldApart_loadsWithNoCrown()
    {
        var json = beforeCrowns().encodeStart(JsonOps.INSTANCE, new AnchorCharge(trawler(), 2, 2_500)).getOrThrow();

        var loaded = AnchorCharge.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(loaded).isEqualTo(new AnchorCharge(trawler(), Optional.empty(), 2, 2_500));
    }

    @Test
    void theCrownThatMadeIt_survivesSavingAndCharging()
    {
        var made = new AnchorCharge(trawler(), Optional.of(CROWN), 1, 0).charged(TrawlBalance.MAX_CONTRAVOID);

        var json = AnchorCharge.CODEC.encodeStart(JsonOps.INSTANCE, made).getOrThrow();
        var loaded = AnchorCharge.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(loaded).isEqualTo(made);
        assertThat(loaded.crown()).contains(CROWN);
        assertThat(loaded.depth()).isEqualTo(TrawlBalance.MAX_DEPTH);
    }
}
