package pl.krs.visuals.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeDisplayEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import pl.krs.visuals.mixin.CreativeSlotAccessor;
import pl.krs.visuals.mixin.SelectedSlotAccessor;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.util.Lang;

import java.util.StringJoiner;
import java.util.function.Predicate;

/** Refuse local inventory actions before the game predicts them. Never move or restore a stack. */
public final class SlotLock extends Module {
    private final BoolSetting[] slots = new BoolSetting[PlayerInventory.HOTBAR_SIZE];
    private boolean pickPending;

    public SlotLock() {
        super("SlotLock", "Choose hotbar slots to lock. You can still use an item. Unlock its slot to move or drop it.", Category.SCREEN);
        for (int i = 0; i < slots.length; i++) slots[i] = add(new BoolSetting("Lock slot " + (i + 1), false));
    }

    @Override protected void onDisable() { pickPending = false; }

    @Override public void leaveWorld() {
        super.leaveWorld();
        pickPending = false;
    }

    @Override public String getNote() {
        var numbers = new StringJoiner(", ");
        for (int i = 0; i < slots.length; i++) if (slots[i].isOn()) numbers.add(Integer.toString(i + 1));
        if (numbers.length() == 0) return Lang.t("Wybierz co najmniej jeden slot.", "Choose at least one slot.");
        return (isEnabled() ? Lang.t("Zablokowane sloty • ", "Locked slots • ") : Lang.t("Blokada wyłączona • ", "Lock off • ")) + numbers;
    }

    private static SlotLock active() {
        SlotLock lock = ModuleManager.get(SlotLock.class);
        return lock != null && lock.isEnabled() && mc.player != null && !ModuleManager.onStage() ? lock : null;
    }

    boolean locked(int index) {
        return index >= 0 && index < slots.length && isEnabled() && slots[index].isOn();
    }

    // Container IDs vary with the window. Creative's inventory tab wraps the real player slots.
    static int index(Inventory inventory, Slot slot) {
        if (slot instanceof CreativeSlotAccessor wrapper) slot = wrapper.krs$originalSlot();
        return slot != null && slot.inventory == inventory ? slot.getIndex() : -1;
    }

