package pl.krs.visuals.module;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** A built-in feature set. IDs describe ownership, independently of menu categories and config keys. */
public record ModulePack(String id, int apiVersion, List<Section> sections) {
    public static final int API_VERSION = 1;

    public ModulePack {
        checkId(id);
        if (apiVersion != API_VERSION) throw new IllegalArgumentException("Unsupported module API for " + id);
        sections = List.copyOf(sections);
        if (sections.isEmpty()) throw new IllegalArgumentException("Empty pack " + id);
    }

    private static void checkId(String id) {
        if (!id.matches("[a-z][a-z0-9-]{0,47}")) throw new IllegalArgumentException("Invalid module ID " + id);
    }

    public record Section(String id, List<Entry> entries) {
        public Section {
            checkId(id);
            entries = List.copyOf(entries);
            if (entries.isEmpty()) throw new IllegalArgumentException("Empty section " + id);
        }
    }

    /** Order is global. Changing the menu must never change the order of drawing. */
    public record Entry(int order, Class<? extends Module> type, Supplier<? extends Module> factory) {
        public Entry {
            if (order < 0) throw new IllegalArgumentException("Invalid draw order");
            Objects.requireNonNull(type);
            Objects.requireNonNull(factory);
        }

        public String key() { return type.getSimpleName(); }

        Module create() {
            Module module = factory.get();
            if (module.getClass() != type || !key().equals(module.getName())) {
                throw new IllegalStateException("Declaration does not match " + type.getName());
            }
            return module;
        }
    }

    public static Section section(String id, Entry... entries) { return new Section(id, List.of(entries)); }

    public static <M extends Module> Entry entry(int order, Class<M> type, Supplier<M> factory) {
        return new Entry(order, type, factory);
    }
}
