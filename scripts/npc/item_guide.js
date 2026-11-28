var ItemGuide = Java.type("server.guide.ItemGuide");

var categories = ["全部", "装备", "消耗", "设置", "其他", "现金"];
var subgroups = [
    [],
    [[11, "武器"], [12, "防具"], [13, "饰品"], [19, "其他装备"]],
    [[21, "药水与食物"], [22, "卷轴"], [23, "技能书"], [24, "箭矢与弹药"], [29, "其他消耗"]],
    [[31, "椅子"], [39, "其他设置"]],
    [[41, "掉落物与材料"], [42, "任务物品"], [49, "其他道具"]],
    [[51, "宠物"], [59, "其他现金道具"]]
];

var category = 0;
var subgroup = 0;
var subgroupName = "";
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

function start() {
    ItemGuide.warmSpawnIndex();
    showCategories();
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
    var options = [choice("使用整个分类", showSearch)];
    subgroups[category].forEach(function (entry) {
        options.push(choice(entry[1], function () {
            subgroup = entry[0];
            subgroupName = entry[1];
            showSearch();
        }));
    });
    options.push(choice("返回大类", showCategories));
    show(categories[category] + " · 选择子类", options);
}

function filterLabel() {
    return categories[category] + (subgroupName ? " / " + subgroupName : "");
}

function showSearch() {
    show(filterLabel(), [
        choice("浏览此分类", function () {
            keyword = "";
            runSearch();
        }),
        choice("输入物品名称或 ID", function () {
            waitingForText = true;
            cm.sendGetText("物品图鉴 · " + filterLabel() + "\r\n输入物品名称的一部分或完整 ID，留空可浏览。");
        }),
        choice("返回分类", showCategories)
    ]);
}

function runSearch() {
    items = ItemGuide.search(category, subgroup, keyword);
    itemPage = 0;
    showItems(itemPage);
}

function showPage(title, list, page, row, go, back) {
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
        return choice("#i" + id + "# #t" + id + "#", function () {
            itemId = id;
            loadDrops();
        });
    }, showItems, choice("返回查询", showSearch));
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
    return choice("返回物品列表", function () { showItems(itemPage); });
}

function showDrops(page) {
    dropPage = page;
    var title = "#i" + itemId + "# #t" + itemId + "#\r\n";
    title += drops.isEmpty() ? "未查到怪物专属掉落。" : "选择掉落怪物，查看刷怪地图。";
    showPage(title, drops, page, function (drop) {
        return choice(plain(drop.name()) + (drop.questOnly() ? "（任务掉落）" : ""), function () {
            monster = drop;
            loadLocations();
        });
    }, showDrops, backToItems());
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
    var title = plain(monster.name()) + "\r\n刷怪地图";
    if (locations.isEmpty()) {
        show(title + "\r\n未查到固定刷怪点。部分怪物由副本或活动召唤。", [backToDrops()]);
        return;
    }
    var offset = page * pageSize;
    for (var i = offset; i < Math.min(offset + pageSize, locations.size()); i++) {
        var map = locations.get(i);
        var street = String(map.street());
        title += "\r\n" + (street ? plain(street) + " · " : "") + (plain(map.name()) || "地图") + " [" + map.id() + "]";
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
