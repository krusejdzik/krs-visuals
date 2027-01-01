package pl.krs.visuals.screen;

import com.google.gson.JsonPrimitive;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.util.Pl;

import static net.minecraft.screen.slot.SlotActionType.*;
import static org.junit.jupiter.api.Assertions.*;

class SlotLockTest {
    @BeforeAll static void bootstrap() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    private final SlotLock lock = new SlotLock();
    private final SimpleInventory player = new SimpleInventory(41);
    private final SimpleInventory chest = new SimpleInventory(54);

    private BoolSetting setting(int index) { return (BoolSetting) lock.getSettings().get(index); }

    private Slot occupied(int index) {
        player.setStack(index, new ItemStack(Items.DIAMOND, 12));
        var slot = new Slot(player, index, 0, 0);
        slot.id = 36 + index;
        return slot;
    }

    @Test void allSubsetsUseOneBasedKeysAndStayLocalAcrossToggles() {
        assertFalse(lock.isEnabled());
        assertEquals(9, lock.getSettings().size());
        for (int i = 0; i < 9; i++) {
            assertEquals("Lock slot " + (i + 1), setting(i).getName());
            assertTrue(Pl.has(setting(i).getName()));
            assertFalse(setting(i).isOn());
        }
        lock.setEnabled(true);
        for (int mask = 0; mask < 512; mask++) {
            for (int i = 0; i < 9; i++) setting(i).fromJson(new JsonPrimitive((mask & (1 << i)) != 0));
            for (int i = 0; i < 9; i++) assertEquals((mask & (1 << i)) != 0, lock.locked(i));
        }
        assertFalse(lock.locked(-1));
        assertFalse(lock.locked(9));
        assertFalse(lock.locked(40));
        setting(8).fromJson(new JsonPrimitive("false"));
        assertTrue(lock.locked(8));
        lock.setEnabled(false);
        assertEquals(-1, lock.hand(8, 8));
        assertEquals(-1, lock.affected(player, occupied(0), 1, THROW, ItemStack.EMPTY));
        lock.setEnabled(true);
        assertTrue(lock.locked(8));
        setting(8).toggle();
        assertFalse(lock.locked(8));
        assertTrue(lock.locked(7));
    }

    @Test void dropAndOffhandSwapCheckBothSidesOfASameTickSelectionChange() {
        lock.setEnabled(true);
        setting(2).set(true);
        assertEquals(2, lock.hand(2, 2));
        assertEquals(2, lock.hand(2, 0));
        assertEquals(2, lock.hand(0, 2));
        assertEquals(-1, lock.hand(0, 8));
    }

    @Test void pickBlockOnAFullBarCannotReplaceThePreviouslySelectedSlotInTheSameTick() {
        lock.setEnabled(true);
        setting(0).set(true);
        for (int i = 0; i < 9; i++) occupied(i);
        assertEquals(0, lock.pick(player, 1, 0, 1));
        assertEquals(0, lock.pick(player, 0, 1, 0));
        assertEquals(-1, lock.pick(player, 1, 1, 1));
        assertEquals(-1, lock.pick(player, 2, 1, 2));
        player.setStack(8, ItemStack.EMPTY);
        assertEquals(-1, lock.pick(player, 1, 0, 8));
        lock.setEnabled(false);
        assertEquals(-1, lock.pick(player, 1, 0, 1));
    }

    @Test void hoveredSlotWinsOverSelectionAndWindowNumberForDropsDragsAndSwaps() {
        Slot first = occupied(0), last = occupied(8), free = occupied(1);
        last.id = 89; // double chest
        lock.setEnabled(true);
        setting(0).set(true);
        setting(8).set(true);
        for (SlotActionType action : new SlotActionType[]{THROW, PICKUP, QUICK_MOVE, QUICK_CRAFT, SWAP}) {
            for (int button : new int[]{0, 1, 40}) {
                assertEquals(0, lock.affected(player, first, button, action, ItemStack.EMPTY));
                assertEquals(8, lock.affected(player, last, button, action, ItemStack.EMPTY));
            }
        }
        Slot other = new Slot(chest, 0, 0, 0);
        chest.setStack(0, new ItemStack(Items.DIAMOND));
        for (Slot slot : new Slot[]{other, free, occupied(9), occupied(36), occupied(40)}) {
            assertEquals(-1, lock.affected(player, slot, 1, THROW, ItemStack.EMPTY));
            assertEquals(-1, lock.affected(player, slot, 0, QUICK_MOVE, ItemStack.EMPTY));
            assertEquals(-1, lock.affected(player, slot, 40, SWAP, ItemStack.EMPTY));
            assertEquals(8, lock.affected(player, slot, 8, SWAP, ItemStack.EMPTY));
        }
        assertEquals(0, lock.affected(player, new Slot(chest, 5, 0, 0), 0, SWAP, ItemStack.EMPTY));
        assertEquals(-1, lock.affected(player, null, 0, THROW, new ItemStack(Items.DIAMOND)));
    }

    @Test void doubleClickElsewhereCannotCollectALockedStackButUnrelatedItemsStillWork() {
        lock.setEnabled(true);
        setting(4).set(true);
        Slot elsewhere = new Slot(chest, 7, 0, 0);
        ItemStack cursor = new ItemStack(Items.DIAMOND, 3);
        assertEquals(-1, lock.affected(player, new Slot(player, 4, 0, 0), 0, PICKUP, cursor));
        occupied(4);
        assertEquals(4, lock.affected(player, elsewhere, 0, PICKUP_ALL, cursor));
        assertEquals(-1, lock.affected(player, elsewhere, 0, PICKUP_ALL, new ItemStack(Items.COAL)));
        assertEquals(-1, lock.affected(player, elsewhere, 0, PICKUP_ALL, ItemStack.EMPTY));
        assertEquals(-1, lock.affected(player, elsewhere, 0, PICKUP, cursor));
        assertEquals(12, player.getStack(4).getCount());
        assertEquals(3, cursor.getCount());
    }
}
