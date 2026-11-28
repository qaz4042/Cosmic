var sourceJob;
var targets;
var target;
var awaitingChoice;
var awaitingConfirmation;
var jobNames = {
    110: "剑客", 111: "勇士", 112: "英雄",
    120: "准骑士", 121: "骑士", 122: "圣骑士",
    130: "枪战士", 131: "龙骑士", 132: "黑骑士",
    210: "火毒法师", 211: "火毒巫师", 212: "火毒魔导师",
    220: "冰雷法师", 221: "冰雷巫师", 222: "冰雷魔导师",
    230: "牧师", 231: "祭司", 232: "主教",
    310: "猎人", 311: "射手", 312: "神射手",
    320: "弩弓手", 321: "游侠", 322: "箭神",
    410: "刺客", 411: "无影人", 412: "隐士",
    420: "侠客", 421: "独行客", 422: "侠盗",
    510: "拳手", 511: "斗士", 512: "冲锋队长",
    520: "火枪手", 521: "大副", 522: "船长"
};

function start() {
    const advancement = Java.type("server.AdventurerJobAdvancement");
    sourceJob = cm.getJobId();
    targets = Java.from(advancement.targets(sourceJob).toArray());
    awaitingChoice = false;
    awaitingConfirmation = false;
    if (targets.length === 0) {
        finish("快速转职适用于冒险家一至三转职业。");
        return;
    }
    const rejection = advancement.rejection(cm.getPlayer(), sourceJob, targets[0]);
    if (rejection !== null) {
        finish(rejection);
        return;
    }
    if (targets.length === 1) {
        confirm(targets[0]);
        return;
    }
    awaitingChoice = true;
    let text = "请选择二转职业。\r\n#b";
    for (const job of targets) {
        text += "#L" + job + "#" + jobNames[job] + "#l\r\n";
    }
    cm.sendSimple(text);
}

function confirm(job) {
    target = job;
    awaitingConfirmation = true;
    cm.sendYesNo("确定转职为 #b" + jobNames[job] + "#k？\r\n确认后将跳过转职试炼，并领取该转数的常规奖励。");
}

function action(mode, type, selection) {
    if (mode === 1 && type === 4 && awaitingChoice && targets.includes(selection)) {
        awaitingChoice = false;
        confirm(selection);
    } else if (mode === 1 && type === 1 && awaitingConfirmation) {
        awaitingConfirmation = false;
        const rejection = cm.getPlayer().advanceAdventurerJob(sourceJob, target);
        finish(rejection === null ? "转职成功！你现在是 #b" + jobNames[target] + "#k。" : rejection);
    } else {
        awaitingChoice = false;
        awaitingConfirmation = false;
        cm.dispose();
    }
}

function finish(message) {
    cm.sendOk(message);
    cm.dispose();
}
