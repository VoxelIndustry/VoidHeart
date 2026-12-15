package net.voxelindustry.voidheart.common.addon;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.api.abomination.FormDefinition;
import net.voxelindustry.voidheart.common.content.abomination.FormBehaviour;
import net.voxelindustry.voidheart.common.content.abomination.FrameForms;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * Turns an addon's {@link FormDefinition} into a frame form of the mod's.
 */
public final class AddonForms
{
    /** The id a form with no score of its own plays under, which no score file bears, so the organ writes its hymn from the seed. */
    private static final String NO_SCORE = "unscored/";

    private AddonForms()
    {
    }

    public static void register(Identifier id, FormDefinition definition)
    {
        if (!(definition.essence() instanceof EssenceType essence))
            throw new IllegalArgumentException("The frame form " + id + " draws an essence VoidHeart didn't register: " + definition.essence());
        var stats = definition.stats();
        var numbers = new FormBehaviour.Numbers(stats.health(), stats.damage(), stats.speed(), stats.armor(), stats.regen(), stats.fireTaken(),
                stats.magicTaken(), stats.physicalTaken());
        var voice = definition.voice();
        var sounds = new VoidHeartSounds.MobSounds(voice.ambient(), voice.hurt(), voice.death(), voice.step());
        var score = definition.score() != null ? definition.score() : Identifier.fromNamespaceAndPath(id.getNamespace(), NO_SCORE + id.getPath());
        FrameForms.registerAddon(id, score, new FormBehaviour()
        {
            @Override
            public EssenceType essence()
            {
                return essence;
            }

            @Override
            public Numbers numbers()
            {
                return numbers;
            }

            @Override
            public Item remains()
            {
                return definition.remains().get();
            }

            @Override
            public BlockState burst()
            {
                return definition.burst().get();
            }

            @Override
            public VoidHeartSounds.MobSounds voice()
            {
                return sounds;
            }
        });
    }
}
