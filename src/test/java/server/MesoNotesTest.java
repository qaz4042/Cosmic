package server;

import client.Character;
import client.Client;
import client.command.commands.gm0.MesoNoteCommand;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import constants.inventory.ItemConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.CompletableFuture;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MesoNotesTest {
    private Character chr;
    private Client client;
    private Inventory etc;
    private AtomicInteger mesos;
    private MockedStatic<ItemInformationProvider> provider;

    @BeforeAll
    static void initializeProvider() throws Exception {
        ShopInventoryActionsTest.initializeProviderWithoutDatabase();
    }

    @AfterEach
    void closeProvider() { provider.close(); }

    @BeforeEach
    void setup() throws Exception {
        provider = mockStatic(ItemInformationProvider.class);
        ItemInformationProvider ii = mock(ItemInformationProvider.class);
        provider.when(ItemInformationProvider::getInstance).thenReturn(ii);
        chr = mock(Character.class);
        client = mock(Client.class);
        etc = new Inventory(chr, InventoryType.ETC, (byte) 4);
        mesos = new AtomicInteger(2_147_481_852);
        when(client.getPlayer()).thenReturn(chr);
        when(chr.getClient()).thenReturn(client);
        when(chr.getCashShop()).thenReturn(mock(CashShop.class));
        when(chr.isAlive()).thenReturn(true);
        when(chr.getInventory(InventoryType.ETC)).thenReturn(etc);
        when(chr.getMeso()).thenAnswer(call -> mesos.get());
        doAnswer(call -> { mesos.addAndGet(call.getArgument(0, Integer.class)); return null; })
                .when(chr).gainMeso(anyInt(), eq(false));
        var lock = Character.class.getDeclaredField("petLock");
        lock.setAccessible(true);
        lock.set(chr, new ReentrantLock(true));
        doCallRealMethod().when(chr).exchangeMesoNotes(anyBoolean(), anyInt());
    }

    private Item note(int slot, int count) {
        Item item = new Item(MesoNotes.ITEM_ID, (short) slot, (short) count);
        item.setFlag((short) (ItemConstants.LOCK | ItemConstants.UNTRADEABLE));
        etc.addItemFromDB(item);
        return item;
    }

    @Test
    void mintAndRedeemConserveValueAndApplyPermanentProtection() {
        assertTrue(chr.exchangeMesoNotes(true, 20).contains("已兑换20张"));
        assertEquals(147_481_852, mesos.get());
        Item notes = etc.findById(MesoNotes.ITEM_ID);
        assertEquals(20, notes.getQuantity());
        assertEquals(ItemConstants.LOCK | ItemConstants.UNTRADEABLE, notes.getFlag());
        assertTrue(chr.exchangeMesoNotes(false, 20).contains("已兑回20张"));
        assertEquals(2_147_481_852, mesos.get());
        assertNull(etc.findById(MesoNotes.ITEM_ID));
    }

    @Test
    void capFailurePreservesNotesAndBalance() {
        Item notes = note(1, 3);
        assertTrue(chr.exchangeMesoNotes(false, 1).contains("超过上限"));
        assertEquals(3, notes.getQuantity());
        assertEquals(2_147_481_852, mesos.get());
        verify(chr, never()).gainMeso(anyInt(), anyBoolean());
    }

    @Test
    void insufficientFundsAndInvalidQuantitiesNeverMint() {
        mesos.set(MesoNotes.VALUE - 1);
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("金币不足"));
        for (int count : new int[]{0, -1, 21, Integer.MAX_VALUE}) {
            assertTrue(chr.exchangeMesoNotes(true, count).contains("1至20"));
        }
        assertEquals(MesoNotes.VALUE - 1, mesos.get());
        assertEquals(0, etc.countById(MesoNotes.ITEM_ID));
    }

    @Test
    void fullBagDoesNotChargeButCanTopUpAnExistingStack() {
        for (int slot = 1; slot <= 4; slot++) {
            etc.addItemFromDB(new Item(4000000, (short) slot, (short) 1));
        }
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("留出1格"));
        assertEquals(2_147_481_852, mesos.get());
        etc.removeSlot((short) 1);
        note(1, 90);
        assertTrue(chr.exchangeMesoNotes(true, 10).contains("已兑换10张"));
        assertEquals(100, etc.countById(MesoNotes.ITEM_ID));
        assertEquals(1_147_481_852, mesos.get());
    }

    @Test
    void redemptionSpansStacksAndRejectsRepeatedOrOrdinaryItems() {
        mesos.set(0);
        note(1, 1);
        note(2, 2);
        etc.addItemFromDB(new Item(4011006, (short) 3, (short) 20)); // icon donor is not currency
        assertTrue(chr.exchangeMesoNotes(false, 3).contains("已兑回3张"));
        assertEquals(300_000_000, mesos.get());
        assertEquals(0, etc.countById(MesoNotes.ITEM_ID));
        assertTrue(chr.exchangeMesoNotes(false, 1).contains("数量不足"));
        assertEquals(300_000_000, mesos.get());
        assertEquals(20, etc.getItem((short) 3).getQuantity());
    }

    @Test
    void shopAndDialogueBlockExchange() {
        when(chr.getShop()).thenReturn(mock(Shop.class));
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("关闭商店"));
        when(chr.getShop()).thenReturn(null);
        when(chr.isChangingMaps()).thenReturn(true);
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("关闭商店"));
        assertEquals(0, etc.countById(MesoNotes.ITEM_ID));
        verify(chr, never()).gainMeso(anyInt(), anyBoolean());
    }

    @Test
    void onlyTheMesoNoteNpcCanExchangeDuringDialogue() {
        var cm = mock(scripting.npc.NPCConversationManager.class);
        when(client.getCM()).thenReturn(cm);
        when(cm.getScriptName()).thenReturn("item_guide");
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("关闭商店"));
        when(cm.getScriptName()).thenReturn("meso_notes");
        assertTrue(chr.exchangeMesoNotes(true, 1).contains("已兑换1张"));
        assertEquals(1, etc.countById(MesoNotes.ITEM_ID));
    }

    @Test
    void uiCommandOpensDedicatedNpcAndRejectsAnOpenShop() {
        var api = mock(scripting.AbstractPlayerInteraction.class);
        when(client.getAbstractPlayerInteraction()).thenReturn(api);
        var command = new MesoNoteCommand();
        command.execute(client, new String[]{"ui"});
        verify(api).openNpc(9209000, "meso_notes");
        when(chr.getShop()).thenReturn(mock(Shop.class));
        command.execute(client, new String[]{"ui"});
        verify(api, times(1)).openNpc(anyInt(), anyString());
        verify(chr).dropMessage(eq(5), contains("关闭商店"));
    }

    @Test
    void commandDispatchesBothDirectionsAndRejectsInvalidInput() {
        var command = new MesoNoteCommand();
        command.execute(client, new String[]{"mint", "1"});
        command.execute(client, new String[]{"redeem", "1"});
        verify(chr).exchangeMesoNotes(true, 1);
        verify(chr).exchangeMesoNotes(false, 1);
        command.execute(client, new String[]{"mint", "99999999999999999999"});
        verify(chr).dropMessage(eq(5), contains("用法"));
        assertEquals(2_147_481_852, mesos.get());
    }

    @Test
    void concurrentMintsCannotSpendTheSameBalanceTwice() {
        mesos.set(1_000_000_000);
        note(1, 1);
        var first = CompletableFuture.supplyAsync(() -> chr.exchangeMesoNotes(true, 10));
        var second = CompletableFuture.supplyAsync(() -> chr.exchangeMesoNotes(true, 10));
        String a = first.join();
        String b = second.join();
        assertTrue(a.contains("金币不足") ^ b.contains("金币不足"));
        assertEquals(0, mesos.get());
        assertEquals(11, etc.countById(MesoNotes.ITEM_ID));
    }

    @Test
    void redemptionCanReachTheExactMesoLimit() {
        mesos.set(Integer.MAX_VALUE - 2_000_000_000);
        note(1, 20);
        assertTrue(chr.exchangeMesoNotes(false, 20).contains("已兑回20张"));
        assertEquals(Integer.MAX_VALUE, mesos.get());
        assertEquals(0, etc.countById(MesoNotes.ITEM_ID));
    }

    @Test
    void shippedItemDataHasOneDedicatedUnsellableUntradableStackableEntry() throws Exception {
        var document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(Path.of("wz/Item.wz/Etc/0400.img.xml").toFile());
        var xpath = XPathFactory.newInstance().newXPath();
        String entry = "/imgdir/imgdir[@name='04000999']";
        assertEquals("1", xpath.evaluate("count(" + entry + ")", document));
        for (String property : new String[]{"notSale", "tradeBlock"}) {
            assertEquals("1", xpath.evaluate(entry + "/imgdir/int[@name='" + property + "']/@value", document));
        }
        assertEquals("100", xpath.evaluate(entry + "/imgdir/int[@name='slotMax']/@value", document));
        assertEquals("-1", xpath.evaluate(entry + "/imgdir/int[@name='price']/@value", document));
    }
}
