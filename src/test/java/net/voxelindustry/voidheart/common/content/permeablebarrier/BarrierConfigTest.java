package net.voxelindustry.voidheart.common.content.permeablebarrier;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.permeablebarrier.BarrierConfig.Flag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class BarrierConfigTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final UUID owner = UUID.randomUUID();

    private final Player ownerPlayer    = player(owner);
    private final Player stranger       = player(UUID.randomUUID());
    private final Mob    zombie         = mock(Mob.class, withSettings().extraInterfaces(Enemy.class));
    private final Mob    cow            = mock(Mob.class);

    private static Player player(UUID id)
    {
        var player = mock(Player.class);
        when(player.getUUID()).thenReturn(id);
        return player;
    }

    private BarrierConfig configured(Flag... flags)
    {
        var config = BarrierConfig.ownedBy(owner).toggle(Flag.ALLIES).withAppearance(Optional.of(mock(BlockState.class)));
        for (var flag : flags)
            config = config.toggle(flag);
        return config;
    }

    @Test
    void isSolidFor_givenUnconfigured_thenShouldBeOpenForAll()
    {
        var config = BarrierConfig.ownedBy(owner);

        assertThat(config.isSolidFor(ownerPlayer, false)).isFalse();
        assertThat(config.isSolidFor(zombie, true)).isFalse();
    }

    @Test
    void isSolidFor_givenDrawbridge_thenShouldOnlyHoldAllies()
    {
        var config = configured(Flag.ALLIES);

        assertThat(config.isSolidFor(ownerPlayer, false)).isTrue();
        assertThat(config.isSolidFor(stranger, false)).isFalse();
        assertThat(config.isSolidFor(zombie, false)).isFalse();
    }

    @Test
    void isSolidFor_givenTheOwnersCovenantMate_thenShouldCountAsAllyUntilTheyLeave()
    {
        var config = configured(Flag.ALLIES);
        // A player's own client knows their mates; here the stranger's client is told the owner is one
        Allies.setClientMates(List.of(owner));
        try
        {
            assertThat(config.isSolidFor(stranger, false)).isTrue();

            Allies.setClientMates(List.of());
            assertThat(config.isSolidFor(stranger, false)).isFalse();
        }
        finally
        {
            Allies.setClientMates(List.of());
        }
    }

    @Test
    void isSolidFor_givenLeverWallTrap_thenShouldOnlyHoldMobsWhilePowered()
    {
        var config = configured(Flag.PEACEFUL_MOBS, Flag.HOSTILE_MOBS, Flag.REDSTONE);

        assertThat(config.isSolidFor(zombie, false)).isFalse();
        assertThat(config.isSolidFor(ownerPlayer, false)).isFalse();

        assertThat(config.isSolidFor(zombie, true)).isTrue();
        assertThat(config.isSolidFor(cow, true)).isTrue();
        assertThat(config.isSolidFor(ownerPlayer, true)).isFalse();
    }

    @Test
    void isSolidFor_givenOubliette_thenShouldOnlyOpenForHostilesWhilePowered()
    {
        var config = configured(Flag.HOSTILE_MOBS, Flag.REDSTONE, Flag.INVERTED);

        assertThat(config.isSolidFor(zombie, false)).isTrue();
        assertThat(config.isSolidFor(stranger, false)).isTrue();

        assertThat(config.isSolidFor(zombie, true)).isFalse();
        assertThat(config.isSolidFor(cow, true)).isTrue();
        assertThat(config.isSolidFor(stranger, true)).isTrue();
    }

    @Test
    void isSolidFor_givenNoFilterInvertedRedstone_thenShouldOpenForEveryoneWhilePowered()
    {
        var config = configured(Flag.INVERTED, Flag.REDSTONE);

        assertThat(config.isSolidFor(ownerPlayer, false)).isTrue();
        assertThat(config.isSolidFor(zombie, false)).isTrue();

        assertThat(config.isSolidFor(ownerPlayer, true)).isFalse();
        assertThat(config.isSolidFor(stranger, true)).isFalse();
        assertThat(config.isSolidFor(zombie, true)).isFalse();
    }

    @Test
    void isSolidFor_givenNoFilterRedstone_thenShouldCloseForEveryoneWhilePowered()
    {
        var config = configured(Flag.REDSTONE);

        assertThat(config.isSolidFor(stranger, false)).isFalse();
        assertThat(config.isSolidFor(stranger, true)).isTrue();
        assertThat(config.isSolidFor(cow, true)).isTrue();
    }

    @Test
    void merge_givenOnlyBlankBlocks_thenShouldBeEmpty()
    {
        assertThat(BarrierConfig.merge(Map.of())).isEmpty();
    }

    @Test
    void merge_givenConfiguredAndUnconfigured_thenShouldKeepConfiguredSettings()
    {
        var configured = configured(Flag.HOSTILE_MOBS, Flag.REDSTONE);
        var sigil = BarrierConfig.ownedBy(owner);

        var merged = BarrierConfig.merge(Map.of(configured, 2, sigil, 40));

        assertThat(merged).contains(configured);
    }

    @Test
    void merge_givenTwoConfigured_thenLargestShouldWinWithItsOwner()
    {
        var otherOwner = UUID.randomUUID();
        var large = configured(Flag.ALLIES);
        var small = new BarrierConfig(Optional.of(otherOwner), large.appearance(), Flag.INVERTED.mask());

        var merged = BarrierConfig.merge(Map.of(large, 10, small, 3)).orElseThrow();

        assertThat(merged.owner()).contains(owner);
        assertThat(merged.flags()).isEqualTo(large.flags());
    }

    @Test
    void codec_givenASaveWithOldAllyLists_thenShouldLoadWithoutThem()
    {
        var saved = new net.minecraft.nbt.CompoundTag();
        saved.store("owner", net.minecraft.core.UUIDUtil.CODEC, owner);
        saved.putString("ownerTeam", "red");
        var others = new net.minecraft.nbt.ListTag();
        var other = new net.minecraft.nbt.CompoundTag();
        other.store("id", net.minecraft.core.UUIDUtil.CODEC, UUID.randomUUID());
        other.putString("name", "Friend");
        others.add(other);
        saved.put("coOwners", others);
        saved.putInt("flags", Flag.ALLIES.mask());

        var loaded = BarrierConfig.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded).isEqualTo(BarrierConfig.ownedBy(owner));
    }

    @Test
    void codec_givenAppearance_thenShouldRoundTrip()
    {
        var config = BarrierConfig.ownedBy(owner)
                .withAppearance(Optional.of(Blocks.STONE.defaultBlockState()))
                .toggle(Flag.REDSTONE);

        var encoded = BarrierConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
        var decoded = BarrierConfig.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        assertThat(decoded).isEqualTo(config);
    }

    @Test
    void isSolidFor_givenNoEntity_thenShouldFollowInactiveState()
    {
        assertThat(configured(Flag.HOSTILE_MOBS).isSolidFor(null, true)).isFalse();
        assertThat(configured(Flag.HOSTILE_MOBS, Flag.INVERTED).isSolidFor(null, true)).isTrue();
    }
}
