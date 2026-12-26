package pl.krs.visuals.share;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoomTest {
    private static final UUID A = new UUID(1, 2), B = new UUID(1, 3);

    private static InetSocketAddress at(int last, int port) throws Exception { return new InetSocketAddress(InetAddress.getByAddress(new byte[]{10, 0, 0, (byte) last}), port); }

    @Test
    void theSamePlaceWrittenInManyWays() throws Exception {
        Room.Id one = Room.of("MC.Serwer.pl.:25565", at(1, 25565)).id(A);
        assertEquals(one, Room.of(" mc.serwer.pl", at(1, 25565)).id(A));
        assertEquals(one.byNumber(), Room.of("10.0.0.1", at(1, 25565)).id(A).byNumber(), "a domain and a number meet by the number");
        assertNotEquals(one.byAddress(), Room.of("10.0.0.1", at(1, 25565)).id(A).byAddress());
    }

    @Test
    void theSameNickElsewhereIsSomebodyElse() throws Exception {
        Room.Id one = Room.of("a.pl", at(1, 25565)).id(A);
        assertNotEquals(one.byAddress(), Room.of("b.pl", at(2, 25565)).id(A).byAddress());
        assertNotEquals(one.byNumber(), Room.of("a.pl", at(1, 25566)).id(A).byNumber());
        assertNotEquals(one.byAddress(), Room.of("a.pl", at(1, 25565)).id(B).byAddress());
    }

    @Test
    void nothingReadableLeaves() throws Exception {
        assertTrue(Room.of("a.pl", at(1, 25565)).id(A).byAddress().matches("[0-9a-f]{32}"));
        assertNull(Room.of(null, null));
        assertNull(Room.of(" ", null));
    }
}
