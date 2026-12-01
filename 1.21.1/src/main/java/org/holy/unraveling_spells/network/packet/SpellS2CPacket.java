package org.holy.unraveling_spells.network.packet;

import io.netty.buffer.ByteBuf;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.capability.PlayerSpellProvider;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record SpellS2CPacket(Map<ResourceLocation, Integer> spellLevels) implements CustomPacketPayload {
    private static final int MAX_SPELLS = 4096;
    private static final StreamCodec<ByteBuf, Map<ResourceLocation, Integer>> LEVELS_CODEC = StreamCodec.of(
            (buffer, levels) -> {
                ByteBufCodecs.VAR_INT.encode(buffer, levels.size());
                levels.forEach((id, level) -> {
                    ResourceLocation.STREAM_CODEC.encode(buffer, id);
                    ByteBufCodecs.VAR_INT.encode(buffer, level);
                });
            },
            buffer -> {
                int size = ByteBufCodecs.VAR_INT.decode(buffer);
                if (size < 0 || size > MAX_SPELLS) throw new IllegalArgumentException("Invalid learned spell count: " + size);
                Map<ResourceLocation, Integer> result = new LinkedHashMap<>();
                for (int i = 0; i < size; i++) {
                    ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buffer);
                    int level = ByteBufCodecs.VAR_INT.decode(buffer);
                    if (level > 0) result.put(id, level);
                }
                return result;
            });

    public static final Type<SpellS2CPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "spell_s2c"));
    public static final StreamCodec<ByteBuf, SpellS2CPacket> STREAM_CODEC = LEVELS_CODEC.map(SpellS2CPacket::new, SpellS2CPacket::spellLevels);

    public SpellS2CPacket {
        spellLevels = Map.copyOf(spellLevels);
    }

    public SpellS2CPacket(List<ResourceLocation> spells) {
        this(toFullyLearnedLevels(spells));
    }

    private static Map<ResourceLocation, Integer> toFullyLearnedLevels(List<ResourceLocation> spells) {
        Map<ResourceLocation, Integer> levels = new LinkedHashMap<>();
        for (ResourceLocation id : spells) {
            var spell = SpellRegistry.getSpell(id);
            levels.put(id, spell == null ? 1 : Math.max(1, spell.getMaxLevel()));
        }

        return levels;
    }

    public static void handle(SpellS2CPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var spellData = PlayerSpellProvider.get(context.player());
            spellData.replaceLearnedLevels(packet.spellLevels());

            Screen currentScreen = Minecraft.getInstance().screen;
            if (currentScreen instanceof MagicLecternScreen screen) {
                screen.SyncSpells(List.copyOf(packet.spellLevels().keySet()));
                screen.onSyncComplete();
            }
        });
    }

    @Override
    public Type<SpellS2CPacket> type() {
        return TYPE;
    }
}
