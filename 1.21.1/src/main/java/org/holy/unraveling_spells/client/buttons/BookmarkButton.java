package org.holy.unraveling_spells.client.buttons;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

public class BookmarkButton extends Button {
    private BookmarkType type;
    private boolean isPressed = false;
    private float r, g, b;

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
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
        if (getColor() != -1) {
            r = ((getColor() >> 16) & 0xFF) / 255.0F;
            g = ((getColor() >> 8) & 0xFF) / 255.0F;
            b = (getColor() & 0xFF) / 255.0F;
        }

        switch (type) {
            case DEFAULT -> {
                if (!isActive()) {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            144, 160,
                            16, 16); // frame
                    guiGraphics.setColor(r, g, b, 1.0F);
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            160, 160,
                            16, 16);
                    guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                    return;
                }
                if (!isPressed()) {
                    if (!isMouseOver(mouseX, mouseY)) {
                        guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                                getX(), getY(),
                                144, 112,
                                16, 16); // frame
                        guiGraphics.setColor(r, g, b, 1.0F);
                        guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                                getX(), getY(),
                                160, 112,
                                16, 16);
                        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                    } else {
                        guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                                getX(), getY(),
                                144, 128,
                                16, 16); // frame
                        guiGraphics.setColor(r, g, b, 1.0F);
                        guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                                getX(), getY(),
                                160, 128,
                                16, 16);
                        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                    }
                } else {
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            144, 144,
                            16, 16); // frame
                    guiGraphics.setColor(r, g, b, 1.0F);
                    guiGraphics.blit(MagicLecternScreen.TEXTURE_BUTTONS,
                            getX(), getY(),
                            160, 144,
                            16, 16);
                    guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            }

            case SCROLLS -> {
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
            }

            case QUESTION -> {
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
            }

            case TAKEBOOK -> {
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

    public int getColor() {
        return -1;
    }

    public Component getTitle() {
        return Component.empty();
    }

    public enum BookmarkType {
        SCROLLS,
        QUESTION,
        TAKEBOOK,
        DEFAULT
    }
}