    int matching(Inventory inventory, Predicate<ItemStack> matches) {
        for (int i = 0; i < slots.length; i++) {
            if (!locked(i)) continue;
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && matches.test(stack)) return i;
        }
        return -1;
    }

    int affected(Inventory inventory, Slot slot, int button, SlotActionType action, ItemStack cursor) {
        int source = index(inventory, slot);
        if (locked(source) && slot.hasStack()) return source;
        // A number key can take from the hotbar even when the mouse is over a chest or an empty slot.
        if (action == SlotActionType.SWAP && locked(button)) return button;
        if (action == SlotActionType.PICKUP_ALL && !cursor.isEmpty())
            return matching(inventory, stack -> ItemStack.areItemsAndComponentsEqual(stack, cursor));
        return -1;
    }

    private static boolean refuse(int index) {
        if (index < 0) return false;
        String message = Lang.t("Slot %d jest zablokowany", "Hotbar slot %d is locked").formatted(index + 1);
        mc.inGameHud.setOverlayMessage(Text.literal(message), false);
        return true;
    }

    public static boolean blockClick(Slot slot, int button, SlotActionType action) {
        SlotLock lock = active();
        return lock != null && refuse(lock.affected(mc.player.getInventory(), slot, button, action, mc.player.currentScreenHandler.getCursorStack()));
    }

    // A number key and Q or F can occur in one tick, before the new selection reaches the server.
    int hand(int selected, int lastSent) {
        return locked(selected) ? selected : locked(lastSent) ? lastSent : -1;
    }

    private static int lastSent() {
        return ((SelectedSlotAccessor) mc.interactionManager).krs$lastSelectedSlot();
    }

    public static boolean blockHand() {
        SlotLock lock = active();
        if (lock == null || mc.interactionManager == null) return false;
        return refuse(lock.hand(mc.player.getInventory().getSelectedSlot(), lastSent())) || lock.waitingForPick();
    }

    // On a full bar the server starts its search at the last synchronized slot, which can
    // differ from the client's starting point if a number and Pick Block were pressed together.
    int pick(Inventory inventory, int selected, int lastSent, int target) {
        if (inventory.getStack(target).isEmpty()) return -1;
        if (locked(target)) return target;
        if (selected == lastSent || lastSent < 0 || lastSent >= slots.length) return -1;
        for (int i = 0; i < slots.length; i++) {
            int index = (lastSent + i) % slots.length;
            if (!inventory.getStack(index).hasEnchantments()) return locked(index) ? index : -1;
        }
        return locked(lastSent) ? lastSent : -1;
    }

    // Pick Block can select a protected stack on the server before the client sees it.
    // An invalid target may go unanswered. Changing slots explicitly also settles the selection.
    private boolean waitingForPick() {
        if (!pickPending || matching(mc.player.getInventory(), stack -> true) < 0) return false;
        String message = Lang.t("Poczekaj na serwer lub wybierz inny slot", "Wait for the server or select another slot");
        mc.inGameHud.setOverlayMessage(Text.literal(message), false);
        return true;
    }

    public static void selectionSynced() {
        SlotLock lock = active();
        if (lock != null) lock.pickPending = false;
    }

    public static boolean blockPick() {
        SlotLock lock = active();
        if (lock == null || mc.interactionManager == null) return false;
        PlayerInventory inventory = mc.player.getInventory();
        if (lock.matching(inventory, stack -> true) < 0) return false;
        if (lock.waitingForPick()) return true;
        int target = inventory.getSwappableHotbarSlot();
        if (refuse(lock.pick(inventory, inventory.getSelectedSlot(), lastSent(), target))) return true;
        lock.pickPending = true;
        return false;
    }

    public static boolean blockReplacement() {
        SlotLock lock = active();
        return lock != null && refuse(lock.matching(mc.player.getInventory(), stack -> true));
    }

    public static boolean blockRecipe(RecipeDisplayEntry recipe) {
        SlotLock lock = active();
        if (lock == null) return false;
        var ingredients = recipe.craftingRequirements();
        return refuse(lock.matching(mc.player.getInventory(), stack -> PlayerInventory.usableWhenFillingSlot(stack)
                && (ingredients.isEmpty() || ingredients.get().stream().anyMatch(ingredient -> ingredient.test(stack)))));
    }

    public static boolean blockTrade(TradeOffer offer) {
        SlotLock lock = active();
        return lock != null && refuse(lock.matching(mc.player.getInventory(), stack -> offer.getFirstBuyItem().matches(stack)
                || offer.getSecondBuyItem().isPresent() && offer.getSecondBuyItem().get().matches(stack)));
    }

    public static void drawBar(DrawContext context, int x, int y) {
        SlotLock lock = active();
        if (lock == null || mc.getCameraEntity() != mc.player || mc.player.isSpectator()) return;
        for (int i = 0; i < lock.slots.length; i++) if (lock.locked(i)) mark(context, x + 20 * i, y);
    }

    public static void drawSlot(DrawContext context, Slot slot) {
        SlotLock lock = active();
        if (lock != null && lock.locked(index(mc.player.getInventory(), slot))) mark(context, slot.x, slot.y);
    }

    /** Top right, clear of the slot number, durability bar and stack count. */
    private static void mark(DrawContext context, int x, int y) {
        int gold = 0xFFFFD469, edge = 0xFF422B15;
        context.fill(x + 11, y - 1, x + 16, y + 3, edge);
        context.fill(x + 10, y + 2, x + 17, y + 7, edge);
        context.fill(x + 12, y, x + 15, y + 3, gold);
        context.fill(x + 13, y + 1, x + 14, y + 3, edge);
        context.fill(x + 11, y + 3, x + 16, y + 6, gold);
        context.fill(x + 13, y + 4, x + 14, y + 5, edge);
    }
}
