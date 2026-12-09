var ItemGuide = Java.type("server.guide.ItemGuide");

var categories = ["全部", "装备", "消耗", "设置", "其他", "现金"];
var subgroups = [
    [],
    [[11, "武器"], [12, "防具"], [13, "饰品"], [19, "其他装备"]],
    [[21, "药水与食物"], [22, "卷轴"], [23, "技能书与精通手册"], [24, "箭矢与弹药"], [29, "其他消耗"]],
    [[31, "椅子"], [39, "其他设置"]],
    [[41, "掉落物与材料"], [42, "任务物品"], [49, "其他道具"]],
    [[51, "宠物"], [59, "其他现金道具"]]
];

var weaponTypes = [
    [130, "单手剑"], [143, "枪"], [144, "矛"],
    [131, "单手斧"], [132, "单手钝器"], [133, "短刀"],
    [137, "短杖"], [138, "长杖"], [139, "其他武器"],
    [140, "双手剑"], [141, "双手斧"], [142, "双手钝器"],
    [145, "弓"], [146, "弩"], [147, "拳套"], [148, "指虎"], [149, "火枪"]
];
var bookJobs = [
    [100, "战士", [[112, "英雄"], [122, "圣骑士"], [132, "黑骑士"]]],
    [200, "魔法师", [[212, "火毒魔导师"], [222, "冰雷魔导师"], [232, "主教"]]],
    [300, "弓箭手", [[312, "神射手"], [322, "箭神"]]],
    [400, "飞侠", [[412, "隐士"], [422, "侠盗"]]],
    [500, "海盗", [[512, "冲锋队长"], [522, "船长"]]],
    [2112, "战神"],
    [-1, "通用与新手"]
];

var category = 0;
var subgroup = 0;
var subgroupName = "";
var detail = 0;
var detailName = "";
var subgroupMenu = null;
var keyword = "";
var items;
var itemPage = 0;
var itemId;
var drops;
var dropPage = 0;
var monster;
var locations;
var choices = [];
var waitingForText = false;
var pageSize = 6;
var detailOnly = false;

function start() {
    ItemGuide.warmSpawnIndex();
    var argument = String(cm.getScriptArgument() || "");
    var requestedItemId = Number(argument);
    if (requestedItemId > 0 && requestedItemId <= 2147483647
            && Math.floor(requestedItemId) === requestedItemId && String(requestedItemId) === argument) {
        itemId = requestedItemId;
        detailOnly = true;
        loadDrops();
    } else {
        showCategories();
    }
}

function action(mode, type, selection) {
    if (mode !== 1) {
        cm.dispose();
        return;
    }
    if (waitingForText) {
        if (type === 2) {
            keyword = String(cm.getText()).trim();
            runSearch();
        }
        return;
    }
    if (type === 4 && selection >= 0 && selection < choices.length) {
        choices[selection].run();
    }
}

function show(title, options) {
    waitingForText = false;
    choices = options;
    var text = "#e物品图鉴#n\r\n" + title + "\r\n\r\n";
    options.forEach(function (option, index) {
        text += "#L" + index + "#" + option.label + "#l\r\n";
    });
    cm.sendSimple(text);
}

function choice(label, run) {
    return {label: label, run: run};
}

function plain(text) {
    return String(text).split("#").join(" ").split("\r").join(" ").split("\n").join(" ");
}

function showCategories() {
    var options = categories.map(function (label, index) {
        return choice(label, function () {
            category = index;
            subgroup = 0;
            subgroupName = "";
            detail = 0;
            detailName = "";
            subgroupMenu = null;
            if (subgroups[index].length > 0) {
                showSubgroups();
            } else {
                showSearch();
            }
        });
    });
    show("选择物品分类", options);
}

