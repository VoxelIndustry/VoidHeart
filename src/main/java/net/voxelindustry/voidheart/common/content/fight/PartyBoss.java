package net.voxelindustry.voidheart.common.content.fight;

/**
 * A boss that stands up to a party: it keeps who fights it, and grows its health by a share for each player past the first.
 */
public interface PartyBoss
{
    FightParty fightParty();

    /** The share of its health it gains for each player past the first, from its balance numbers. */
    double healthPerMate();
}
