var step = 0;
var mint = true;
var count = 0;
var finished = false;

function start() {
    var player = cm.getPlayer();
    player.deliverPendingMesoNotes();
    cm.sendSimple("#e金币兑换#n\r\n每张凭证 = #b1亿金币#k，无手续费。\r\n"
        + "当前金币：#b" + player.getMeso() + "#k\r\n"
        + "背包凭证：#b" + player.getInventory(Java.type("client.inventory.InventoryType").ETC).countById(4000999)
        + "#k 张　待领取：#b" + player.getPendingMesoNotes() + "#k 张\r\n"
        + "金币超限时自动兑换；背包满则保留待领取。\r\n\r\n"
        + "#L0#金币兑换凭证#l\r\n#L1#凭证兑回金币#l\r\n#L2#领取待领取凭证#l");
}

function finish(message) {
    finished = true;
    cm.sendOk(message);
    cm.dispose();
}

function action(mode, type, selection) {
    if (finished) return;
    if (mode !== 1) { finished = true; cm.dispose(); return; }
    if (step === 0 && type === 4) {
        if (selection === 2) {
            var delivered = cm.getPlayer().deliverPendingMesoNotes();
            finish("本次领取 " + delivered + " 张，仍待领取 " + cm.getPlayer().getPendingMesoNotes()
                + " 张。若背包已满，请在其他栏留出空间。");
            return;
        }
        if (selection !== 0 && selection !== 1) { finished = true; cm.dispose(); return; }
        mint = selection === 0;
        step = 1;
        cm.sendGetNumber((mint ? "金币兑换凭证" : "凭证兑回金币")
            + "：每张1亿，无手续费。\r\n请输入张数（1至20）。", 1, 1, 20);
    } else if (step === 1 && type === 3 && selection >= 1 && selection <= 20 && Math.floor(selection) === selection) {
        count = selection;
        step = 2;
        cm.sendYesNo("确定" + (mint ? "支付" : "获得") + " #b" + count
            + "亿金币#k，" + (mint ? "兑换" : "消耗") + " #b" + count + "张凭证#k？\r\n无手续费。");
    } else if (step === 2 && type === 1) {
        step = 3;
        finish(cm.getPlayer().exchangeMesoNotes(mint, count));
    } else {
        finished = true;
        cm.dispose();
    }
}