function showSubgroups() {
    var options = [choice("搜索或浏览整个大类", function () {
        subgroup = 0;
        subgroupName = "";
        detail = 0;
        detailName = "";
        subgroupMenu = showSubgroups;
        showSearch();
    })];
    subgroups[category].forEach(function (entry) {
        options.push(choice(entry[1], function () {
            subgroup = entry[0];
            subgroupName = entry[1];
            detail = 0;
            detailName = "";
            if (subgroup === 11 || subgroup === 23) {
                var entries = subgroup === 11 ? weaponTypes : bookJobs;
                showDetails(entries, 0, "", showSubgroups, 0);
            } else {
                subgroupMenu = showSubgroups;
                showSearch();
            }
        }));
    });
    options.push(choice("返回大类", showCategories));
    show(categories[category], options);
}

function showDetails(entries, parentId, parentName, back, page) {
    var menu = function () { showDetails(entries, parentId, parentName, back, page); };
    var options = [choice("搜索或浏览此分类", function () {
        detail = parentId;
        detailName = parentName;
        subgroupMenu = menu;
        showSearch();
    })];
    entries.slice(page * pageSize, (page + 1) * pageSize).forEach(function (entry) {
        var name = parentName ? parentName + " / " + entry[1] : entry[1];
        options.push(choice(entry[1], function () {
            if (entry[2]) {
                showDetails(entry[2], entry[0], name, menu, 0);
            } else {
                detail = entry[0];
                detailName = name;
                subgroupMenu = menu;
                showSearch();
            }
        }));
    });
    if (page > 0) {
        options.push(choice("上一页", function () { showDetails(entries, parentId, parentName, back, page - 1); }));
    }
    if ((page + 1) * pageSize < entries.length) {
        options.push(choice("下一页", function () { showDetails(entries, parentId, parentName, back, page + 1); }));
    }
    options.push(choice("返回上一级", back));
    show(categories[category] + " / " + subgroupName + (parentName ? " / " + parentName : ""), options);
}

function filterLabel() {
    return categories[category] + (subgroupName ? " / " + subgroupName : "")
        + (detailName ? " / " + detailName : "");
}

function promptSearch() {
    waitingForText = true;
    cm.sendGetText("物品图鉴 · " + filterLabel() + "\r\n输入名称片段或完整 ID，留空可浏览。");
}

function showSearch() {
    show(filterLabel(), [
        choice("浏览此分类", function () {
            keyword = "";
            runSearch();
        }),
        choice("输入名称或 ID", promptSearch),
        choice("返回分类", subgroupMenu || showCategories)
    ]);
}

function runSearch() {
    items = ItemGuide.search(category, subgroup, detail, keyword);
    itemPage = 0;
    showItems(itemPage);
}

function showPage(title, list, page, row, go, back, search) {
    var options = [];
    var offset = page * pageSize;
    var size = list.size();
    for (var i = offset; i < Math.min(offset + pageSize, size); i++) {
        options.push(row(list.get(i)));
    }
    if (page > 0) {
        options.push(choice("上一页", function () { go(page - 1); }));
    }
    if (offset + pageSize < size) {
        options.push(choice("下一页", function () { go(page + 1); }));
    }
    if (search) {
        options.push(search);
    }
    options.push(back);
    if (size > 0) {
        title += "\r\n第 " + (page + 1) + " / " + Math.ceil(size / pageSize) + " 页 · 共 " + size + " 项";
    }
    show(title, options);
}

function showItems(page) {
    itemPage = page;
    var title = filterLabel() + (keyword ? " · " + plain(keyword) : "");
    if (items.isEmpty()) {
        title += "\r\n没有符合条件的物品。";
    }
    showPage(title, items, page, function (id) {
        var label = String(ItemGuide.bookLabel(id));
        return choice("#i" + id + "# #t" + id + "#" + (label ? " · " + label : ""), function () {
            itemId = id;
            loadDrops();
        });
    }, showItems, choice("返回分类", subgroupMenu || showCategories), choice("修改关键词", promptSearch));
}

function loadDrops() {
    try {
        drops = ItemGuide.drops(itemId);
    } catch (error) {
        show("暂时无法读取掉落配置。", [choice("重试", loadDrops), backToItems()]);
        return;
    }
    showDrops(0);
}

