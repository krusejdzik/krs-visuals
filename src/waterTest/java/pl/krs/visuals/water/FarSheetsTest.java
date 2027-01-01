package pl.krs.visuals.water;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Random;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class FarSheetsTest {
    private static final int QUAD = 4 * FarSheets.VERTEX_BYTES;

    @Test void boundedPagesPreserveTheOrderAndEveryWholeQuad() {
        ByteBuffer staging = ByteBuffer.allocate(12 * QUAD).limit(3 * QUAD);
        var expected = new ByteArrayOutputStream();
        var actual = new ByteArrayOutputStream();
        Consumer<ByteBuffer> copy = page -> {
            assertTrue(page.remaining() > 0 && page.remaining() <= 3 * QUAD);
            assertEquals(0, page.remaining() % QUAD);
            while (page.hasRemaining()) actual.write(page.get());
        };
        var random = new Random(25);
        for (int count : new int[]{0, 1, 3, 5, 0, 14}) {
            byte[] data = new byte[count * QUAD];
            random.nextBytes(data);
            expected.writeBytes(data);
            FarSheets.append(staging, data, copy);
        }
        FarSheets.flush(staging, copy);
        FarSheets.flush(staging, copy);
        assertArrayEquals(expected.toByteArray(), actual.toByteArray());
        assertEquals(3 * QUAD, staging.remaining());
    }

    @Test void noPartialQuadsOrEmptyUploadLoops() {
        assertThrows(IllegalArgumentException.class, () -> FarSheets.append(ByteBuffer.allocate(0), new byte[QUAD], page -> fail()));
        assertThrows(IllegalArgumentException.class, () -> FarSheets.append(ByteBuffer.allocate(QUAD), new byte[QUAD - 1], page -> fail()));
        assertEquals(0, FarSheets.MAX_BYTES % QUAD);
    }
}
