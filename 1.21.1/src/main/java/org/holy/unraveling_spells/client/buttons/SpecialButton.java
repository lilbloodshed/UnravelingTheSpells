package org.holy.unraveling_spells.client.buttons;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.holy.unraveling_spells.client.screens.magic_lectern.MagicLecternScreen;

public class SpecialButton extends Button {
    public SpecialButton(int x, int y, int w, int h) {
        super(new Builder(Component.literal(""), button -> {})
                .pos(x, y)
                .size(w, h));
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float ticks) {
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, this.alpha);

        if (isEmpty()) {
            MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                    getWidth(), getHeight(), 10, 10, 10, 10, 56, 32, 0, 112);
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            return;
        }

        if (isSchoolLearned()) {
            MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                    getWidth(), getHeight(), 10, 10, 10, 10, 56, 32, 56, 80);
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            return;
        }

        if (isSchoolContains()) {
            MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                    getWidth(), getHeight(), 10, 10, 10, 10, 56, 32, 56, 112);
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            return;
        }

        if (!isSchoolContains()) {
            if (!isMouseOver(mouseX, mouseY)) {
                MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                        getWidth(), getHeight(),
                        10, 10,
                        10, 10,
                        56, 32,
                        0, 48);
            }
            else {
                MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                        getWidth(), getHeight(),
                        10, 10,
                        10, 10,
                        56, 32,
                        0, 80);
            }
        } else {
            MagicLecternScreen.blitNineSliced(guiGraphics, MagicLecternScreen.TEXTURE_BUTTONS, getX(), getY(),
                    getWidth(), getHeight(),
                    10, 10,
                    10, 10,
                    56, 32,
                    56, 80);
        }
    }

    public boolean isSchoolContains() {
        return false;
    }

    public boolean isEmpty() { return false; }

    public boolean isSchoolLearned() { return false; }

    public int getTitleColor() {
        return ((int) (this.alpha * 255.0f) << 24) | 0xD9CAD5;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return !isEmpty() && isActive() && super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return !isEmpty() && isActive() && super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        if (!isEmpty() && isActive()) {
            super.playDownSound(soundManager);
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return !isEmpty() && isActive() && mouseX >= getX() && mouseX < getX() + getWidth()
                && mouseY >= getY() && mouseY < getY() + getHeight();
    }
}
