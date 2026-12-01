package org.holy.unraveling_spells.events;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.config.PlayerEventManager;

@EventBusSubscriber(modid = Unraveling_spells.MODID)
public final class PlayerEventRules {
    private PlayerEventRules() {
    }

    @SubscribeEvent
    public static void onAdvancementEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerEventManager.onAdvancement(player, event.getAdvancement().id());
        }
    }

    @SubscribeEvent
    public static void onItemPickedUp(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            PlayerEventManager.onItemObtained(player, event.getOriginalStack());
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerEventManager.onItemObtained(player, event.getCrafting());
        }
    }
}
