package server;

import client.Character;
import client.Client;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import net.packet.Packet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatcher;
import server.maps.MapItem;
import server.maps.MapleMap;
import tools.PacketCreator;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class PetPickupFeedbackTest {
    @BeforeAll
    static void initializeProvider() throws Exception {
        ShopInventoryActionsTest.initializeProviderWithoutDatabase();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void petRetriesSilentlyAndManualPickupReportsFullInventory(boolean failsDuringInsertion) throws Exception {
        int itemId = 4000000;
        Character player = mock(Character.class);
        Client client = mock(Client.class);
        MapleMap map = mock(MapleMap.class);
        Inventory bag = new Inventory(player, InventoryType.ETC, (byte) 1);
        Item occupyingItem = new Item(failsDuringInsertion ? itemId : itemId + 1, (short) 1, (short) 1);
        bag.addItemFromDB(occupyingItem);

        var clientField = Character.class.getDeclaredField("client");
        clientField.setAccessible(true);
        clientField.set(player, client);
        when(client.getPlayer()).thenReturn(player);
        when(player.getInventory(InventoryType.ETC)).thenReturn(bag);
        when(player.getMap()).thenReturn(map);
        when(player.needQuestItem(0, itemId)).thenReturn(true);
        doCallRealMethod().when(player).pickupItem(any(MapItem.class), anyInt());
        doCallRealMethod().when(player).pickupItem(any(MapItem.class));

        Item item = new Item(itemId, (short) 0, (short) 1);
        MapItem drop = mock(MapItem.class);
        when(drop.canBePickedBy(player)).thenReturn(true);
        when(drop.getItem()).thenReturn(item);
        when(drop.getItemId()).thenReturn(itemId);

        try (var provider = mockStatic(ItemInformationProvider.class)) {
            ItemInformationProvider items = mock(ItemInformationProvider.class);
            provider.when(ItemInformationProvider::getInstance).thenReturn(items);
            when(items.getSlotMax(client, itemId)).thenReturn((short) 100);
            occupyingItem.setFlag((short) 1);

            player.pickupItem(drop, 0);
            player.pickupItem(drop, 0);
            verify(map, never()).pickItemDrop(any(), any());
            verify(player, times(2)).sendPacket(argThat(matches(PacketCreator.enableActions())));
            verify(player, never()).sendPacket(argThat(matches(PacketCreator.getShowInventoryFull())));
            verify(client, never()).sendPacket(any());

            player.pickupItem(drop);
            if (failsDuringInsertion) {
                verify(client).sendPacket(argThat(matches(PacketCreator.getShowInventoryFull())));
            } else {
                verify(player).sendPacket(argThat(matches(PacketCreator.getShowInventoryFull())));
            }

            bag.removeSlot((short) 1);
            player.pickupItem(drop, 0);
            verify(map).pickItemDrop(any(), eq(drop));
            verify(client).sendPacket(argThat(matches(PacketCreator.getShowItemGain(itemId, (short) 1))));
            assertEquals(1, bag.countById(itemId));
        }
    }

    private static ArgumentMatcher<Packet> matches(Packet expected) {
        return actual -> actual != null && Arrays.equals(expected.getBytes(), actual.getBytes());
    }
}
