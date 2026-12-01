package org.holy.unraveling_spells.network.packet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SpellLearnedManager;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public class CommonConfigS2CPacket {
    private final int maxStandardSchools;
    private final int maxPoints;
    private final boolean eldritchSchoolLearning;
    private final Set<ResourceLocation> schoolsWithoutLearning;
    private final int defaultSpellScrollCost;
    private final Map<ResourceLocation, Integer> spellScrollCosts;
    private final Set<ResourceLocation> defaultLearnedSpells;
    private final Configuration.LearnType schoolPriceType;
    private final Map<ResourceLocation, Integer> schoolPoints;
    private final int schoolXpBaseCost;
    private final double schoolXpMultiplier;
    private final double schoolXpCostGrowth;
    private final int schoolXpMinimumLevel;
    private final boolean schoolXpAllowBulkLearning;
    private final boolean schoolXpRespectMaxSchools;
    private final Map<ResourceLocation, Integer> schoolXpCosts;
    private final Map<ResourceLocation, String> uniqueSpellInfo;
    private final int magicLecternMaxStoredScrolls;
    private final int magicLecternMaxStoredManuscripts;
    private final int revealingBookMaxStoredItems;
    private final boolean isStudyingByLVLS;


    public CommonConfigS2CPacket(
            int maxStandardSchools,
            int maxPoints,
            boolean eldritchSchoolLearning,
            Set<ResourceLocation> schoolsWithoutLearning,
            int defaultSpellScrollCost,
            Map<ResourceLocation, Integer> spellScrollCosts,
            Set<ResourceLocation> defaultLearnedSpells,
            Configuration.LearnType schoolPriceType,
            Map<ResourceLocation, Integer> schoolPoints,
            int schoolXpBaseCost,
            double schoolXpMultiplier,
            double schoolXpCostGrowth,
            int schoolXpMinimumLevel,
            boolean schoolXpAllowBulkLearning,
            boolean schoolXpRespectMaxSchools,
            Map<ResourceLocation, Integer> schoolXpCosts,
            Map<ResourceLocation, String> uniqueSpellInfo,
            int magicLecternMaxStoredScrolls,
            int magicLecternMaxStoredManuscripts,
            int revealingBookMaxStoredItems,
            boolean isStudyingByLVLS) {
        this.maxStandardSchools = maxStandardSchools;
        this.maxPoints = maxPoints;
        this.eldritchSchoolLearning = eldritchSchoolLearning;
        this.schoolsWithoutLearning = new LinkedHashSet<>(schoolsWithoutLearning);
        this.defaultSpellScrollCost = defaultSpellScrollCost;
        this.spellScrollCosts = new LinkedHashMap<>(spellScrollCosts);
        this.defaultLearnedSpells = new LinkedHashSet<>(defaultLearnedSpells);
        this.schoolPriceType = schoolPriceType;
        this.schoolPoints = new LinkedHashMap<>(schoolPoints);
        this.schoolXpBaseCost = schoolXpBaseCost;
        this.schoolXpMultiplier = schoolXpMultiplier;
        this.schoolXpCostGrowth = schoolXpCostGrowth;
        this.schoolXpMinimumLevel = schoolXpMinimumLevel;
        this.schoolXpAllowBulkLearning = schoolXpAllowBulkLearning;
        this.schoolXpRespectMaxSchools = schoolXpRespectMaxSchools;
        this.schoolXpCosts = new LinkedHashMap<>(schoolXpCosts);
        this.uniqueSpellInfo = new LinkedHashMap<>(uniqueSpellInfo);
        this.magicLecternMaxStoredScrolls = magicLecternMaxStoredScrolls;
        this.magicLecternMaxStoredManuscripts = magicLecternMaxStoredManuscripts;
        this.revealingBookMaxStoredItems = revealingBookMaxStoredItems;
        this.isStudyingByLVLS = isStudyingByLVLS;
    }

    public CommonConfigS2CPacket(FriendlyByteBuf buffer) {
        maxStandardSchools = buffer.readVarInt();
        maxPoints = buffer.readVarInt();
        eldritchSchoolLearning = buffer.readBoolean();
        schoolsWithoutLearning = readResourceLocations(buffer);
        defaultSpellScrollCost = buffer.readVarInt();

        int costCount = buffer.readVarInt();
        spellScrollCosts = new LinkedHashMap<>();
        for (int i = 0; i < costCount; i++) {
            spellScrollCosts.put(
                    buffer.readResourceLocation(),
                    buffer.readVarInt()
            );
        }

        defaultLearnedSpells = readResourceLocations(buffer);
        schoolPriceType = buffer.readEnum(Configuration.LearnType.class);

        int costPointCount = buffer.readVarInt();
        schoolPoints = new LinkedHashMap<>();
        for (int i = 0; i < costPointCount; i++) {
            schoolPoints.put(
                    buffer.readResourceLocation(),
                    buffer.readVarInt()
            );
        }

        schoolXpBaseCost = buffer.readVarInt();
        schoolXpMultiplier = buffer.readDouble();
        schoolXpCostGrowth = buffer.readDouble();
        schoolXpMinimumLevel = buffer.readVarInt();
        schoolXpAllowBulkLearning = buffer.readBoolean();
        schoolXpRespectMaxSchools = buffer.readBoolean();
        schoolXpCosts = readCosts(buffer);
        uniqueSpellInfo = readTextTemplates(buffer);
        magicLecternMaxStoredScrolls = buffer.readVarInt();
        magicLecternMaxStoredManuscripts = buffer.readVarInt();
        revealingBookMaxStoredItems = buffer.readVarInt();
        isStudyingByLVLS = buffer.readBoolean();
    }

    public static CommonConfigS2CPacket fromServerConfig() {
        return new CommonConfigS2CPacket(
                Configuration.MAX_STANDARD_SCHOOLS.get(),
                Configuration.MAX_POINTS.get(),
                Configuration.ENABLE_ELDRITCH_SCHOOL_LEARNING.get(),
                Configuration.getLocalSchoolsWithoutLearning(),
                Configuration.DEFAULT_SPELL_SCROLL_COST.get(),
                Configuration.getLocalSpellScrollCosts(),
                Configuration.getLocalDefaultLearnedSpells(),
                Configuration.SCHOOLS_PRICE_TYPE.get(),
                Configuration.getLocalSchoolCosts(),
                Configuration.XP_BASE_COST.get(),
                Configuration.PRICE_XP_MULTIPLIER.get(),
                Configuration.XP_COST_GROWTH.get(),
                Configuration.XP_MINIMUM_LEVEL.get(),
                Configuration.XP_ALLOW_BULK_LEARNING.get(),
                Configuration.XP_RESPECT_MAX_SCHOOLS.get(),
                Configuration.getLocalSchoolXpCosts(),
                Configuration.getLocalUniqueSpellInfo(),
                Configuration.MAGIC_LECTERN_MAX_STORED_SCROLLS.get(),
                Configuration.MAGIC_LECTERN_MAX_STORED_ELDRITCH_MANUSCRIPTS.get(),
                Configuration.REVEALING_BOOK_MAX_STORED_ITEMS.get(),
                Configuration.IS_STUDYING_BY_LVLS.get()
        );
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(maxStandardSchools);
        buffer.writeVarInt(maxPoints);
        buffer.writeBoolean(eldritchSchoolLearning);
        writeResourceLocations(buffer, schoolsWithoutLearning);
        buffer.writeVarInt(defaultSpellScrollCost);

        buffer.writeVarInt(spellScrollCosts.size());
        for (Map.Entry<ResourceLocation, Integer> entry : spellScrollCosts.entrySet()) {
            buffer.writeResourceLocation(entry.getKey());
            buffer.writeVarInt(entry.getValue());
        }

        writeResourceLocations(buffer, defaultLearnedSpells);
        buffer.writeEnum(schoolPriceType);

        buffer.writeVarInt(schoolPoints.size());
        for (Map.Entry<ResourceLocation, Integer> entry : schoolPoints.entrySet()) {
            buffer.writeResourceLocation(entry.getKey());
            buffer.writeVarInt(entry.getValue());
        }

        buffer.writeVarInt(schoolXpBaseCost);
        buffer.writeDouble(schoolXpMultiplier);
        buffer.writeDouble(schoolXpCostGrowth);
        buffer.writeVarInt(schoolXpMinimumLevel);
        buffer.writeBoolean(schoolXpAllowBulkLearning);
        buffer.writeBoolean(schoolXpRespectMaxSchools);
        writeCosts(buffer, schoolXpCosts);
        writeTextTemplates(buffer, uniqueSpellInfo);
        buffer.writeVarInt(magicLecternMaxStoredScrolls);
        buffer.writeVarInt(magicLecternMaxStoredManuscripts);
        buffer.writeVarInt(revealingBookMaxStoredItems);
        buffer.writeBoolean(isStudyingByLVLS);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            Configuration.applyServerConfig(
                    maxStandardSchools,
                    maxPoints,
                    eldritchSchoolLearning,
                    schoolsWithoutLearning,
                    defaultSpellScrollCost,
                    spellScrollCosts,
                    schoolPriceType,
                    schoolPoints,
                    schoolXpBaseCost,
                    schoolXpMultiplier,
                    schoolXpCostGrowth,
                    schoolXpMinimumLevel,
                    schoolXpAllowBulkLearning,
                    schoolXpRespectMaxSchools,
                    schoolXpCosts,
                    uniqueSpellInfo,
                    magicLecternMaxStoredScrolls,
                    magicLecternMaxStoredManuscripts,
                    revealingBookMaxStoredItems,
                    isStudyingByLVLS
            );
            SpellLearnedManager.setDefaultLearnedSpells(defaultLearnedSpells);

            Screen currentScreen = Minecraft.getInstance().screen;
            if (currentScreen instanceof MagicLecternScreen screen) {
                screen.SyncCommonConfig();
                screen.onSyncComplete();
            }
        });
        return true;
    }

    private static Map<ResourceLocation, Integer> readCosts(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        Map<ResourceLocation, Integer> costs = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) costs.put(buffer.readResourceLocation(), buffer.readVarInt());
        return costs;
    }

    private static void writeCosts(FriendlyByteBuf buffer, Map<ResourceLocation, Integer> costs) {
        buffer.writeVarInt(costs.size());
        for (Map.Entry<ResourceLocation, Integer> entry : costs.entrySet()) {
            buffer.writeResourceLocation(entry.getKey());
            buffer.writeVarInt(entry.getValue());
        }
    }

    private static Map<ResourceLocation, String> readTextTemplates(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        Map<ResourceLocation, String> templates = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            templates.put(buffer.readResourceLocation(), buffer.readUtf(32_767));
        }
        return templates;
    }

    private static void writeTextTemplates(FriendlyByteBuf buffer, Map<ResourceLocation, String> templates) {
        buffer.writeVarInt(templates.size());
        for (Map.Entry<ResourceLocation, String> entry : templates.entrySet()) {
            buffer.writeResourceLocation(entry.getKey());
            buffer.writeUtf(entry.getValue(), 32_767);
        }
    }

    private static Set<ResourceLocation> readResourceLocations(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        Set<ResourceLocation> values = new LinkedHashSet<>();
        for (int i = 0; i < count; i++) {
            values.add(buffer.readResourceLocation());
        }
        return values;
    }

    private static void writeResourceLocations(FriendlyByteBuf buffer, Set<ResourceLocation> values) {
        buffer.writeVarInt(values.size());
        for (ResourceLocation value : values) {
            buffer.writeResourceLocation(value);
        }
    }
}
