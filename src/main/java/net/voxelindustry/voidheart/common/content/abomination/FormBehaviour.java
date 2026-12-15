package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * What an addon's form is, where the mod's own answer in switches over {@link BuiltInForm}.
 */
public interface FormBehaviour
{
    /** The essence relays feed a making of it. */
    EssenceType essence();

    /** How it bends a body's numbers. */
    Numbers numbers();

    /** What its body leaves when it dies. */
    Item remains();

    /** The block its body bursts into when it dies in its player's place. */
    BlockState burst();

    /** Its body's voice. */
    VoidHeartSounds.MobSounds voice();

    /**
     * @param health        what its most health is multiplied by
     * @param damage        what its blows are multiplied by
     * @param speed         what its speed is multiplied by
     * @param armor         armor added
     * @param regen         the share of its most health it mends a second where it stands
     * @param fireTaken     what fire's blows on it are multiplied by
     * @param magicTaken    what magic's blows on it are multiplied by
     * @param physicalTaken what other blows on it are multiplied by
     */
    record Numbers(double health, double damage, double speed, double armor, double regen, double fireTaken, double magicTaken, double physicalTaken)
    {
    }
}
