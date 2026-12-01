package org.holy.unraveling_spells.network.packet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;
import org.holy.unraveling_spells.config.SchoolGroupManager;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;

public class SchoolGroupsS2CPacket {
    private final List<SchoolGroupManager.SchoolGroup> groups;

    public SchoolGroupsS2CPacket(List<SchoolGroupManager.SchoolGroup> groups) {
        this.groups = List.copyOf(groups);
    }

    public SchoolGroupsS2CPacket(FriendlyByteBuf buf) {
        int groupCount = buf.readVarInt();
        List<SchoolGroupManager.SchoolGroup> decoded = new ArrayList<>(groupCount);
        for (int i = 0; i < groupCount; i++) {
            ResourceLocation groupId = ResourceLocation.parse(buf.readUtf());
            String nameKey = buf.readUtf(32767);
            int schoolCount = buf.readVarInt();
            LinkedHashSet<ResourceLocation> schools = new LinkedHashSet<>();
            for (int j = 0; j < schoolCount; j++) {
                schools.add(ResourceLocation.parse(buf.readUtf()));
            }
            decoded.add(new SchoolGroupManager.SchoolGroup(groupId, nameKey, schools));
        }
        groups = List.copyOf(decoded);
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(groups.size());
        for (SchoolGroupManager.SchoolGroup group : groups) {
            buf.writeUtf(group.id().toString());
            buf.writeUtf(group.nameKey());
            buf.writeVarInt(group.schools().size());
            for (ResourceLocation schoolId : group.schools()) {
                buf.writeUtf(schoolId.toString());
            }
        }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            SchoolGroupManager.replaceGroupsFromServer(groups);
            Screen screen = Minecraft.getInstance().screen;
            if (screen instanceof MagicLecternScreen lecternScreen) {
                lecternScreen.SyncSchoolGroups();
            }
        });
        return true;
    }
}
