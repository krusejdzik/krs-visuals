package pl.krs.visuals.util;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Usual English short names of enchantments, e.g. "P4" for Protection IV (asked for by the user instead of Polish ones). */
public final class Enchants {
    public record Short(String text, boolean max, boolean curse, int order) {}

    /** In the order they are shown. */
    private static final String[] NAMES = {"protection P", "fire_protection FP", "blast_protection BP", "projectile_protection PP",
            "sharpness S", "smite SM", "bane_of_arthropods BA", "density D", "breach BR", "impaling IM", "power PW", "efficiency E",
            "thorns T", "feather_falling FF", "respiration R", "aqua_affinity AA", "depth_strider DS", "frost_walker FW", "soul_speed SS", "swift_sneak SW",
            "fire_aspect FA", "flame FL", "knockback KB", "punch PU", "looting L", "sweeping_edge SE", "wind_burst WB", "lunge LU",
            "fortune F", "silk_touch ST", "infinity INF", "loyalty LO", "riptide RI", "channeling CH", "multishot MS", "quick_charge QC", "piercing PI",
            "luck_of_the_sea LS", "lure LR", "unbreaking U", "mending M", "binding_curse CB", "vanishing_curse CV"};
    private static final Map<String, Integer> INDEX = new java.util.HashMap<>();

    static {
        for (int i = 0; i < NAMES.length; i++) INDEX.put(NAMES[i].substring(0, NAMES[i].indexOf(' ')), i);
    }

    private Enchants() {}

    /** By the very object the item carries: it never changes, a changed item gets another one. */
    private static final Map<Object, List<Short>> READY = new java.util.IdentityHashMap<>();

    /** Render thread only. */
    public static List<Short> of(ItemStack stack) {
        var all = stack.getEnchantments();
        if (all.isEmpty()) return List.of();
        List<Short> ready = READY.get(all);
        if (ready != null) return ready;
        if (READY.size() >= 64) READY.clear();
        READY.put(all, ready = List.copyOf(read(stack)));
        return ready;
    }

    private static List<Short> read(ItemStack stack) {
        List<Short> out = new ArrayList<>();
        for (var e : stack.getEnchantments().getEnchantmentEntries()) {
            RegistryEntry<Enchantment> entry = e.getKey();
            int level = e.getIntValue(), top = entry.value().getMaxLevel();
            var key = entry.getKey().orElse(null);
            Integer i = key == null || !key.getValue().getNamespace().equals("minecraft") ? null : INDEX.get(key.getValue().getPath());
            String name = i != null ? NAMES[i].substring(NAMES[i].indexOf(' ') + 1) : cut(entry.value().description().getString());
            out.add(new Short(top > 1 || level > 1 ? name + level : name, level >= top, entry.isIn(EnchantmentTags.CURSE), i == null ? NAMES.length : i));
        }
        out.sort(Comparator.comparingInt(Short::order));
        return out;
    }

    private static String cut(String s) { return s.length() > 2 ? s.substring(0, 2) : s; }
}
