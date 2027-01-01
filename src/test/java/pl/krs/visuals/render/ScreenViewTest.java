package pl.krs.visuals.render;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScreenViewTest {
    @Test void theFrameSharesOneInverseWithoutChangingThePreviousView() {
        var eye = new Vec3d(20_000_000.1, 62.9, -23_000_000.5);
        var projection = new Matrix4d().perspective(1.37, 16.0 / 9.0, 0.05, 2048);
        var first = new ScreenPass.View(new Matrix4d(projection).rotateXYZ(-0.2, 1.0, 0), eye, 1);
        var next = new ScreenPass.View(new Matrix4d(projection).rotateXYZ(-0.25, 1.3, 0), eye.add(0.05, 0, 0.21), 2);
        var expected = new Matrix4d(first.screen()).invert();
        assertSame(first.inverse(), first.inverse());
        assertSame(first.toSpace(), first.toSpace());
        assertEquals(new Matrix4f(expected), first.toSpace());
        assertNotSame(first.toSpace(), next.toSpace());
        assertNotEquals(first.toSpace(), next.toSpace());

        Vec3d delta = next.camera().subtract(first.camera());
        var previous = new Matrix4d(first.screen()).translate(delta.x, delta.y, delta.z);
        var original = new Matrix4f(new Matrix4d(previous).mul(new Matrix4d(next.screen()).invert()));
        var reused = new Matrix4f().set(new Matrix4d().set(previous).mul(next.inverse()));
        assertEquals(original, reused);
        assertEquals(expected, first.inverse());
        assertEquals(new Matrix4f(expected), first.toSpace());
    }
}
