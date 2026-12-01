package org.holy.unraveling_spells.network.packet;

import io.netty.buffer.ByteBuf;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.capability.PlayerSchoolProvider;
import org.holy.unraveling_spells.capability.PlayerSpellProvider;
import org.holy.unraveling_spells.capability.SpellLearningHelper;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SpellConflictManager;
import org.holy.unraveling_spells.config.SpellLearnedManager;
import org.holy.unraveling_spells.network.ModMessages;

import java.util.LinkedHashMap;

public record LearnSpellPacket(BlockPos pos, int bookHandId, ResourceLocation spellId) implements CustomPacketPayload {
    private static final int MAX_HAND_ID = InteractionHand.values().length;

    public static final Type<LearnSpellPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "learn_spell"));
    public static final StreamCodec<ByteBuf, LearnSpellPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> {
                BlockPos.STREAM_CODEC.encode(buffer, packet.pos());
                ByteBufCodecs.VAR_INT.encode(buffer, packet.bookHandId());
                ResourceLocation.STREAM_CODEC.encode(buffer, packet.spellId());
            },
            buffer -> new LearnSpellPacket(
                    BlockPos.STREAM_CODEC.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ResourceLocation.STREAM_CODEC.decode(buffer)));

    public LearnSpellPacket(BlockPos pos, ResourceLocation spellId) {
        this(pos, 0, spellId);
    }

    public LearnSpellPacket(InteractionHand hand, ResourceLocation spellId) {
        this(BlockPos.ZERO, hand.ordinal() + 1, spellId);
    }

    public LearnSpellPacket {
        if (bookHandId < 0 || bookHandId > MAX_HAND_ID) {
            throw new IllegalArgumentException("Invalid book hand: " + bookHandId);
        }
    }

    public static void handle(LearnSpellPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        context.enqueueWork(() -> {
            MagicLecternMenu menu = player.containerMenu instanceof MagicLecternMenu current ? current : null;
            boolean validMenu = menu != null && menu.stillValid(player);
            if (validMenu && packet.bookHandId() == 0) {
                validMenu = !menu.isBookMenu() && menu.blockEntity != null
                        && menu.blockEntity.getBlockPos().equals(packet.pos());
            } else if (validMenu) {
                validMenu = menu.isBookMenu()
                        && menu.isBookHand(InteractionHand.values()[packet.bookHandId() - 1]);
            }

            AbstractSpell spell = SpellRegistry.getSpell(packet.spellId());
            var spellData = PlayerSpellProvider.get(player);
            if (validMenu && spell != null && spell.getSchoolType() != null && !SpellLearningHelper.isSchoolLearningDisabled(spell)
                    && !SpellLearnedManager.isSpellDefaultLearned(packet.spellId()) && (!SpellLearningHelper.isEldritchSpell(spell) || Configuration.isEldritchSchoolLearningEnabled())) {
                var schoolData = PlayerSchoolProvider.get(player);
                var learnedSpells = spellData.getSpells();
                int currentLevel = spellData.getLearnedLevel(packet.spellId());
                int nextLevel = currentLevel + 1;
                boolean byLevels = Configuration.isStudyingByLevels();
                boolean canProgress = byLevels ? nextLevel <= spell.getMaxLevel() : !spellData.isLearned(packet.spellId());
                boolean allowed = schoolData.getSchools().contains(spell.getSchoolType().getId()) && canProgress && !SpellConflictManager.hasConflict(packet.spellId(), learnedSpells);
                int cost = Math.max(1, Configuration.getSpellScrollCost(packet.spellId()));

                if (allowed && menu.consumeResources(SpellLearningHelper.isEldritchSpell(spell), cost)) {
                    if (byLevels) {
                        spellData.learnLevel(packet.spellId(), nextLevel);
                    } else {
                        spellData.addSpell(packet.spellId());
                    }
                    if (!menu.isBookMenu() && menu.blockEntity != null) {
                        player.level().playSound(null, menu.blockEntity.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.8F, 1.1F);
                    }
                }
            }

            ModMessages.sendToPlayer(new SpellS2CPacket(new LinkedHashMap<>(spellData.getLearnedLevels())), player);
            if (menu != null && menu.isBookMenu()) {
                player.containerMenu.broadcastChanges();
            }
        });
    }

    @Override
    public Type<LearnSpellPacket> type() {
        return TYPE;
    }
}
