package org.holy.unraveling_spells.network.packet;

import io.netty.buffer.ByteBuf;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.capability.PlayerSchoolProvider;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SchoolGroupManager;
import org.holy.unraveling_spells.util.ExperienceUtils;
import org.holy.unraveling_spells.network.ModMessages;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Collection;

public record SchoolC2SPacket(List<ResourceLocation> schools) implements CustomPacketPayload {
    public static final Type<SchoolC2SPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "school_c2s"));
    public static final StreamCodec<ByteBuf, SchoolC2SPacket> STREAM_CODEC = PacketCodecs.RESOURCE_LOCATION_LIST.map(SchoolC2SPacket::new, SchoolC2SPacket::schools);

    public SchoolC2SPacket {
        schools = List.copyOf(schools);
    }

    public static void handle(SchoolC2SPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;

        var schoolData = PlayerSchoolProvider.get(player);
        Set<ResourceLocation> knownSchools = new LinkedHashSet<>(schoolData.getSchools());
        MagicLecternMenu menu = player.containerMenu instanceof MagicLecternMenu current && current.stillValid(player) ? current : null;
        if (menu == null) {
            syncPlayer(player, knownSchools);
            return;
        }

        SchoolGroupManager groups = new SchoolGroupManager();
        Set<ResourceLocation> eligible = getLearnableSchoolIds(groups);
        Set<ResourceLocation> knownChoices = getKnownChoices(knownSchools, eligible, groups);
        Set<ResourceLocation> requested = new LinkedHashSet<>(packet.schools());
        if (requested.size() != packet.schools().size() || requested.isEmpty() || requested.stream().anyMatch(id -> !eligible.contains(id)
                || knownChoices.contains(id))) {
            syncPlayer(player, knownSchools);
            return;
        }

        Configuration.LearnType type = Configuration.getSchoolPriceType();
        int schoolLimit = getSchoolLimit(type, eligible.size());
        int availableSlots = Math.max(0, schoolLimit - knownChoices.size());
        boolean invalidCount = switch (type) {
            case STANDARD -> requested.size() != availableSlots;
            case XP -> requested.size() > availableSlots;
            case POINTS -> false;
        };

        if (invalidCount || (type == Configuration.LearnType.XP
                && !Configuration.XP_ALLOW_BULK_LEARNING.get() && requested.size() != 1)) {
            syncPlayer(player, knownSchools);
            return;
        }

        int xpCost = 0;
        if (type == Configuration.LearnType.POINTS && !canCompletePointsSelection(
                requested, knownChoices, eligible, groups)) {
            syncPlayer(player, knownSchools);
            return;
        }
        if (type == Configuration.LearnType.XP) {
            if (player.experienceLevel < Configuration.getXpMinimumLevel()) {
                syncPlayer(player, knownSchools);
                return;
            }
            try {
                xpCost = Configuration.getSchoolXpCost(requested, knownChoices.size());
            } catch (ArithmeticException exception) {
                syncPlayer(player, knownSchools);
                return;
            }
            if (ExperienceUtils.getCurrentExperiencePoints(player) < xpCost) {
                syncPlayer(player, knownSchools);
                return;
            }
        }

        if (xpCost > 0) player.giveExperiencePoints(-xpCost);
        schoolData.getSchools().addAll(groups.expandChoices(requested));
        syncPlayer(player, schoolData.getSchools());
    }

    private static void syncPlayer(ServerPlayer player, Collection<ResourceLocation> schools) {
        ModMessages.sendToPlayer(new SchoolS2CPacket(List.copyOf(schools)), player);
        ModMessages.sendToPlayer(new SetTotalPlayerXPPacket(ExperienceUtils.getCurrentExperiencePoints(player)), player);
    }

    private static Set<ResourceLocation> getLearnableSchoolIds(SchoolGroupManager groups) {
        List<ResourceLocation> registered = SchoolRegistry.REGISTRY.stream().map(school -> school.getId())
                .filter(id -> !Configuration.isSchoolLearningDisabled(id))
                .filter(id -> Configuration.isEldritchSchoolLearningEnabled() || !SchoolRegistry.ELDRITCH.get().getId().equals(id)).toList();
        return new LinkedHashSet<>(groups.getVisibleSchoolIds(registered));
    }

    private static Set<ResourceLocation> getKnownChoices(Set<ResourceLocation> learned, Set<ResourceLocation> eligible, SchoolGroupManager groups) {
        Set<ResourceLocation> known = new LinkedHashSet<>();
        for (ResourceLocation id : eligible) {
            if (groups.isChoiceLearned(id, learned)) known.add(id);
        }

        return known;
    }

    private static int getSchoolLimit(Configuration.LearnType type, int available) {
        int configured = Configuration.getMaxSchools();
        if (configured == 0) return available;

        return switch (type) {
            case STANDARD -> Math.min(configured, available);
            case XP -> !Configuration.isSchoolXpMaxSchoolsLimitEnabled() ? available : Math.min(configured, available);
            case POINTS -> available;
        };
    }

    private static boolean canCompletePointsSelection(Set<ResourceLocation> selected, Set<ResourceLocation> known, Set<ResourceLocation> eligible, SchoolGroupManager groups) {
        int maxPoints = Configuration.getMaxPoints();
        int spent = known.stream().mapToInt(Configuration::getSchoolPointsCost).sum();
        int selectedCost = selected.stream().mapToInt(Configuration::getSchoolPointsCost).sum();
        int available = Math.max(0, maxPoints - spent);
        if (selectedCost > available) return false;
        int remaining = available - selectedCost;
        Set<ResourceLocation> after = new LinkedHashSet<>(known);
        after.addAll(selected);
        boolean canSelectAnother = eligible.stream().filter(id -> !after.contains(id))
                .anyMatch(id -> Configuration.getSchoolPointsCost(id) <= remaining);

        return selectedCost == available || !canSelectAnother;
    }

    @Override
    public Type<SchoolC2SPacket> type() {
        return TYPE;
    }
}
