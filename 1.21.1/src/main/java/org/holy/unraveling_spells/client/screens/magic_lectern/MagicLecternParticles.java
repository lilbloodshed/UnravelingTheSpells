package org.holy.unraveling_spells.client.screens.magic_lectern;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class MagicLecternParticles {
    private static final int SPELL_COLOR = 0x947194;
    private static final int LVLSPELL_COLOR = 0xd3c1a0;
    private static final int MAX_PARTICLES = 50;
    private static final float PARTICLE_LIFE = 2.0f;
    private static final float SPAWN_DURATION = 0.8f;
    private static final float SPAWN_INTERVAL = 0.035f;

    private static final int SCHOOL_COLOR = 0xD1D1D1;
    private static final int SCHOOL_MAX_PARTICLES = 20;
    private static final float SCHOOL_PARTICLE_LIFE = 4.0f;
    private static final float SCHOOL_SPAWN_INTERVAL = 0.25f;
    private static final int SCHOOL_BUTTON_COUNT = 3;

    private final MagicLecternScreen screen;
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();

    private boolean spawning = false;
    private float spawnTimer = 0;
    private float spawnAccumulator = 0;
    private long lastTimeNanos = 0;
    private boolean isMaxLevelStudy = false;

    private final List<SchoolParticle>[] schoolParticles;
    private final float[] schoolSpawnAccumulators;
    private float schoolDt = 0;
    private long lastSchoolFrameNanos = 0;

    private static class Particle {
        float startX, startY;
        float dirX, dirY;
        float maxDistance;
        float life;
        float age;

        Particle(float x, float y, float dirX, float dirY, float maxDistance, float life) {
            this.startX = x;
            this.startY = y;
            this.dirX = dirX;
            this.dirY = dirY;
            this.maxDistance = maxDistance;
            this.life = life;
        }
    }

    private static class SchoolParticle {
        float x, startY;
        float speed;
        float life;
        float age;

        SchoolParticle(float x, float startY, float speed, float life) {
            this.x = x;
            this.startY = startY;
            this.speed = speed;
            this.life = life;
        }
    }

    public MagicLecternParticles(MagicLecternScreen screen) {
        this.screen = screen;
        schoolParticles = new ArrayList[SCHOOL_BUTTON_COUNT];
        schoolSpawnAccumulators = new float[SCHOOL_BUTTON_COUNT];
        for (int i = 0; i < SCHOOL_BUTTON_COUNT; i++) {
            schoolParticles[i] = new ArrayList<>();
        }
    }

    public void startSpellParticle(boolean maxLvl) {
        spawning = true;
        spawnTimer = 0;
        spawnAccumulator = 0;
        isMaxLevelStudy = maxLvl;
    }

    public void spawnAt(float x, float y, int amount) {
        int available = Math.min(Math.max(0, amount), MAX_PARTICLES - particles.size());
        for (int i = 0; i < available; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            addParticle(x, y,
                    (float) Math.cos(angle), (float) Math.sin(angle),
                    15.0F + random.nextFloat() * 25.0F);
        }
    }

    public void reset() {
        particles.clear();
        spawning = false;
        spawnTimer = 0;
        spawnAccumulator = 0;
        lastTimeNanos = 0;
        lastSchoolFrameNanos = 0;
        schoolDt = 0;
        for (int i = 0; i < SCHOOL_BUTTON_COUNT; i++) {
            schoolParticles[i].clear();
            schoolSpawnAccumulators[i] = 0;
        }
    }

    public void clearSchoolParticles() {
        for (int i = 0; i < SCHOOL_BUTTON_COUNT; i++) {
            schoolParticles[i].clear();
            schoolSpawnAccumulators[i] = 0;
        }
    }

    public void renderParticles(GuiGraphics guiGraphics) {
        long now = System.nanoTime();
        float dt;
        if (lastTimeNanos == 0) {
            dt = 0;
        } else {
            dt = Math.min((now - lastTimeNanos) / 1_000_000_000.0f, 0.05f);
        }
        lastTimeNanos = now;

        if (spawning) {
            spawnTimer += dt;
            spawnAccumulator += dt;
            while (spawnAccumulator >= SPAWN_INTERVAL && particles.size() < MAX_PARTICLES) {
                spawnAccumulator -= SPAWN_INTERVAL;
                spawnParticle();
            }
            if (spawnTimer >= SPAWN_DURATION) {
                spawning = false;
            }
        }

        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.age += dt;
            if (p.age >= p.life) {
                it.remove();
            }
        }

        if (particles.isEmpty()) return;

        guiGraphics.flush();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0, 0, 350);

        for (Particle p : particles) {
            float t = p.age / p.life;
            float easedT = 1.0f - (1.0f - t) * (1.0f - t);

            float dist = p.maxDistance * easedT;
            float x = p.startX + p.dirX * dist;
            float y = p.startY + p.dirY * dist;

            int alpha = Math.max(0, Math.round((1.0f - t) * 255));
            int color = isMaxLevelStudy ? (alpha << 24) | SPELL_COLOR : (alpha << 24) | LVLSPELL_COLOR;
            int px = Math.round(x);
            int py = Math.round(y);

            guiGraphics.fill(px, py, px + 1, py + 1, color);
        }

        guiGraphics.flush();
        guiGraphics.pose().popPose();
    }

    public void renderSchoolButtonParticles(GuiGraphics guiGraphics, int index, int x, int y, int w, int h, boolean active) {
        if (index < 0 || index >= SCHOOL_BUTTON_COUNT) return;

        // dt считается один раз за кадр — при первом вызове (index 0)
        if (index == 0) {
            long now = System.nanoTime();
            if (lastSchoolFrameNanos == 0) {
                schoolDt = 0;
            } else {
                schoolDt = Math.min((now - lastSchoolFrameNanos) / 1_000_000_000.0f, 0.05f);
            }
            lastSchoolFrameNanos = now;
        }

        float dt = schoolDt;

        List<SchoolParticle> list = schoolParticles[index];

        if (active) {
            schoolSpawnAccumulators[index] += dt;
            while (schoolSpawnAccumulators[index] >= SCHOOL_SPAWN_INTERVAL && list.size() < SCHOOL_MAX_PARTICLES) {
                schoolSpawnAccumulators[index] -= SCHOOL_SPAWN_INTERVAL;
                float px = x + 4 + random.nextFloat() * (w - 8);
                float py = y + h - 2;
                float speed = 25 + random.nextFloat() * 50;
                float life = SCHOOL_PARTICLE_LIFE * (0.7f + random.nextFloat() * 0.6f);
                list.add(new SchoolParticle(px, py, speed, life));
            }
        } else {
            schoolSpawnAccumulators[index] = 0;
        }

        Iterator<SchoolParticle> it = list.iterator();
        while (it.hasNext()) {
            SchoolParticle p = it.next();
            p.age += dt;
            if (p.age >= p.life) {
                it.remove();
            }
        }

        if (list.isEmpty()) return;

        for (SchoolParticle p : list) {
            float t = p.age / p.life;
            float rise = p.speed * (1.0f - (1.0f - t) * (1.0f - t));
            float drawY = p.startY - rise;

            int alpha = Math.max(0, Math.round((1.0f - t) * 160));
            int color = (alpha << 24) | SCHOOL_COLOR;
            int px = Math.round(p.x);
            int py = Math.round(drawY);

            guiGraphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    private void spawnParticle() {
        int iconX = screen.getSpellPanelX() + 10;
        int iconY = screen.getSpellPanelY() + 10;
        int iconW = 32;
        int iconH = 32;

        float px = iconX + random.nextFloat() * iconW;
        float py = iconY + random.nextFloat() * iconH;

        float centerX = iconX + iconW / 2.0f;
        float centerY = iconY + iconH / 2.0f;
        float dirX = px - centerX;
        float dirY = py - centerY;
        float len = (float) Math.sqrt(dirX * dirX + dirY * dirY);
        if (len < 0.001f) {
            double angle = random.nextDouble() * Math.PI * 2;
            dirX = (float) Math.cos(angle);
            dirY = (float) Math.sin(angle);
        } else {
            dirX /= len;
            dirY /= len;
        }

        addParticle(px, py, dirX, dirY, 15.0F + random.nextFloat() * 25.0F);
    }

    private void addParticle(float x, float y, float dirX, float dirY, float maxDistance) {
        float life = PARTICLE_LIFE * (0.7f + random.nextFloat() * 0.6f);
        particles.add(new Particle(x, y, dirX, dirY, maxDistance, life));
    }

    public void clear() {
        for (int i = 0; i < SCHOOL_BUTTON_COUNT; i++) {
            schoolParticles[i].clear();
            schoolSpawnAccumulators[i] = 0;
        }

        particles.clear();
    }
}

