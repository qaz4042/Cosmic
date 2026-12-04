package client.processor.npc;

import client.Character;
import client.Client;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import client.inventory.manipulator.InventoryManipulator;
import org.junit.jupiter.api.Test;
import server.DueyPackage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class DueyProcessorTest {
    @Test
    void failedInsertionLeavesPackageUnsettledAndRetryCreditsMesosOnce() {
        Client client = mock(Client.class);
        Character player = mock(Character.class);
        Inventory inventory = mock(Inventory.class);
        Item item = new Item(2000000, (short) 0, (short) 10);
        DueyPackage parcel = new DueyPackage(1, item);
        parcel.setMesos(500);

        when(client.getPlayer()).thenReturn(player);
        when(player.getInventory(InventoryType.USE)).thenReturn(inventory);
        when(player.canHoldMeso(500)).thenReturn(true);

        try (var manipulator = mockStatic(InventoryManipulator.class)) {
            manipulator.when(() -> InventoryManipulator.checkSpace(client, item)).thenReturn(true);
            manipulator.when(() -> InventoryManipulator.addFromDrop(client, item, false)).thenReturn(false, true);

            assertFalse(DueyProcessor.deliverPackage(client, parcel));
            verify(player, never()).gainMeso(500, false);
            assertTrue(DueyProcessor.deliverPackage(client, parcel));
            verify(player).gainMeso(500, false);
            verify(inventory, times(2)).unlockInventory();
        }
    }
}
