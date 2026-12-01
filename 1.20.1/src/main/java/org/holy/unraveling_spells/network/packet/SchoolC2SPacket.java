package org.holy.unraveling_spells.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraft.resources.ResourceLocation;
import org.holy.unraveling_spells.capability.PlayerSchoolProvider;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SchoolGroupManager;
import org.holy.unraveling_spells.network.ModMessages;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import org.holy.unraveling_spells.util.ExperienceUtils;

import java.util.*;
import java.util.function.Supplier;

public class SchoolC2SPacket {
    private static final SchoolGroupManager SCHOOL_GROUPS = new SchoolGroupManager();
    List<ResourceLocation> schools;

    public SchoolC2SPacket(List<ResourceLocation> schools) {
        this.schools = schools;
    }

    public SchoolC2SPacket(FriendlyByteBuf buf) {
        int size = buf.readInt();
        schools = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            schools.add(ResourceLocation.parse(buf.readUtf()));
        }
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(schools.size());

        for (ResourceLocation school : schools) {
            buf.writeUtf(school.toString());
        }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();

            if (player != null) {
                player.getCapability(PlayerSchoolProvider.PLAYER_SCHOOL).ifPresent(schoolData -> {
                    Set<ResourceLocation> knownSchools = new LinkedHashSet<>(schoolData.getSchools());
                    MagicLecternMenu menu = player.containerMenu instanceof MagicLecternMenu currentMenu
                            && currentMenu.stillValid(player) ? currentMenu : null;

                    if (menu == null) {
                        syncPlayer(player, knownSchools);
                        return;
                    }

                    Set<ResourceLocation> eligibleSchools = getLearnableSchoolIds();
                    Set<ResourceLocation> knownEligibleSchools = getKnownChoices(knownSchools, eligibleSchools);

                    Set<ResourceLocation> requestedSchools = new LinkedHashSet<>(schools);
                    requestedSchools.removeAll(knownEligibleSchools);
                    Configuration.LearnType learnType = Configuration.getSchoolPriceType();

                    if (requestedSchools.isEmpty() || requestedSchools.stream().anyMatch(school -> !eligibleSchools.contains(school))) {
                        syncPlayer(player, knownSchools);
                        return;
                    }

                    int availableSchools = eligibleSchools.size();
                    int configuredLimit = Configuration.getMaxStandardSchools();
                    int schoolLimit = switch (learnType) {
                        case STANDARD -> configuredLimit == 0
                                ? availableSchools : Math.min(configuredLimit, availableSchools);
                        case XP -> !Configuration.isSchoolXpMaxSchoolsLimitEnabled() || configuredLimit == 0
                                ? availableSchools : Math.min(configuredLimit, availableSchools);
                        case POINTS -> availableSchools;
                    };

                    int remainingSchoolSlots = Math.max(0, schoolLimit - knownEligibleSchools.size());
                    boolean invalidSchoolCount = switch (learnType) {
                        case STANDARD -> requestedSchools.size() != remainingSchoolSlots;
                        case XP -> requestedSchools.size() > remainingSchoolSlots;
                        case POINTS -> false;
                    };
                    if (invalidSchoolCount) {
                        syncPlayer(player, knownSchools);
                        return;
                    }

                    if (learnType == Configuration.LearnType.XP
                            && !Configuration.isSchoolXpBulkLearningAllowed() && requestedSchools.size() != 1) {
                        syncPlayer(player, knownSchools);
                        return;
                    }

                    if (learnType == Configuration.LearnType.POINTS) {
                        int selectedPointCost = requestedSchools.stream()
                                .mapToInt(Configuration::getSchoolPointsCost)
                                .sum();
                        int maxPoints = Configuration.getMaxPoints();
                        int alreadySpentPoints = knownEligibleSchools.stream()
                                .mapToInt(Configuration::getSchoolPointsCost)
                                .sum();
                        int availablePoints = Math.max(0, maxPoints - alreadySpentPoints);
                        Set<ResourceLocation> resultingEligibleSchools = new LinkedHashSet<>(knownEligibleSchools);
                        resultingEligibleSchools.addAll(requestedSchools);
                        int remainingPoints = availablePoints - selectedPointCost;
                        boolean canSelectAnotherSchool = eligibleSchools.stream()
                                .filter(schoolId -> !resultingEligibleSchools.contains(schoolId))
                                .anyMatch(schoolId -> Configuration.getSchoolPointsCost(schoolId) <= remainingPoints);

                        if (selectedPointCost > availablePoints || (selectedPointCost != availablePoints && canSelectAnotherSchool)) {
                            syncPlayer(player, knownSchools);
                            return;
                        }
                    } else if (learnType == Configuration.LearnType.XP) {
                        if (player.experienceLevel < Configuration.getXpMinimumLevel()) {
                            syncPlayer(player, knownSchools);
                            return;
                        }

                        int xpCost;
                        try {
                            xpCost = Configuration.getSchoolXpCost(requestedSchools, knownEligibleSchools.size());
                        } catch (ArithmeticException exception) {
                            syncPlayer(player, knownSchools);
                            return;
                        }
                        if (ExperienceUtils.getCurrentExperiencePoints(player) < xpCost) {
                            syncPlayer(player, knownSchools);
                            return;
                        }
                        player.giveExperiencePoints(-xpCost);
                    }

                    schoolData.getSchools().addAll(SCHOOL_GROUPS.expandChoices(requestedSchools));
                    syncPlayer(player, schoolData.getSchools());
                });
            }
        });
        return true;
    }

    private static Set<ResourceLocation> getLearnableSchoolIds() {
        List<ResourceLocation> availableIds = SchoolRegistry.REGISTRY.get().getValues().stream()
                .map(school -> school.getId())
                .filter(schoolId -> !Configuration.isSchoolLearningDisabled(schoolId))
                .filter(schoolId -> Configuration.isEldritchSchoolLearningEnabled()
                        || !SchoolRegistry.ELDRITCH.get().getId().equals(schoolId))
                .toList();
        return new LinkedHashSet<>(SCHOOL_GROUPS.getVisibleSchoolIds(availableIds));
    }

    private static Set<ResourceLocation> getKnownChoices(Set<ResourceLocation> learnedSchoolIds, Set<ResourceLocation> eligibleChoices) {
        Set<ResourceLocation> result = new LinkedHashSet<>();
        for (ResourceLocation choiceId : eligibleChoices) {
            if (SCHOOL_GROUPS.isChoiceLearned(choiceId, learnedSchoolIds)) {
                result.add(choiceId);
            }
        }
        return result;
    }

    private static void syncPlayer(ServerPlayer player, Collection<ResourceLocation> schools) {
        ModMessages.sendToPlayer(new SchoolS2CPacket(new ArrayList<>(schools)), player);
        ModMessages.sendToPlayer(new SetTotalPlayerXPPacket(ExperienceUtils.getCurrentExperiencePoints(player)), player);
    }
}
