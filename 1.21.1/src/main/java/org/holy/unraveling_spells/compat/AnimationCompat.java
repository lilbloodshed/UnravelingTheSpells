package org.holy.unraveling_spells.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.config.ClientConfiguration;

import java.util.function.Consumer;

/** Optional AnimLib bridge. The core mod never links to AnimLib classes. */
public final class AnimationCompat {
    private static boolean apiUsable = true;
    private static boolean failureLogged;

    private AnimationCompat() { }

    public static boolean isEnabled() {
        return apiUsable && ModList.get().isLoaded("animlib") && ClientConfiguration.ENABLED_ANIMATIONS.get();
    }

    public static void update(Screen screen) {
        invoke(() -> AnimLibAdapter.update(screen));
    }

    public static void clear(Screen screen) {
        invoke(() -> AnimLibAdapter.clear(screen));
    }

    public static void drawText(GuiGraphics graphics, Font font, Component text, int x, int y, int color, boolean shadow, AnimEffect... effects) {
        if (isEnabled()) {
            try {
                AnimLibAdapter.drawText(graphics, font, text, x, y, color, shadow, effects);
                return;
            }
            catch (LinkageError | RuntimeException exception) {
                disable(exception);
            }
        }
        graphics.drawString(font, text, x, y, color, shadow);
    }

    public static void drawText(GuiGraphics graphics, Font font, String text, int x, int y, int color, boolean shadow, AnimEffect... effects) {
        if (isEnabled()) {
            try {
                AnimLibAdapter.drawText(graphics, font, text, x, y, color, shadow, effects);
                return;
            }
            catch (LinkageError | RuntimeException exception) {
                disable(exception);
            }
        }
        graphics.drawString(font, text, x, y, color, shadow);
    }

    public static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height, AnimEffect... effects) {
        blit(graphics, texture, x, y, 0, 0, width, height, width, height, effects);
    }

    public static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height, int textureWidth, int textureHeight, AnimEffect... effects) {
        if (isEnabled()) {
            try {
                AnimLibAdapter.blit(graphics, texture, x, y, u, v, width, height, textureWidth, textureHeight, effects);
                return;
            }
            catch (LinkageError | RuntimeException exception) {
                disable(exception);
            }
        }
        graphics.blit(texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    public static void animate(Screen screen, float from, float to, float duration, Easing easing, Consumer<Float> setter) {
        if (isEnabled()) {
            try {
                AnimLibAdapter.animate(screen, from, to, duration, easing, setter);
                return;
            }
            catch (LinkageError | RuntimeException exception) {
                disable(exception);
            }
        }
        setter.accept(to);
    }

    private static void invoke(ReflectiveAction action) {
        if (!isEnabled()) return;
        try {
            action.run();
        }
        catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            disable(exception);
        }
    }

    private static void disable(Throwable exception) {
        apiUsable = false;
        if (!failureLogged) {
            failureLogged = true;
            Unraveling_spells.LOGGER.warn("AnimLib was found but its API is incompatible! GUI animations are disabled!!", exception);
        }
    }

    @FunctionalInterface private interface ReflectiveAction {
        void run() throws ReflectiveOperationException;
    }

    public record AnimEffect(Type type, float... args) {
        public static AnimEffect shake(float amount, float speed) {
            return new AnimEffect(Type.SHAKE, amount, speed);
        }

        public static AnimEffect turbulence(float amount, float speed) {
            return new AnimEffect(Type.TURBULENCE, amount, speed);
        }

        public static AnimEffect pendulum(float angleDegrees, float radius, float speed) {
            return new AnimEffect(Type.PENDULUM, angleDegrees, radius, speed);
        }

        public enum Type {
            SHAKE,
            TURBULENCE,
            PENDULUM
        }
    }

    public enum Easing {
        LINEAR,
        EASE_IN,
        EASE_OUT,
        EASE_IN_OUT
    }
}
