package pl.krs.visuals.module;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Validate all built-in declarations before constructing any module or installing a callback. */
public final class ModuleCatalog {
    private final List<ModulePack> packs;
    private final List<ModulePack.Entry> ordered;

    public ModuleCatalog(List<ModulePack> packs) {
        this.packs = List.copyOf(packs);
        Set<String> names = new HashSet<>(), ids = new HashSet<>();
        Set<Integer> order = new HashSet<>();
        List<ModulePack.Entry> entries = new ArrayList<>();
        for (ModulePack pack : this.packs) {
            unique(ids, pack.id());
            for (var section : pack.sections()) {
                unique(ids, pack.id() + "/" + section.id());
                for (var entry : section.entries()) {
                    unique(names, entry.key().toLowerCase(Locale.ROOT));
                    if (!order.add(entry.order())) throw new IllegalArgumentException("Duplicate draw order " + entry.order());
                    entries.add(entry);
                }
            }
        }
        entries.sort(Comparator.comparingInt(ModulePack.Entry::order));
        ordered = List.copyOf(entries);
    }

    private static void unique(Set<String> seen, String key) {
        if (!seen.add(key)) throw new IllegalArgumentException("Duplicate module ID " + key);
    }

    public List<ModulePack> packs() { return packs; }
    public List<ModulePack.Entry> entries() { return ordered; }

    public void install() {
        if (!ModuleManager.getModules().isEmpty()) throw new IllegalStateException("Modules already registered");
        for (var entry : ordered) ModuleManager.register(entry.create());
    }
}
