package org.holy.unraveling_spells.network.packet;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.capability.PlayerSchoolProvider;
import org.holy.unraveling_spells.capability.PlayerSpellProvider;
import org.holy.unraveling_spells.capability.SpellLearningHelper;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SpellConflictManager;
import org.holy.unraveling_spells.config.SpellLearnedManager;
import org.holy.unraveling_spells.network.ModMessages;

import java.util.LinkedHashMap;
import java.util.function.Supplier;

public class LearnSpellPacket {
    final BlockPos pos;
    final ResourceLocation spellId;
    final InteractionHand bookHand;

    public LearnSpellPacket(BlockPos pos, ResourceLocation spellId) {
        this.pos = pos;
        this.spellId = spellId;
        this.bookHand = null;
    }

    public LearnSpellPacket(InteractionHand hand, ResourceLocation spellId) {
        this.pos = BlockPos.ZERO;
        this.spellId = spellId;
        this.bookHand = hand;
    }

    public static void encode(LearnSpellPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.bookHand != null);
        if (packet.bookHand != null) buffer.writeEnum(packet.bookHand);
        else buffer.writeBlockPos(packet.pos);
        buffer.writeResourceLocation(packet.spellId);
    }

    public static LearnSpellPacket decode(FriendlyByteBuf buffer) {
        boolean book = buffer.readBoolean();
        if (book) {
            return new LearnSpellPacket(buffer.readEnum(InteractionHand.class), buffer.readResourceLocation());
        }
        return new LearnSpellPacket(buffer.readBlockPos(), buffer.readResourceLocation());
    }

    public static void handle(LearnSpellPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();

        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;

            AbstractSpell spell = SpellRegistry.getSpell(packet.spellId);
            MagicLecternMenu menu = player.containerMenu instanceof MagicLecternMenu currentMenu ? currentMenu : null;

            boolean validMenu = menu != null && menu.stillValid(player);

            if (validMenu) {
                if (packet.bookHand != null) {
                    validMenu = menu.isBookHand(packet.bookHand);
                } else {
                    validMenu = !menu.isBookMenu() && menu.blockEntity != null && menu.blockEntity.getBlockPos().equals(packet.pos);
                }
            }

            if (spell != null && validMenu
                    && spell.getSchoolType() != null
                    && !SpellLearningHelper.isSchoolLearningDisabled(spell)
                    && !SpellLearnedManager.isSpellDefaultLearned(packet.spellId)
                    && (!SpellLearningHelper.isEldritchSpell(spell)
                    || Configuration.isEldritchSchoolLearningEnabled())) {
                player.getCapability(PlayerSchoolProvider.PLAYER_SCHOOL).ifPresent(schoolData ->
                        player.getCapability(PlayerSpellProvider.PLAYER_SPELL).ifPresent(spellData -> {
                            var learnedSpells = spellData.getSpells();
                            ResourceLocation schoolId = spell.getSchoolType().getId();
                            int currentLevel = spellData.getLearnedLevel(packet.spellId);
                            int nextLevel = currentLevel + 1;
                            boolean learnByLevels = Configuration.IS_STUDYING_BY_LVLS.get();
                            boolean canProgress = learnByLevels ? nextLevel <= spell.getMaxLevel() : !learnedSpells.contains(packet.spellId);
                            boolean allowed = schoolData.getSchools().contains(schoolId) && canProgress && !SpellConflictManager.hasConflict(packet.spellId, learnedSpells);
                            int cost = Math.max(1, Configuration.getSpellScrollCost(packet.spellId));
                            boolean consumed = allowed && menu.consumeResources(SpellLearningHelper.isEldritchSpell(spell), cost);

                            if (consumed) {
                                if (learnByLevels) {
                                    spellData.learnLevel(packet.spellId, nextLevel);
                                } else {
                                    spellData.addSpell(packet.spellId);
                                }

                                if (menu.isBookMenu()) {
                                    ItemStack book = player.getItemInHand(packet.bookHand);

                                    ModMessages.sendToPlayer(
                                            new SyncRevealingBookPacket(packet.bookHand, book.getTag()),
                                            player
                                    );
                                }
                            }

                            ModMessages.sendToPlayer(
                                    new SpellS2CPacket(new LinkedHashMap<>(spellData.getLearnedLevels())),
                                    player);
                        })
                );
            } else if (menu != null) {
                player.getCapability(PlayerSpellProvider.PLAYER_SPELL).ifPresent(spellData ->
                        ModMessages.sendToPlayer(new SpellS2CPacket(new LinkedHashMap<>(spellData.getLearnedLevels())), player));
            }
        });

        ctx.setPacketHandled(true);
    }
}
