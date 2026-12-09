package server.guide;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import provider.Data;
import provider.DataDirectoryEntry;
import provider.DataProvider;
import provider.DataProviderFactory;
import provider.DataTool;
import provider.wz.WZFiles;
import server.ItemInformationProvider;
import server.maps.MapFactory;
import tools.DatabaseConnection;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

public final class ItemGuide {
    private static final Logger log = LoggerFactory.getLogger(ItemGuide.class);

    private ItemGuide() {
    }

    private record Item(int id, String name, String localizedName, int group) {
        boolean matches(String keyword) {
            return name.contains(keyword) || localizedName.contains(keyword) || Integer.toString(id).equals(keyword)
                    || aliases(id).stream().anyMatch(alias -> alias.contains(keyword))
                    || (group == 23 && Catalog.BOOKS.getOrDefault(id, Book.EMPTY).names().stream()
                    .anyMatch(skillName -> skillName.contains(keyword)));
        }
    }

    private record SearchNames(Map<Integer, String> items, Map<Integer, String> skills) {
        private static SearchNames load() {
            Map<Integer, String> items = new HashMap<>();
            Map<Integer, String> skills = new HashMap<>();
            try (var resource = ItemGuide.class.getResourceAsStream("item-guide-zh-CN.tsv")) {
                if (resource == null) {
                    log.warn("Missing item guide Chinese search names");
                    return new SearchNames(Map.of(), Map.of());
                }
                try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
                    for (String line; (line = reader.readLine()) != null; ) {
                        String[] fields = line.split("\t", 3);
                        if (fields.length != 3) {
                            continue;
                        }
                        Map<Integer, String> names = switch (fields[0]) {
                            case "item" -> items;
                            case "skill" -> skills;
                            default -> throw new IOException("Unexpected name category: " + fields[0]);
                        };
                        names.putIfAbsent(Integer.parseInt(fields[1]), normalize(fields[2]));
                    }
                }
                return new SearchNames(Map.copyOf(items), Map.copyOf(skills));
            } catch (IOException | NumberFormatException e) {
                log.warn("Could not read item guide Chinese search names", e);
                return new SearchNames(Map.of(), Map.of());
            }
        }
    }

    private static List<String> aliases(int itemId) {
        return switch (itemId) {
            // Night Lord's Triple Throw skill book and mastery books (20 and 30).
            case 2280010, 2290084, 2290085 -> List.of("三连环光击破", "三連環光擊破", "三飞", "三飛");
            default -> List.of();
        };
    }

    private record Book(Set<Integer> jobs, List<String> names, int masterLevel) {
        private static final Book EMPTY = new Book(Set.of(), List.of(), 0);

        boolean matchesJob(int job) {
            if (job == -1) {
                return jobs.stream().anyMatch(id -> id % 1000 == 0)
                        || jobs.stream().filter(id -> id >= 100 && id < 600).map(id -> id / 100).distinct().count() == 5;
            }
            return job % 100 == 0 ? jobs.stream().anyMatch(id -> id / 100 == job / 100) : jobs.contains(job);
        }
    }

    private static Map<Integer, Book> loadBooks(Map<Integer, String> localizedSkills) {
        var items = DataProviderFactory.getDataProvider(WZFiles.ITEM);
        var skills = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Skill.img");
        Map<Integer, Book> books = new HashMap<>();
        for (String file : List.of("Consume/0228.img", "Consume/0229.img")) {
            Data bookData = items.getData(file);
            if (bookData == null) {
                continue;
            }
            for (Data row : bookData) {
                Data info = row.getChildByPath("info");
                if (info == null) {
                    continue;
                }
                Data skillIds = info.getChildByPath("skill");
                Set<Integer> jobs = new HashSet<>();
                List<String> names = new ArrayList<>();
                if (skillIds != null) {
                    for (Data entry : skillIds) {
                        int skillId = DataTool.getInt(entry);
                        if (skillId > 0) {
                            jobs.add(skillId / 10000);
                            String name = DataTool.getString(skillId + "/name", skills, "");
                            if (!name.isBlank()) {
                                names.add(normalize(name));
                            }
                            String localized = localizedSkills.get(skillId);
                            if (localized != null) {
                                names.add(localized);
                            }
                        }
                    }
                }
                books.put(Integer.parseInt(row.getName()), new Book(jobs, names, DataTool.getInt("masterLevel", info, 0)));
            }
        }
        return Map.copyOf(books);
    }

    public static String bookLabel(int itemId) {
        return switch (itemId / 10_000) {
            case 228 -> "技能书";
            case 229 -> {
                int level = Catalog.BOOKS.getOrDefault(itemId, Book.EMPTY).masterLevel();
                yield level > 0 ? "精通手册 " + level : "精通手册";
            }
            default -> "";
        };
    }

    public record Drop(int monsterId, String name, boolean questOnly) {
    }

    public record Location(int id, String street, String name) {
    }

    private static final class Catalog {
        private static final SearchNames NAMES = SearchNames.load();

        private static final List<Item> ITEMS = ItemInformationProvider.getInstance().getAllItems().stream()
                .filter(pair -> !pair.getRight().isBlank() && !pair.getRight().equals("NO-NAME"))
                .map(pair -> new Item(pair.getLeft(), normalize(pair.getRight()),
                        NAMES.items().getOrDefault(pair.getLeft(), ""), group(pair.getLeft())))
                .sorted(java.util.Comparator.comparingInt(Item::id))
                .distinct()
                .toList();

        private static final Map<Integer, Book> BOOKS = loadBooks(NAMES.skills());

        private static final Data MONSTERS = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Mob.img");
    }

    private static int group(int itemId) {
        return switch (itemId / 1_000_000) {
            case 1 -> {
                int kind = itemId / 10_000;
                if (kind >= 130 && kind <= 149) {
                    yield 11;
                }
                if ((kind >= 101 && kind <= 103) || (kind >= 111 && kind <= 114)) {
                    yield 13;
                }
                yield (kind >= 100 && kind <= 110) ? 12 : 19;
            }
            case 2 -> switch (itemId / 10_000) {
                case 200, 201, 202, 205 -> 21;
                case 204, 234 -> 22;
                case 228, 229 -> 23;
                case 206, 207, 233 -> 24;
                default -> 29;
            };
            case 3 -> itemId / 10_000 == 301 ? 31 : 39;
            case 4 -> switch (itemId / 10_000) {
                case 400, 401, 402, 426 -> 41;
                case 403 -> 42;
                default -> 49;
            };
            case 5 -> itemId / 10_000 == 500 ? 51 : 59;
            default -> 0;
        };
    }

    private static String normalize(String name) {
        return Normalizer.normalize(name.strip(), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    public static List<Integer> search(int category, int subgroup, String query) {
        return search(category, subgroup, 0, query);
    }

    public static List<Integer> search(int category, int subgroup, int detail, String query) {
        String keyword = normalize(query);
        if (keyword.length() > 50) {
            return List.of();
        }
        return Catalog.ITEMS.stream()
                .filter(item -> category == 0 || item.group() / 10 == category)
                .filter(item -> subgroup == 0 || item.group() == subgroup)
                .filter(item -> detail == 0 || switch (subgroup) {
                    case 11 -> item.id() / 10_000 == detail;
                    case 23 -> Catalog.BOOKS.getOrDefault(item.id(), Book.EMPTY).matchesJob(detail);
                    default -> false;
                })
                .filter(item -> item.matches(keyword))
                .map(Item::id)
                .toList();
    }

    public static List<Drop> drops(int itemId) throws SQLException {
        List<Drop> drops = new ArrayList<>();
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT dropperid, MIN(questid) AS min_quest
                     FROM drop_data
                     WHERE itemid = ? AND chance > 0 AND maximum_quantity > 0
                     GROUP BY dropperid
                     ORDER BY dropperid
                     """)) {
            statement.setInt(1, itemId);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    int monsterId = rows.getInt("dropperid");
                    String name = DataTool.getString(monsterId + "/name", Catalog.MONSTERS, "");
                    if (!name.isBlank()) {
                        drops.add(new Drop(monsterId, name, rows.getInt("min_quest") > 0));
                    }
                }
            }
        }
        return drops;
    }

    private static final class SpawnIndex {
        private static final CompletableFuture<Map<Integer, Set<Integer>>> MAPS =
                CompletableFuture.supplyAsync(ItemGuide::loadSpawnIndex).whenComplete((index, error) -> {
                    if (error != null) {
                        log.error("Could not index item guide spawn maps", error);
                    }
                });
    }

    public static void warmSpawnIndex() {
        SpawnIndex.MAPS.isDone();
    }

    /** Returns null while the WZ index is being built. */
    public static List<Location> locations(int monsterId, int world) throws SQLException {
        Map<Integer, List<Integer>> maps = locationIds(new int[]{monsterId}, world);
        if (maps == null) {
            return null;
        }
        return maps.get(monsterId).stream()
                .map(id -> new Location(id, MapFactory.loadStreetName(id), MapFactory.loadPlaceName(id))).toList();
    }

    /** Looks up the maps for one page of monsters. Returns null while the WZ index is being built. */
    public static Map<Integer, List<Integer>> locationIds(int[] monsterIds, int world) throws SQLException {
        if (monsterIds.length == 0) {
            return Map.of();
        }
        Map<Integer, Set<Integer>> index = SpawnIndex.MAPS.getNow(null);
        if (index == null) {
            return null;
        }
        Map<Integer, Set<Integer>> ids = new HashMap<>();
        for (int id : monsterIds) {
            ids.putIfAbsent(id, new TreeSet<>(index.getOrDefault(id, Set.of())));
        }
        String placeholders = String.join(", ", Collections.nCopies(ids.size(), "?"));
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement(
                     "SELECT DISTINCT life, map FROM plife WHERE type = 'm' AND world = ? AND life IN (" + placeholders + ")")) {
            statement.setInt(1, world);
            int parameter = 2;
            for (int id : ids.keySet()) {
                statement.setInt(parameter++, id);
            }
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    ids.get(rows.getInt("life")).add(rows.getInt("map"));
                }
            }
        }
        Map<Integer, List<Integer>> maps = new HashMap<>();
        ids.forEach((monsterId, mapIds) -> maps.put(monsterId, List.copyOf(mapIds)));
        return Map.copyOf(maps);
    }

    private static Map<Integer, Set<Integer>> loadSpawnIndex() {
        DataProvider source = DataProviderFactory.getDataProvider(WZFiles.MAP);
        DataDirectoryEntry maps = (DataDirectoryEntry) source.getRoot().getEntry("Map");
        Map<Integer, Set<Integer>> monstersByMap = new HashMap<>();
        Map<Integer, Integer> links = new HashMap<>();
        for (var directory : maps.getSubdirectories()) {
            if (!directory.getName().matches("Map[0-9]")) {
                continue;
            }
            for (var file : directory.getFiles()) {
                if (!file.getName().matches("[0-9]{9}\\.img")) {
                    continue;
                }
                int mapId = Integer.parseInt(file.getName().substring(0, 9));
                Data data = source.getData("Map/" + directory.getName() + "/" + file.getName());
                Data info = data.getChildByPath("info");
                String link = info == null ? "" : DataTool.getString("link", info, "");
                if (!link.isEmpty()) {
                    links.put(mapId, Integer.parseInt(link));
                }
                Data life = data.getChildByPath("life");
                Set<Integer> monsters = new HashSet<>();
                if (life != null) {
                    for (Data entry : life) {
                        if ("m".equals(DataTool.getString("type", entry, ""))) {
                            monsters.add(Integer.parseInt(DataTool.getString("id", entry)));
                        }
                    }
                }
                monstersByMap.put(mapId, monsters);
            }
        }

        Map<Integer, Set<Integer>> result = new HashMap<>();
        monstersByMap.forEach((mapId, monsters) -> {
            // MapleMap loads life from the linked map for aliases such as dojo stages.
            Set<Integer> effective = monstersByMap.getOrDefault(links.getOrDefault(mapId, mapId), Set.of());
            effective.forEach(monsterId -> result.computeIfAbsent(monsterId, ignored -> new HashSet<>()).add(mapId));
        });
        return result;
    }
}
