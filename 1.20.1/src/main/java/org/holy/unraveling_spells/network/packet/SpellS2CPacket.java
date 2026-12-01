package org.holy.unraveling_spells.network.packet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import org.holy.unraveling_spells.capability.PlayerSpellProvider;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class SpellS2CPacket {
    private final Map<ResourceLocation, Integer> spellLevels;

    public SpellS2CPacket(Map<ResourceLocation, Integer> spellLevels) {
        this.spellLevels = new LinkedHashMap<>(spellLevels);
    }

    public SpellS2CPacket(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 0 || size > 4096) throw new IllegalArgumentException("Invalid spell level count: " + size);

        this.spellLevels = new LinkedHashMap<>();

        for (int i = 0; i < size; i++) {
            ResourceLocation spellId = buffer.readResourceLocation();
            int level = buffer.readVarInt();

            if (level > 0) {
                spellLevels.put(spellId, level);
            }
        }
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(spellLevels.size());

        for (Map.Entry<ResourceLocation, Integer> entry : spellLevels.entrySet()) {
            buffer.writeResourceLocation(entry.getKey());
            buffer.writeVarInt(entry.getValue());
        }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();

        context.enqueueWork(() -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return;
            }

            player.getCapability(PlayerSpellProvider.PLAYER_SPELL).ifPresent(data ->
                    data.replaceLearnedLevels(spellLevels)
            );

            Screen currentScreen = Minecraft.getInstance().screen;
            if (currentScreen instanceof MagicLecternScreen screen) {
                screen.SyncSpells(new ArrayList<>(spellLevels.keySet()));
                screen.onSyncComplete();
            }
        });

        return true;
    }
}
