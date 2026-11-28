package client;

import client.inventory.InventoryType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class InventoryExpansionTest {
    @Test
    void regularTabsAllow192SlotsAndCashKeepsItsOriginalLimit() {
        Character player = Character.getDefault(mock(Client.class));
        for (InventoryType type : new InventoryType[]{InventoryType.EQUIP, InventoryType.USE,
                InventoryType.SETUP, InventoryType.ETC}) {
            player.getInventory(type).setSlotLimit(188);
            assertTrue(player.canGainSlots(type.getType(), 4));
            assertFalse(player.canGainSlots(type.getType(), 5));
        }
        player.getInventory(InventoryType.CASH).setSlotLimit(96);
        assertFalse(player.canGainSlots(InventoryType.CASH.getType(), 4));
    }
}
