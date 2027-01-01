package pl.krs.visuals.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.util.math.MatrixStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandMatricesTest {
    private static final Operation<MatrixStack.Entry> CREATE = args -> ((MatrixStack.Entry) args[0]).copy();

    @Test void preservesEachPoseAndNormalUntilItsOwnQueueIsCleared() {
        var queue = new CommandMatrices();
        var other = new CommandMatrices();
        var m = new MatrixStack.Entry();
        m.getPositionMatrix().translate(1, 2, 3);
        m.getNormalMatrix().rotateX(0.7f);
        var original = m.copy();
        var first = queue.copy(m, CREATE);
        m.loadIdentity();
        var second = queue.copy(m, CREATE);
        var concurrent = other.copy(m, CREATE);
        other.clear();
        assertNotSame(first, concurrent);
        assertNotSame(first, second);
        assertEquals(original.getPositionMatrix(), first.getPositionMatrix());
        assertEquals(original.getNormalMatrix(), first.getNormalMatrix());
        assertEquals(m.getPositionMatrix(), second.getPositionMatrix());
        assertNotSame(first, queue.copy(m, CREATE));
        queue.clear();
        assertSame(first, queue.copy(m, CREATE));
        assertEquals(m.getPositionMatrix(), first.getPositionMatrix());
        assertEquals(m.getNormalMatrix(), first.getNormalMatrix());
    }

    @Test void overflowKeepsExistingSnapshotsAndIsNotRetained() {
        var queue = new CommandMatrices();
        var m = new MatrixStack.Entry();
        var first = queue.copy(m, CREATE);
        for (int i = 1; i < CommandMatrices.LIMIT; i++) queue.copy(m, CREATE);
        var extra = queue.copy(m, CREATE);
        assertNotSame(first, extra);
        assertNotSame(extra, queue.copy(m, CREATE));
        queue.clear();
        assertSame(first, queue.copy(m, CREATE));
        for (int i = 1; i < CommandMatrices.LIMIT; i++) queue.copy(m, CREATE);
        assertNotSame(extra, queue.copy(m, CREATE));
    }
}
