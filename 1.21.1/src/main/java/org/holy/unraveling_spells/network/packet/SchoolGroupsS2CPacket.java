package org.holy.unraveling_spells.network.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.config.SchoolGroupManager;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

import java.util.LinkedHashSet;
import java.util.List;

public record SchoolGroupsS2CPacket(List<SchoolGroupManager.SchoolGroup> groups) implements CustomPacketPayload {
    private static final int MAX_GROUPS = 256;
    private static final int MAX_SCHOOLS_PER_GROUP = 256;
    private static final StreamCodec<ByteBuf, SchoolGroupManager.SchoolGroup> GROUP_CODEC = StreamCodec.of(
            (buffer, group) -> {
                ResourceLocation.STREAM_CODEC.encode(buffer, group.id());
                ByteBufCodecs.STRING_UTF8.encode(buffer, group.nameKey());
                ByteBufCodecs.VAR_INT.encode(buffer, group.schools().size());
                group.schools().forEach(id -> ResourceLocation.STREAM_CODEC.encode(buffer, id));
            },
            buffer -> {
                ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buffer);
                String name = ByteBufCodecs.STRING_UTF8.decode(buffer);
                int count = ByteBufCodecs.VAR_INT.decode(buffer);
                if (count < 0 || count > MAX_SCHOOLS_PER_GROUP) throw new IllegalArgumentException("Invalid school group size");
                LinkedHashSet<ResourceLocation> schools = new LinkedHashSet<>();
                for (int i = 0; i < count; i++) schools.add(ResourceLocation.STREAM_CODEC.decode(buffer));
                return new SchoolGroupManager.SchoolGroup(id, name, schools);
            });

    public static final Type<SchoolGroupsS2CPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, "school_groups_s2c"));
    public static final StreamCodec<ByteBuf, SchoolGroupsS2CPacket> STREAM_CODEC = GROUP_CODEC.apply(ByteBufCodecs.list(MAX_GROUPS)).map(SchoolGroupsS2CPacket::new, SchoolGroupsS2CPacket::groups);

    public SchoolGroupsS2CPacket {
        groups = List.copyOf(groups);
    }

    public static void handle(SchoolGroupsS2CPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            SchoolGroupManager.replaceGroupsFromServer(packet.groups());
            Screen screen = Minecraft.getInstance().screen;
            if (screen instanceof MagicLecternScreen lecternScreen) lecternScreen.onSchoolGroupsUpdated();
        });
    }

    @Override
    public Type<SchoolGroupsS2CPacket> type() {
        return TYPE;
    }
}
