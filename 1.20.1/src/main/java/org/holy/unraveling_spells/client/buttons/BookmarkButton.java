package org.holy.unraveling_spells.client.buttons;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

public class BookmarkButton extends Button {
    private BookmarkType type;
    private boolean isPressed = false;

    public BookmarkButton(int x, int y, BookmarkType type) {
        super(new Builder(Component.literal(""), button -> {})
                .pos(x, y)
                .size(16, 16));
        this.type = type;

        if (type == BookmarkType.SCROLLS) {
            setWidth(18);
            setHeight(19);
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
        if (type == BookmarkType.SCROLLS) {
            if (!isMouseOver(mouseX, mouseY)) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        112, 80,
                        18, 19);
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        130, 80,
                        18, 28);
            }
        } else if (type == BookmarkType.QUESTION) {
            if (!isMouseOver(mouseX, mouseY)) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        112, 112,
                        16, 16);
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        128, 112,
                        16, 22);
            }
        } else if (type == BookmarkType.BLUE) {
            if (!isActive()) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        144, 160,
                        16, 16);
                return;
            }
            if (!isPressed()) {
                if (!isMouseOver(mouseX, mouseY)) {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            144, 112,
                            16, 16);
                } else {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            144, 128,
                            16, 16);
                }
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        144, 144,
                        16, 16);
            }
        } else if (type == BookmarkType.YELLOW) {
            if (!isActive()) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        160, 160,
                        16, 16);
                return;
            }
            if (!isPressed()) {
                if (!isMouseOver(mouseX, mouseY)) {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            160, 112,
                            16, 16);
                } else {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            160, 128,
                            16, 16);
                }
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        160, 144,
                        16, 16);
            }
        } else if (type == BookmarkType.RED) {
            if (!isActive()) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        176, 160,
                        16, 16);
                return;
            }
            if (!isPressed()) {
                if (!isMouseOver(mouseX, mouseY)) {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            176, 112,
                            16, 16);
                } else {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            176, 128,
                            16, 16);
                }
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        176, 144,
                        16, 16);
            }
        } else if (type == BookmarkType.GRAY) {
            if (isMouseOver(mouseX, mouseY)) {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        192, 128,
                        16, 16);
            } else {
                guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                        getX(), getY(),
                        192, 112,
                        16, 16);
            }
        }
    }

    public boolean isPressed() {
        return isPressed;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return isActive() && !isPressed && super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return isActive() && !isPressed && super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        if (isActive() && !isPressed) {
            super.playDownSound(soundManager);
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX < getX() + getWidth()
                && mouseY >= getY() && mouseY < getY() + getHeight();
    }

    public Component getTitle() {
        switch (type) {
            case RED -> {
                return Component.translatable("ui.unraveling_spells.tooltip.player_tab");
            }
            case BLUE -> {
                return Component.translatable("ui.unraveling_spells.tooltip.school_tab");
            }
            case YELLOW -> {
                return Component.translatable("ui.unraveling_spells.tooltip.spell_tab");
            }
            case GRAY -> {
                return Component.translatable("ui.unraveling_spells.tooltip.return_book");
            }
            default -> {
                return Component.empty();
            }
        }
    }

    public enum BookmarkType {
        SCROLLS,
        QUESTION,
        BLUE,
        YELLOW,
        RED,
        GRAY
    }
}
