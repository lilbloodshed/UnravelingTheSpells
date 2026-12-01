package org.holy.unraveling_spells.events;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.client.screens.ShrivingForgeScreen;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;
import org.holy.unraveling_spells.client.BookContentsClientTooltip;
import org.holy.unraveling_spells.item.BookContentsTooltip;
import org.holy.unraveling_spells.block.shriving_forge.ShrivingForgeRenderer;
import org.holy.unraveling_spells.registries.utsBlockRegistry;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.config.SpellLearnedManager;
import org.holy.unraveling_spells.registries.utsMenuRegistry;

@EventBusSubscriber(modid = Unraveling_spells.MODID, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(utsMenuRegistry.MAGIC_LECTERN_MENU.get(), MagicLecternScreen::new);
        event.register(utsMenuRegistry.SHRIVING_FORGE_MENU.get(), ShrivingForgeScreen::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(utsBlockRegistry.SHRIVING_FORGE_TILE.get(), ShrivingForgeRenderer::new);
    }

    @SubscribeEvent
    public static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(BookContentsTooltip.class, BookContentsClientTooltip::new);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        Configuration.clearServerConfig();
        SpellLearnedManager.loadConfig();
    }
}
