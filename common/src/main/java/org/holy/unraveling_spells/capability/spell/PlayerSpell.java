package org.holy.unraveling_spells.capability.spell;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.ResourceLocationException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import org.holy.unraveling_spells.common.knowledge.KnowledgeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class PlayerSpell {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlayerSpell.class);
    private final KnowledgeSet<ResourceLocation> spells = new KnowledgeSet<>();
    private final Map<ResourceLocation, Integer> spellLevels = new HashMap<>();

    public Set<ResourceLocation> getSpells() {
        return spells.values();
    }

    public boolean isLearned(ResourceLocation spellId) {
        return spells.contains(spellId);
    }

    public void copyFrom(PlayerSpell source) {
        if (source == null) {
            clear();
            return;
        }
        replaceLearnedLevels(source.getLearnedLevels());
    }

    public Map<ResourceLocation, Integer> getLearnedLevels() {
        return Map.copyOf(spellLevels);
    }

    public int getLearnedLevel(ResourceLocation spellId) {
        return spellLevels.getOrDefault(spellId, 0);
    }

    public boolean isLearnedAtLevel(ResourceLocation spellId, int requiredLevel) {
        return requiredLevel <= 0 || getLearnedLevel(spellId) >= requiredLevel;
    }

    public void learnLevel(ResourceLocation spellId, int level) {
        if (spellId == null || level <= 0) return;

        int maxLevel = getMaxLevel(spellId);
        int clampedLevel = Math.min(level, maxLevel);

        spellLevels.merge(spellId, clampedLevel, Math::max);
        spells.add(spellId);
    }

    public void replaceLearnedLevels(Map<ResourceLocation, Integer> levels) {
        clear();

        if (levels == null) return;

        levels.forEach(this::learnLevel);
    }

    public int learnNextLevel(ResourceLocation spellId) {
        if (spellId == null) return 0;

        int nextLevel = Math.min(getLearnedLevel(spellId) + 1, getMaxLevel(spellId));
        learnLevel(spellId, nextLevel);
        return getLearnedLevel(spellId);
    }

    public void addSpell(ResourceLocation spellId) {
        if (spellId != null) {
            learnLevel(spellId, getMaxLevel(spellId));
        }
    }

    public void removeSpell(ResourceLocation spellId) {
        if (spellId == null) {
            return;
        }

        spells.remove(spellId);
        spellLevels.remove(spellId);
    }

    private int getMaxLevel(ResourceLocation spellId) {
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        return spell == null ? 1 : Math.max(1, spell.getMaxLevel());
    }


    public void saveNBTData(CompoundTag nbt) {
        ListTag list = new ListTag();
        CompoundTag levels = new CompoundTag();
        for (ResourceLocation spell : spells.values()) {
            list.add(StringTag.valueOf(spell.toString()));
        }
        spellLevels.forEach((spellId, level) ->
                levels.putInt(spellId.toString(), level));
        nbt.put("PlayerSpells", list);
        nbt.put("PlayerSpellLevels", levels);
    }

    public void loadNBTData(CompoundTag nbt) {
        clear();
        boolean hasLevelData = nbt.contains("PlayerSpellLevels", CompoundTag.TAG_COMPOUND);

        // Migrate old saves only when they do not yet contain level data.
        if (!hasLevelData && nbt.contains("PlayerSpells", CompoundTag.TAG_LIST)) {
            ListTag spellList = nbt.getList("PlayerSpells", CompoundTag.TAG_STRING);

            for (int i = 0; i < spellList.size(); i++) {
                parseSpellId(spellList.getString(i)).ifPresent(this::addSpell);
            }
        }
        if (hasLevelData) {
            CompoundTag levelsTag = nbt.getCompound("PlayerSpellLevels");

            for (String key : levelsTag.getAllKeys()) {
                parseSpellId(key).ifPresent(spellId -> {
                    int level = levelsTag.getInt(key);
                    if (level > 0) {
                        learnLevel(spellId, level);
                    }
                });
            }
        }
    }

    public void clear() {
        spells.values().clear();
        spellLevels.clear();
    }

    private Optional<ResourceLocation> parseSpellId(String value) {
        try {
            return Optional.of(ResourceLocation.parse(value));
        } catch (ResourceLocationException e) {
            LOGGER.warn("Invalid spell ID in player spell data: {}", value, e);
            return Optional.empty();
        }
    }
}
