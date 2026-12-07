package net.voxelindustry.voidheart.common.ley.anchor;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LeyAnchorStateTest
{
    private static final UUID WALKER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID STRANGER = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void reachingIsKeptPerPlayer()
    {
        var state = new LeyAnchorState();
        state.reach(WALKER, 42);

        assertThat(state.hasReached(WALKER, 42)).isTrue();
        assertThat(state.hasReached(WALKER, 43)).isFalse();
        assertThat(state.hasReached(STRANGER, 42)).isFalse();
    }

    @Test
    void reachedAnchorsSurviveASave()
    {
        var state = new LeyAnchorState();
        state.reach(WALKER, 42);
        state.awaken(7);

        var saved = LeyAnchorState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        var loaded = LeyAnchorState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.hasReached(WALKER, 42)).isTrue();
        assertThat(loaded.hasReached(STRANGER, 42)).isFalse();
        assertThat(loaded.isAwakened(7)).isTrue();
    }

    @Test
    void savesFromBeforeReachingLoadWithNothingReached()
    {
        var saved = JsonParser.parseString("{\"placed\":[{\"node\":42,\"y\":70}],\"awakened\":[42]}");
        var loaded = LeyAnchorState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.placedY(42)).hasValue(70);
        assertThat(loaded.isAwakened(42)).isTrue();
        assertThat(loaded.hasReached(WALKER, 42)).isFalse();
    }
}
