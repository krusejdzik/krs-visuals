package pl.krs.visuals.effect;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.setting.Setting;

import static org.junit.jupiter.api.Assertions.*;

/** What travels between players: complete, private things left out, and nonsense from outside harmless. */
class SharedEffectsTest {
    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }
    private static Object value(Module m, String name) { for (Setting<?> s : m.getSettings()) if (s.getName().equals(name)) return s.get(); throw new AssertionError(name); }

    @Test
    void arrivesAsItWasSent() {
        Wings w = SharedEffects.unpack(new Wings(), json("{\"Kind\":\"Laser\",\"Mode\":\"Dragon\",\"Size\":1.4,\"Colour\":{\"argb\":\"ff112233\",\"rainbow\":false,\"gradient\":true,\"second\":\"ff445566\"}}"));
        JsonObject again = SharedEffects.pack(w);
        assertEquals("Dragon", again.get("Mode").getAsString());
        assertEquals(1.4, again.get("Size").getAsDouble());
        assertEquals("ff112233", again.getAsJsonObject("Colour").get("argb").getAsString());
        assertEquals(again, SharedEffects.pack(SharedEffects.unpack(new Wings(), again)));
    }

    @Test
    void keepsPrivateThingsHere() {
        JsonObject f = SharedEffects.pack(new Fatality());
        for (String k : new String[]{"Volume", "Whose kills", "Mobs too", "Use theme"}) assertFalse(f.has(k), k);
        for (Module m : new Module[]{new Wings(), new Aura(), new Halo(), new ConeHat(), new Trails(), new SwordTrail(), new Footprints()})
            for (Setting<?> s : m.getSettings()) assertNotEquals("Others", s.getName()); // everybody wears only their own
        assertEquals(0.6, value(SharedEffects.unpack(new Fatality(), json("{\"Volume\":1}")), "Volume"));
    }

    @Test
    void theColourOfTheThemeGoesAsAColour() { assertTrue(SharedEffects.pack(new Wings()).get("Colour").isJsonObject()); }

    /** A change of one thing must not start the others anew: a companion would jump and a vehicle would come in a cloud again. */
    @Test
    void onlyWhatChangedIsChanged() {
        Ride r = SharedEffects.unpack(new Ride(), json("{\"Vehicle\":\"Car\",\"Paint\":\"Flames\"}"));
        assertEquals("Car", value(r, "Vehicle"));
        assertSame(r, SharedEffects.unpack(r, json("{\"Vehicle\":\"Quad\"}")));
        assertEquals("Quad", value(r, "Vehicle"));
        assertEquals("Plain", value(r, "Paint")); // what is not told is as usual
    }

    @Test
    void staysWithinTheLimits() {
        Wings w = SharedEffects.unpack(new Wings(), json("{\"Size\":500,\"Flap speed\":\"NaN\",\"Mode\":\"Nonsense\",\"Kind\":7,\"Unknown\":1,\"Colour\":3}"));
        assertEquals(1.8, value(w, "Size"));
        assertEquals(1.0, value(w, "Flap speed"));
        assertEquals("Energy", value(w, "Mode"));
        assertEquals("Laser", value(w, "Kind"));
    }

    @Test
    void nonsenseUndressesOnlyThatPlayer() {
        SharedEffects s = new SharedEffects();
        assertDoesNotThrow(() -> s.wear(new java.util.UUID(1, 1), json("{\"wings\":{\"Colour\":{\"argb\":\"zzz\"}}}")));
        assertDoesNotThrow(() -> s.wear(new java.util.UUID(1, 1), json("{\"wings\":[]}")));
    }

    /** The page accepts only short words of plain letters; a new option must fit. */
    @Test
    void fitsWhatThePageAccepts() {
        for (Module m : new Module[]{new Wings(), new ConeHat(), new Fatality(), new Halo(), new Aura(), new Cape(), new Companion(), new Trails(), new JumpCircles(), new SwordTrail(), new Ride()}) {
            JsonObject o = SharedEffects.pack(m);
            assertTrue(o.size() <= 24 && o.toString().length() < 800);
            for (Setting<?> s : m.getSettings()) {
                assertTrue(s.getName().matches("[A-Za-z ]{1,32}"), s.getName());
                if (s instanceof pl.krs.visuals.setting.ModeSetting mode && !s.getName().equals("Model wings")) for (String v : mode.getModes()) assertTrue(v.matches("[A-Za-z0-9 '-]{1,40}"), v);
            }
        }
        for (String v : ModelWings.NAMES) assertTrue(v.matches("[A-Za-z0-9 '-]{1,40}"), v);
    }

    @Test
    void crowdFollowsTheSpeedOfTheGame() {
        assertEquals(1000, SharedEffects.crowd(1000, 40, 140, 260)); // a fast computer shows everybody
        int n = 1000;
        for (int i = 0; i < 40; i++) n = SharedEffects.crowd(n, 30, 25, 260);
        assertEquals(SharedEffects.ALWAYS, n);
        for (int i = 0; i < 40; i++) n = SharedEffects.crowd(n, 30, 60, 60);
        assertEquals(30, n);
        assertEquals(20, SharedEffects.crowd(20, 20, 30, 30)); // the player limits the game to 30 himself
    }
}
