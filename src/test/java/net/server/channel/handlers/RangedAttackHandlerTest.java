package net.server.channel.handlers;

import client.Character;
import client.Client;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import client.inventory.WeaponType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import provider.DataProvider;
import provider.DataProviderFactory;
import server.ItemInformationProvider;
import tools.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class RangedAttackHandlerTest {
    @BeforeAll
    static void initializeItemDataWithoutDatabase() throws Exception {
        try (var database = mockStatic(DatabaseConnection.class);
             var data = mockStatic(DataProviderFactory.class)) {
            Connection connection = mock(Connection.class);
            PreparedStatement statement = mock(PreparedStatement.class);
            when(connection.prepareStatement(anyString())).thenReturn(statement);
            when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
            database.when(DatabaseConnection::getConnection).thenReturn(connection);
            data.when(() -> DataProviderFactory.getDataProvider(any())).thenReturn(mock(DataProvider.class));
            Class.forName("server.ItemInformationProvider");
        }
    }

    @Test
    void spendsOnlyTheSelectedStackAndLeavesItAvailableToRefill() {
        Client client = mock(Client.class);
        Character player = mock(Character.class);
        ItemInformationProvider items = mock(ItemInformationProvider.class);
        Inventory inventory = new Inventory(player, InventoryType.USE, (byte) 24);
        when(client.getPlayer()).thenReturn(player);
        when(player.getInventory(InventoryType.USE)).thenReturn(inventory);
        when(player.getLevel()).thenReturn(50);
        when(items.getItemLevelReq(2070016)).thenReturn(50);
        Item first = new Item(2070016, (short) 1, (short) 10);
        Item selected = new Item(2070016, (short) 5, (short) 2);
        inventory.addItemFromDB(first);
        inventory.addItemFromDB(selected);

        var attack = new AbstractDealDamageHandler.AttackInfo();
        attack.hasSelectedStar = true;
        attack.selectedStarSlot = 5;
        attack.selectedStarId = 2070000;
        assertEquals(0, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 2));
        attack.selectedStarId = 2070016;
        when(player.getLevel()).thenReturn(49);
        assertEquals(0, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 2));
        when(player.getLevel()).thenReturn(50);
        assertEquals(0, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 3));
        assertEquals(2, selected.getQuantity());
        assertEquals(2070016, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 2));
        assertEquals(0, inventory.getItem((short) 5).getQuantity());
        assertEquals(0, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 2));
        assertEquals(10, first.getQuantity());

        attack.hasSelectedStar = false;
        assertEquals(2070016, RangedAttackHandler.consumeProjectile(client, items, WeaponType.CLAW, false, attack, 1, 2));
        assertEquals(8, first.getQuantity());
    }
}
