package pl.krs.visuals.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.ModeSetting;

import java.lang.management.ManagementFactory;

/** -Dkrs.bench=windows: what windows with items cost, in the game's look and in ours. Frames per second, work and memory of one frame. */
public final class WindowBench {
    private static final String[] LOOKS = {"gra", "Glass", "Neon", "Slate", "Night sky", "gra"};
    private static final String[] WINDOWS = {"plecak", "skrzynia", "handel", "kreatywny"};
    private static final int STEP = 80, FROM = 20;
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static int t = -100, frames;
    private static long longest, first, work, memory, began, t0, m0;

    private WindowBench() {}

    public static void init() {
        if (!"windows".equals(System.getProperty("krs.bench"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(WindowBench::tick);
        ScreenEvents.BEFORE_INIT.register((mc, s, w, h) -> {
            ScreenEvents.beforeRender(s).register((a, b, c, d, e) -> { m0 = THREADS.getCurrentThreadAllocatedBytes(); t0 = System.nanoTime(); });
            ScreenEvents.afterRender(s).register((a, b, c, x, e) -> { long d = System.nanoTime() - t0; longest = Math.max(longest, d); work += d; memory += THREADS.getCurrentThreadAllocatedBytes() - m0; frames++; });
        });
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || t++ < 0) return;
        mc.options.pauseOnLostFocus = false;
        int n = (t - 1) / STEP, k = (t - 1) % STEP, look = n / WINDOWS.length, window = n % WINDOWS.length;
        if (look >= LOOKS.length) { mc.scheduleStop(); return; }
        if (k == 0) {
            if (window == 0) {
                for (Module m : ModuleManager.getModules()) if (m.isEnabled()) m.setEnabled(false);
                Module m = ModuleManager.getByName("Windows");
                m.setEnabled(look > 0 && look < LOOKS.length - 1);
                if (m.isEnabled()) ((ModeSetting) m.getSettings().getFirst()).set(LOOKS[look]);
            }
            mc.setScreen(null); // as a player: a moment without any window first
        }
        if (k == 8) { longest = 0; open(mc, WINDOWS[window]); }
        if (k == FROM) { first = longest; frames = 0; work = 0; memory = 0; began = System.nanoTime(); }
        if (k == STEP - 1 && frames > 0) KrsVisuals.LOGGER.info("KRS BENCH {} {}: {} fps, {} us, {} KB, opening {} us", LOOKS[look], WINDOWS[window], Math.round(frames * 1e9 / (System.nanoTime() - began)), work / frames / 1000, memory / frames / 1024, first / 1000);
    }

    private static void open(MinecraftClient mc, String w) {
        switch (w) {
            case "plecak" -> mc.setScreen(new InventoryScreen(mc.player));
            case "kreatywny" -> mc.setScreen(new CreativeInventoryScreen(mc.player, mc.world.getEnabledFeatures(), true));
            case "skrzynia" -> {
                HandledScreens.open(ScreenHandlerType.GENERIC_9X6, mc, 91, Text.literal("Skrzynia"));
                for (int i = 0; i < 54; i++) mc.player.currentScreenHandler.slots.get(i).setStackNoCallbacks(new ItemStack(i % 2 == 0 ? Items.DIAMOND : Items.BREAD, 1 + i));
            }
            default -> {
                HandledScreens.open(ScreenHandlerType.MERCHANT, mc, 92, Text.literal("Handel"));
                var offers = new TradeOfferList();
                for (int i = 0; i < 9; i++) offers.add(new TradeOffer(new TradedItem(Items.EMERALD, 3 + i), new ItemStack(Items.BOOKSHELF), 12, 2, 0.05f));
                ((MerchantScreenHandler) mc.player.currentScreenHandler).setOffers(offers);
            }
        }
    }
}
