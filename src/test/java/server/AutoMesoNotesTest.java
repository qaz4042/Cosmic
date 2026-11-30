package server;

import client.Character;
import client.Client;
import client.command.commands.gm0.MesoNoteCommand;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import constants.inventory.ItemConstants;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutoMesoNotesTest {
    private MockedStatic<ItemInformationProvider> provider;
    private MockedStatic<TimerManager> timers;
    private ItemInformationProvider ii;
    private Character chr;
    private Client client;
    private Inventory etc;
    private AtomicInteger mesos;
    private final List<Runnable> tasks = new ArrayList<>();

    @BeforeAll
    static void initializeProvider() throws Exception {
        ShopInventoryActionsTest.initializeProviderWithoutDatabase();
    }

    private void field(String name, Object value) throws Exception {
        var field = Character.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(chr, value);
    }

    @BeforeEach
    void setup() throws Exception {
        provider = mockStatic(ItemInformationProvider.class);
        ii = mock(ItemInformationProvider.class);
        provider.when(ItemInformationProvider::getInstance).thenReturn(ii);
        timers = mockStatic(TimerManager.class);
        TimerManager timer = mock(TimerManager.class);
        timers.when(TimerManager::getInstance).thenReturn(timer);
        when(timer.schedule(any(Runnable.class), anyLong())).thenAnswer(call -> {
            tasks.add(call.getArgument(0)); return null;
        });
        chr = mock(Character.class);
        client = mock(Client.class);
        etc = new Inventory(chr, InventoryType.ETC, (byte) 4);
        mesos = new AtomicInteger(2_000_000_000);
        field("meso", mesos);
        field("petLock", new ReentrantLock(true));
        field("mesoNoteDeliveryScheduled", new AtomicBoolean());
        when(client.getPlayer()).thenReturn(chr);
        when(chr.getClient()).thenReturn(client);
        when(chr.getCashShop()).thenReturn(mock(CashShop.class));
        when(chr.getInventory(InventoryType.ETC)).thenReturn(etc);
        when(chr.getMeso()).thenAnswer(call -> mesos.get());
        when(chr.isLoggedin()).thenReturn(true);
        doCallRealMethod().when(chr).gainMeso(anyInt(), anyBoolean(), anyBoolean(), anyBoolean());
        doCallRealMethod().when(chr).gainMeso(anyInt(), anyBoolean());
        doCallRealMethod().when(chr).gainMeso(anyInt());
        doCallRealMethod().when(chr).getPendingMesoNotes();
        doCallRealMethod().when(chr).requestMesoNoteDelivery();
        doCallRealMethod().when(chr).deliverPendingMesoNotes();
    }

    @AfterEach
    void closeMocks() { timers.close(); provider.close(); }

    private long wealth() {
        return (long) mesos.get() + (chr.getPendingMesoNotes() + etc.countById(MesoNotes.ITEM_ID)) * MesoNotes.VALUE;
    }

    @Test
    void twoBillionPlusTwoHundredMillionKeepsCashAndIssuesTwoNotes() {
        chr.gainMeso(200_000_000);
        assertEquals(2_000_000_000, mesos.get());
        assertEquals(2, chr.getPendingMesoNotes());
        assertEquals(1, tasks.size());
        tasks.remove(0).run();
        assertEquals(0, chr.getPendingMesoNotes());
        assertEquals(2, etc.countById(MesoNotes.ITEM_ID));
        Item note = etc.findById(MesoNotes.ITEM_ID);
        assertEquals(ItemConstants.LOCK | ItemConstants.UNTRADEABLE, note.getFlag());
        assertEquals(2_200_000_000L, wealth());
    }

    @Test
    void oneMesoPastTheLimitConvertsExistingCashWithoutDroppingTheCredit() {
        mesos.set(Integer.MAX_VALUE);
        chr.gainMeso(1, false);
        assertEquals(2_047_483_648, mesos.get());
        assertEquals(1, chr.getPendingMesoNotes());
        assertEquals(2_147_483_648L, wealth());
    }

    @Test
    void ordinaryCreditsDebitsAndExactCapNeverConvert() {
        chr.gainMeso(147_483_647, false);
        assertEquals(Integer.MAX_VALUE, mesos.get());
        chr.gainMeso(-100, false);
        assertEquals(Integer.MAX_VALUE - 100, mesos.get());
        chr.gainMeso(Integer.MIN_VALUE, false);
        assertEquals(0, mesos.get());
        assertEquals(0, chr.getPendingMesoNotes());
        assertTrue(tasks.isEmpty());
    }

    @Test
    void fullBagKeepsPendingNotesAndStatusCommandClaimsThemAfterSpaceIsFreed() {
        for (short slot = 1; slot <= 4; slot++) etc.addItemFromDB(new Item(4000000, slot, (short) 1));
        chr.gainMeso(200_000_000, false);
        tasks.remove(0).run();
        assertEquals(2, chr.getPendingMesoNotes());
        assertEquals(2_200_000_000L, wealth());
        etc.removeSlot((short) 1);
        new MesoNoteCommand().execute(client, new String[]{});
        assertEquals(2, etc.countById(MesoNotes.ITEM_ID));
        assertEquals(0, chr.getPendingMesoNotes());
        assertEquals(0, chr.deliverPendingMesoNotes()); // repeated claim never duplicates
        assertEquals(2_200_000_000L, wealth());
    }

    @Test
    void existingStacksAreFilledBeforeEmptySlots() {
        Item note = new Item(MesoNotes.ITEM_ID, (short) 1, (short) 99);
        etc.addItemFromDB(note);
        chr.gainMeso(200_000_000, false);
        chr.deliverPendingMesoNotes();
        assertEquals(100, note.getQuantity());
        assertEquals(1, etc.getItem((short) 2).getQuantity());
        assertEquals(0, chr.getPendingMesoNotes());
    }

    @Test
    void logoutOrMapTransitionKeepsUndeliveredValue() {
        chr.gainMeso(200_000_000, false);
        when(chr.isLoggedin()).thenReturn(false);
        assertEquals(0, chr.deliverPendingMesoNotes());
        when(chr.isLoggedin()).thenReturn(true);
        when(chr.isChangingMaps()).thenReturn(true);
        assertEquals(0, chr.deliverPendingMesoNotes());
        assertEquals(2, chr.getPendingMesoNotes());
        when(chr.isChangingMaps()).thenReturn(false);
        assertEquals(2, chr.deliverPendingMesoNotes());
    }

    @Test
    void realShopBulkSaleAtReportedBalancePreservesAllProceeds() throws Exception {
        var ctor = Shop.class.getDeclaredConstructor(int.class, int.class);
        ctor.setAccessible(true);
        Shop shop = ctor.newInstance(1338, 9090000);
        when(chr.getShop()).thenReturn(shop);
        Inventory equip = new Inventory(chr, InventoryType.EQUIP, (byte) 96);
        when(chr.getInventory(InventoryType.EQUIP)).thenReturn(equip);
        equip.addItemFromDB(new Item(1302024, (short) 1, (short) 1));
        when(ii.getPrice(1302024, 1)).thenReturn(40_000);
        mesos.set(2_147_481_852);
        ShopInventoryActions.sellAll(client, 9090000, List.of(
                new ShopInventoryActions.Sale((byte) 1, (short) 1, 1302024, (short) 1)));
        assertNull(equip.getItem((short) 1));
        assertEquals(2_047_521_852, mesos.get());
        assertEquals(1, chr.getPendingMesoNotes());
        tasks.remove(0).run();
        assertEquals(1, etc.countById(MesoNotes.ITEM_ID));
        assertEquals(2_147_521_852L, wealth());
    }

    @Test
    void concurrentCreditsCannotOverwriteCashOrPendingNotes() {
        doNothing().when(chr).requestMesoNoteDelivery(); // timer static mocks are thread-local
        var a = CompletableFuture.runAsync(() -> chr.gainMeso(200_000_000, false));
        var b = CompletableFuture.runAsync(() -> chr.gainMeso(200_000_000, false));
        a.join(); b.join();
        assertEquals(4, chr.getPendingMesoNotes());
        assertEquals(2_400_000_000L, wealth());
    }

    @Test
    void jdbcBalanceSnapshotRoundTripRetainsPendingValue() throws Exception {
        chr.gainMeso(200_000_000, false);
        PreparedStatement ps = mock(PreparedStatement.class);
        var save = Character.class.getDeclaredMethod("saveMesoBalances", PreparedStatement.class);
        save.setAccessible(true);
        save.invoke(chr, ps);
        verify(ps).setInt(22, 2_000_000_000);
        verify(ps).setLong(56, 2L);
        mesos.set(0);
        field("pendingMesoNotes", 0L);
        ResultSet rs = mock(ResultSet.class);
        when(rs.getInt("meso")).thenReturn(2_000_000_000);
        when(rs.getLong("meso_notes_pending")).thenReturn(2L);
        var load = Character.class.getDeclaredMethod("loadMesoBalances", ResultSet.class);
        load.setAccessible(true);
        load.invoke(chr, rs);
        assertEquals(2_200_000_000L, wealth());
        assertEquals(2, chr.deliverPendingMesoNotes());
        assertEquals(2_200_000_000L, wealth());
    }

    @Test
    void conversionArithmeticConservesValueAcrossIntBoundaries() {
        Random random = new Random(83);
        for (int i = 0; i < 10_000; i++) {
            int balance = random.nextInt(Integer.MAX_VALUE);
            int gain = random.nextInt(Integer.MAX_VALUE);
            var credit = MesoNotes.credit(balance, gain);
            assertTrue(credit.mesos() >= 0);
            assertEquals((long) balance + gain, credit.mesos() + (long) credit.notes() * MesoNotes.VALUE);
        }
        assertEquals(22, MesoNotes.credit(Integer.MAX_VALUE, Integer.MAX_VALUE).notes());
    }
}
