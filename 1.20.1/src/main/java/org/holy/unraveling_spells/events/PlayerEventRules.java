package org.holy.unraveling_spells.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.config.PlayerEventManager;

@Mod.EventBusSubscriber(modid = Unraveling_spells.MODID)
public final class PlayerEventRules {
    private PlayerEventRules() {}

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        PlayerEventManager.load();
    }

    @SubscribeEvent
    public static void onAdvancementEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerEventManager.onAdvancement(player, event.getAdvancement().getId());
        }
    }

    @SubscribeEvent
    public static void onItemPickedUp(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerEventManager.onItemObtained(player, event.getStack());
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerEventManager.onItemObtained(player, event.getCrafting());
        }
    }
}
