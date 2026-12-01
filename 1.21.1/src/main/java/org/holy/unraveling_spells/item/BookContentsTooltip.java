package org.holy.unraveling_spells.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public record BookContentsTooltip(ItemStack icon, Component description, Component countText) implements TooltipComponent {
}
