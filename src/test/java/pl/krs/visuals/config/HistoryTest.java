package pl.krs.visuals.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HistoryTest {
    private static JsonObject state(String wings, String theme) {
        return JsonParser.parseString("{\"Wings\":{\"enabled\":" + wings + "},\"Theme\":{\"enabled\":true,\"key\":-1,\"visible\":false,\"settings\":" + theme + "}}").getAsJsonObject();
    }

    @Test
    void onlyWhatDiffersIsKept() {
        JsonObject a = state("false,\"key\":-1,\"visible\":true,\"settings\":{\"Size\":1.0,\"Use theme\":true,\"Place\":null}", "{\"Panel layout\":\"Side\"}");
        JsonObject b = state("true,\"key\":-1,\"visible\":true,\"settings\":{\"Size\":1.4,\"Use theme\":true,\"Place\":[0.5,0.5]}", "{\"Panel layout\":\"Two panels\"}");
        List<History.Change> c = History.diff(a, b);
        assertEquals(List.of("enabled", "Size", "Place"), c.stream().map(History.Change::name).toList());
        assertFalse(c.get(0).setting());
        assertEquals(1.0, c.get(1).old().getAsDouble());
        assertEquals(1.4, c.get(1).now().getAsDouble());
        assertTrue(c.get(2).old().isJsonNull());
        assertEquals(List.of(), History.diff(b, b));
    }
}
