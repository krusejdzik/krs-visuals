package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaterLifeTest {
    @Test
    void removalSwapsTheLastParticle() {
        WaterLife water = new WaterLife();
        water.spawn(WaterLife.DROP, 1, 2, 3, 4, 5, 6, 0.02f, 1);
        water.spawn(WaterLife.BUBBLE, 4, 5, 6, 7, 8, 9, 0.15f, 1.2f);
        water.spawn(WaterLife.BUBBLE, 7, 8, 9, 10, 11, 12, 0.04f, 8);
        float lastSize = water.size[2], lastAge = water.age[2], lastLife = water.life[2], lastSeed = water.seed[2];

        water.remove(0);

        assertEquals(2, water.count);
        assertEquals(WaterLife.BUBBLE, water.kind[0]);
        assertEquals(WaterLife.BUBBLE, water.kind[1]);
        assertEquals(lastSize, water.size[0]);
        assertEquals(lastAge, water.age[0]);
        assertEquals(lastLife, water.life[0]);
        assertEquals(lastSeed, water.seed[0]);
        assertEquals(7, water.x[0]);
        assertEquals(8, water.y[0]);
        assertEquals(9, water.z[0]);
        assertEquals(10, water.vx[0]);
        assertEquals(11, water.vy[0]);
        assertEquals(12, water.vz[0]);
    }

    @Test
    void neverExceedsTheParticleLimit() {
        WaterLife water = new WaterLife();
        for (int i = 0; i < WaterLife.MOST + 25; i++) {
            water.spawn(WaterLife.DROP, i, 64, 0, 0, 0, 0, 0.02f, 1);
        }
        assertEquals(WaterLife.MOST, water.count);
        assertEquals(0, water.x[0]);
        assertEquals(WaterLife.MOST - 1, water.x[WaterLife.MOST - 1]);
    }

    @Test
    void aSplashIsNeverPushedOutByFallingDrops() {
        WaterLife water = new WaterLife();
        water.touch(1, 64, 1, 0.4f, -0.1f, 0.9f, 1);
        for (int i = 0; i < WaterLife.TOUCHES * 3; i++) water.touch(9, 64, 9, 0.07f, -0.004f, 0, 0);
        assertEquals(WaterLife.TOUCHES, water.touches);
        assertEquals(1, water.foam[0]);
        water.touch(5, 64, 5, 0.4f, -0.08f, 0.7f, 0.8f);
        int found = 0;
        for (int i = 0; i < water.touches; i++) if (water.touchX[i] == 5) found++;
        assertEquals(1, found);
    }

    @Test
    void agesAndExpiresParticles() {
        WaterLife water = new WaterLife();
        for (int kind = WaterLife.DROP; kind <= WaterLife.BUBBLE; kind++) {
            water.spawn(kind, 0, 64, 0, 0, 0, 0, 0.02f, 0.05f);
        }

        water.step(null, 1);

        assertEquals(0, water.count);
    }
}
