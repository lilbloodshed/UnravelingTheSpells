package org.holy.unraveling_spells.network.packet;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.holy.unraveling_spells.registries.utsItemRegistry;

import java.util.function.Supplier;

public class SyncRevealingBookPacket {
    private final InteractionHand hand;
    private final CompoundTag tag;

    public SyncRevealingBookPacket(InteractionHand hand, CompoundTag tag) {
        this.hand = hand;
        this.tag = tag == null ? null : tag.copy();
    }

    public static void encode(SyncRevealingBookPacket packet, FriendlyByteBuf buffer) {
        buffer.writeEnum(packet.hand);
        buffer.writeBoolean(packet.tag != null);
        if (packet.tag != null) {
            buffer.writeNbt(packet.tag);
        }
    }

    public static SyncRevealingBookPacket decode(FriendlyByteBuf buffer) {
        InteractionHand hand = buffer.readEnum(InteractionHand.class);
        CompoundTag tag = buffer.readBoolean() ? buffer.readNbt() : null;
        return new SyncRevealingBookPacket(hand, tag);
    }

    public static void handle(SyncRevealingBookPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;

            ItemStack book = player.getItemInHand(packet.hand);
            if (!book.is(utsItemRegistry.REVEALING_BOOK.get())) return;

            book.setTag(packet.tag == null ? null : packet.tag.copy());
            player.getInventory().setChanged();
        });

        context.get().setPacketHandled(true);
    }
}