package org.holy.unraveling_spells.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.holy.unraveling_spells.item.BookContentsTooltip;

public class BookContentsClientTooltip implements ClientTooltipComponent {
    private final BookContentsTooltip tooltip;

    public BookContentsClientTooltip(BookContentsTooltip tooltip) {
        this.tooltip = tooltip;
    }

    @Override
    public int getHeight() {
        return 34;
    }

    @Override
    public int getWidth(Font font) {
        int contentsRowWidth = (tooltip.icon().isEmpty() ? 0 : 18) + font.width(tooltip.countText());
        int descriptionWidth = 0;
        for (String line : descriptionLines()) {
            descriptionWidth = Math.max(descriptionWidth, font.width(line));
        }
        return Math.max(contentsRowWidth, descriptionWidth);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        String[] descriptionLines = descriptionLines();
        for (int i = 0; i < descriptionLines.length; i++) {
            graphics.drawString(font, descriptionLines[i], x, y + i * 9, 0xFFAAAAAA, false);
        }

        int textX = x;
        if (!tooltip.icon().isEmpty()) {
            graphics.renderItem(tooltip.icon().copyWithCount(1), x, y + 16);
            textX += 18;
        }
        graphics.drawString(font, tooltip.countText(), textX,
                y + 21, 0xFFAAAAAA, false);
    }

    private String[] descriptionLines() {
        return tooltip.description().getString().split("\\R", -1);
    }
}
