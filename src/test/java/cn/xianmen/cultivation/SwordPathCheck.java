package cn.xianmen.cultivation;

/*
 * Integration checklist for the headless assertions in Check.swordPath().
 * Use an unobstructed lane and a cow and a sheep with boosted health at 8 and 16 blocks.
 * Record caster first/third person and a tracking client, with both main arms.
 * Align frames on chant start. Check a single blade at the hand, charge at 8,
 * launch at 14, arrival at 17, cuts at 20/25, thrust at 30 and cleanup at 36.
 * Move the near mob sideways after release. Only it should take the three hits.
 * Repeat with a solid wall before release (no lock), then between hits (visuals only).
 * Turn immediately on F, miss entirely, and try PvP disabled and friendly fire off.
 * Check sword_impact loaded, opposite jade cuts and golden thrust only on confirmed hits.
 * Check an unrelated damage cooldown between cuts is respected.
 * Kill the near mob after hit one and check that the far mob remains unharmed.
 */
