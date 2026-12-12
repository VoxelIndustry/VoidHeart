package net.voxelindustry.voidheart.common.world.underway;

import java.util.List;

/**
 * One of the waves a section holds in reserve against a party: the machines a newcomer to the section brings, each with the post it stands at.
 * They stand up out of sight, never at generation, and are named after the fort's own units, wave by wave in the order the fort lists them.
 *
 * @param number its place among its section's waves, the first called first
 * @param units  Automatons and Mantlets, then a Fitter that only comes when the section has wrecks for it
 */
public record UnderwayWave(UnderwaySection section, int number, List<UnderwayUnit> units)
{
}