function backToItems() {
    if (detailOnly) {
        return choice("关闭并返回图鉴", function () { cm.dispose(); });
    }
    return choice("返回物品列表", function () { showItems(itemPage); });
}

function showDrops(page) {
    dropPage = page;
    var title = "#i" + itemId + "# #t" + itemId + "#\r\n";
    title += drops.isEmpty() ? "未查到怪物专属掉落。" : "选择怪物可查看全部刷怪地图。";
    var pageMaps = null;
    if (!drops.isEmpty()) {
        var monsterIds = [];
        for (var i = page * pageSize; i < Math.min((page + 1) * pageSize, drops.size()); i++) {
            monsterIds.push(drops.get(i).monsterId());
        }
        try {
            pageMaps = loadPageMaps(monsterIds, cm.getClient().getWorld());
            if (pageMaps === null) {
                title += "\r\n正在整理刷怪地图。";
            }
        } catch (error) {
            title += "\r\n暂时无法读取地图摘要。";
        }
    }
    showPage(title, drops, page, function (drop) {
        var label = "#o" + drop.monsterId() + "#" + (drop.questOnly() ? "（任务掉落）" : "");
        if (pageMaps !== null) {
            label += " · " + locationSummary(pageMaps[drop.monsterId()]);
        }
        return choice(label, function () {
            monster = drop;
            loadLocations();
        });
    }, showDrops, backToItems());
}

function loadPageMaps(monsterIds, world) {
    var maps = {};
    if (typeof ItemGuide.locationIds === "function") {
        var indexed = ItemGuide.locationIds(Java.to(monsterIds, "int[]"), world);
        if (indexed === null) {
            return null;
        }
        monsterIds.forEach(function (id) { maps[id] = Java.from(indexed.get(id)); });
        return maps;
    }

    // Older server builds expose only the per-monster lookup.
    for (var i = 0; i < monsterIds.length; i++) {
        var id = monsterIds[i];
        var locations = ItemGuide.locations(id, world);
        if (locations === null) {
            return null;
        }
        maps[id] = Java.from(locations).map(function (map) { return map.id(); });
    }
    return maps;
}

function locationSummary(mapIds) {
    if (mapIds.length === 0) {
        return "无已知固定刷怪点";
    }
    var names = [];
    for (var i = 0; i < Math.min(2, mapIds.length); i++) {
        names.push("#m" + mapIds[i] + "#");
    }
    return names.join("、") + (mapIds.length > 2 ? "（另有 " + (mapIds.length - 2) + " 张）" : "");
}

function backToDrops() {
    return choice("返回掉落怪物", function () { showDrops(dropPage); });
}

function loadLocations() {
    try {
        locations = ItemGuide.locations(monster.monsterId(), cm.getClient().getWorld());
    } catch (error) {
        show("暂时无法读取刷怪地图。", [choice("重试", loadLocations), backToDrops()]);
        return;
    }
    if (locations === null) {
        show("正在整理刷怪地图，请稍后重试。", [choice("重试", loadLocations), backToDrops()]);
        return;
    }
    showLocations(0);
}

function showLocations(page) {
    var title = "#o" + monster.monsterId() + "#\r\n刷怪地图";
    if (locations.isEmpty()) {
        show(title + "\r\n未查到固定刷怪点。部分怪物由副本或活动召唤。", [backToDrops()]);
        return;
    }
    var offset = page * pageSize;
    for (var i = offset; i < Math.min(offset + pageSize, locations.size()); i++) {
        var map = locations.get(i);
        var mapId = map.id();
        title += "\r\n#M" + mapId + "##m" + mapId + "# [" + mapId + "]";
    }
    var options = [];
    if (page > 0) {
        options.push(choice("上一页", function () { showLocations(page - 1); }));
    }
    if (offset + pageSize < locations.size()) {
        options.push(choice("下一页", function () { showLocations(page + 1); }));
    }
    title += "\r\n第 " + (page + 1) + " / " + Math.ceil(locations.size() / pageSize) + " 页 · 共 " + locations.size() + " 张地图";
    options.push(backToDrops());
    show(title, options);
}
