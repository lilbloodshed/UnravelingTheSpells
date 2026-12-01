package org.holy.unraveling_spells.util;

import net.minecraft.world.entity.player.Player;

public final class ExperienceUtils {
    public record XpCostBreakdown(int levels, int points) {
    }

    private ExperienceUtils() {
    }

    public static int getCurrentExperiencePoints(Player player) {
        int level = Math.max(0, player.experienceLevel);
        long experience = experienceToReachLevel(level);
        int nextLevelCost = experienceToNextLevel(level);
        experience += (int) (Math.max(0.0f, Math.min(1.0f, player.experienceProgress)) * nextLevelCost);

        return (int) Math.min(Integer.MAX_VALUE, experience);
    }

    public static XpCostBreakdown getCostBreakdown(Player player, int cost) {
        int level = Math.max(0, player.experienceLevel);
        long currentExperience = getCurrentExperiencePoints(player);
        long remainingCost = Math.max(0, cost);
        int levels = 0;

        while (level > 0 && remainingCost > 0) {
            long experienceAtPreviousLevel = experienceToReachLevel(level - 1);
            long pointsToDropLevel = currentExperience - experienceAtPreviousLevel;
            if (remainingCost < pointsToDropLevel) break;

            remainingCost -= pointsToDropLevel;
            currentExperience = experienceAtPreviousLevel;
            level--;
            levels++;
        }

        return new XpCostBreakdown(levels, (int) Math.min(Integer.MAX_VALUE, remainingCost));
    }

    private static long experienceToReachLevel(int level) {
        if (level <= 15) {
            return (long) level * level + 6L * level;
        }

        long experienceAtLevel15 = 15L * 15L + 6L * 15L;
        if (level <= 30) {
            long levelsAbove15 = level - 15L;
            return experienceAtLevel15 + 37L * levelsAbove15 + 5L * levelsAbove15 * (levelsAbove15 - 1L) / 2L;
        }

        long levelsAbove30 = level - 30L;
        long experienceAtLevel30 = experienceAtLevel15 + 37L * 15L + 5L * 15L * 14L / 2L;

        return experienceAtLevel30 + 112L * levelsAbove30 + 9L * levelsAbove30 * (levelsAbove30 - 1L) / 2L;
    }

    private static int experienceToNextLevel(int level) {
        if (level >= 30) {
            return 112 + (level - 30) * 9;
        }
        if (level >= 15) {
            return 37 + (level - 15) * 5;
        }
        return 7 + level * 2;
    }
}
