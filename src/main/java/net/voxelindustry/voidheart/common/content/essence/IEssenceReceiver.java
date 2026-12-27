package net.voxelindustry.voidheart.common.content.essence;

/**
 * Something relays route essence into, as long as it has room for an aspect: a store that holds it for later, or a machine that uses it up.
 * Stores also give it back: relays feed machines from them before drawing on collectors, and the Shatter Forge draws on them when its collectors
 * fall short.
 */
public interface IEssenceReceiver
{
    /**
     * @return amount of this aspect the receiver can still take in
     */
    int spaceFor(EssenceType type);

    /**
     * @return amount actually taken in
     */
    int receive(EssenceType type, int amount);

    int amountOf(EssenceType type);

    /**
     * @return amount actually taken out
     */
    int extract(EssenceType type, int amount);

    /**
     * Puts back essence just taken out that went nowhere, whole: a store that charges for what it lets in, or keeps a room, must not lose any of it.
     */
    default void restore(EssenceType type, int amount)
    {
        receive(type, amount);
    }

    /**
     * @return whether it holds essence for the network, so relays feed machines from it and never fill one store from another
     */
    default boolean isStore()
    {
        return false;
    }

    /**
     * @return whether it is a store set to empty itself: relays send what it holds to machines and then into other stores, never losing any, and it
     * reports no room for anything, so relays and the machines giving back never fill it
     */
    default boolean empties()
    {
        return false;
    }

    /**
     * @return room it would have for the aspect were it storing, so a store set emptying still ranks among the sources by how full it really is
     */
    default int storingSpaceFor(EssenceType type)
    {
        return spaceFor(type);
    }

    /**
     * @return what it holds its essence in, so stores opening onto one pool, such as two Aspect Folds of one pocket, are counted once
     */
    default Object essencePool()
    {
        return this;
    }

    /**
     * @return whether relays link to it, false for a block that only takes part in a receiver standing elsewhere
     */
    default boolean linkable()
    {
        return true;
    }

    /**
     * @return whether relays link to it only once a player has bound them to it by hand, as a fissure or a breach: both leak Contravoid into the
     * collectors around them, and a relay merely passing by would pour it straight back in, closing what the player meant to keep open
     */
    default boolean bindsDeliberately()
    {
        return false;
    }

    /**
     * Essence a machine has made and gives out, as a collector gives what it gathered: relays send it to machines first, then into stores. Only a
     * machine, never a store, which already gives out what it holds.
     *
     * @return amount of this aspect it has to give
     */
    default int yields(EssenceType type)
    {
        return 0;
    }

    /**
     * @return what it holds of what it yields, full or not, so relays send from the fullest first
     */
    default float yieldFill(EssenceType type)
    {
        return 0;
    }

    /**
     * Takes out essence it {@link #yields(EssenceType) yields}.
     *
     * @return amount actually taken out
     */
    default int drainYield(EssenceType type, int amount)
    {
        return 0;
    }

    /**
     * @return how many times the share of a route a machine would get it draws at once, as far as the source holds it, such as an altar under an
     * Accretion Ring
     */
    default int pull()
    {
        return 1;
    }

    /**
     * @return whether collectors and stores that see it feed it straight, with no relay between; false where taking essence is a deliberate act,
     * such as Contravoid closing a fissure, so it only takes what a relay brings
     */
    default boolean directlyFed()
    {
        return true;
    }
}
