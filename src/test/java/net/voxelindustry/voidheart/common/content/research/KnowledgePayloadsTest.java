package net.voxelindustry.voidheart.common.content.research;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgePayloadsTest
{
    @Test
    void snapshotCodec_carriesIncrementalEconomyAndClueState()
    {
        var research = id("research");
        var clue = id("clue");
        var discovery = id("discovery");
        var columns = new KnowledgePayloads.ColumnInfo(12, 50, 8, 2, 75, 4, 8);
        var pace = new KnowledgePayloads.PaceInfo(2, 3, 4, 1.4, 1.15, 1.01, 1.2);
        var upgrades = new KnowledgePayloads.UpgradeInfo(10, 20, 1, 10, 4, 12, 0.6, true, 3, 1.5, pace);
        var insight = new KnowledgePayloads.InsightInfo(24, 3, 0.04, 0.5, List.of(research), 7.5, Map.of(id("crown"), new Astra(4.5, 2.25, 3, 1, 8.5)));
        var sent = new KnowledgePayloads.Snapshot(15, 580, 2, 3, insight, Optional.of(research), Map.of(research, 4.25), List.of(research), List.of(),
                Map.of(clue, 1.5), columns, upgrades, List.of(), new KnowledgePayloads.FoundInfo(List.of(discovery), List.of(clue)));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);

        try
        {
            KnowledgePayloads.Snapshot.STREAM_CODEC.encode(buffer, sent);
            var received = KnowledgePayloads.Snapshot.STREAM_CODEC.decode(buffer);

            assertThat(received).isEqualTo(sent);
            assertThat(received.discovered()).containsExactly(discovery);
            assertThat(received.noticed()).containsExactly(clue);
            assertThat(received.remainingInsightCost()).isEqualTo(16.5);
            assertThat(received.astra(id("crown")).held()).isEqualTo(1);
            assertThat(received.astra(id("elsewhere"))).isEqualTo(Astra.COLD);
            assertThat(received.columns().limited()).isTrue();
            assertThat(received.columns().total()).isEqualTo(550);
            assertThat(buffer.isReadable()).isFalse();
        }
        finally
        {
            buffer.release();
        }
    }

    @Test
    void actionCodec_keepsConfirmationAndCount()
    {
        var target = Optional.of(id("research"));
        var first = new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.TOGGLE, target);
        var confirmed = new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.TOGGLE, target, true);
        var handful = new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.FEED_ASTRA, target, false, 60);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);

        try
        {
            KnowledgePayloads.Action.STREAM_CODEC.encode(buffer, first);
            KnowledgePayloads.Action.STREAM_CODEC.encode(buffer, confirmed);
            KnowledgePayloads.Action.STREAM_CODEC.encode(buffer, handful);

            var receivedFirst = KnowledgePayloads.Action.STREAM_CODEC.decode(buffer);
            assertThat(receivedFirst).isEqualTo(first);
            assertThat(receivedFirst.confirmed()).isFalse();
            assertThat(KnowledgePayloads.Action.STREAM_CODEC.decode(buffer)).isEqualTo(confirmed);
            assertThat(KnowledgePayloads.Action.STREAM_CODEC.decode(buffer)).isEqualTo(handful);
            assertThat(buffer.isReadable()).isFalse();
        }
        finally
        {
            buffer.release();
        }
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }
}
