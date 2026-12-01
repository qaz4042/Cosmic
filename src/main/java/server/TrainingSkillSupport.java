package server;
public final class TrainingSkillSupport {
    private TrainingSkillSupport() {}
    public static boolean supported(int id) {
        return switch(id) { case 5001005, 0, 1000, 1001003, 1001004, 1001005, 1101004, 1101005, 1101006, 1101007, 1111003, 1111004, 1111005, 1121006, 1121008, 1201004, 1201005, 1211002, 1221007, 1221009, 1221011, 1301004, 1301005, 1301006, 1301007, 1311001, 1311002, 1311003, 1311004, 1311005, 1311006, 1321003, 2001002, 2001003, 2001004, 2001005, 2101001, 2101004, 2101005, 2111002, 2111005, 2111006, 2121003, 2121006, 2121007, 2201001, 2211005, 2301003, 2301004, 2311003, 3001003, 3001004, 3001005, 3101002, 3201002, 4001003, 4001334, 4001344, 4101003, 4121006, 4201002, 5001001, 5001002, 5001003, 5101002, 5101006, 5201001, 5201003 -> true; default -> false; };
    }
    public static String validate(client.Character player, String[] params) {
        if (params.length<2 || params.length>5) throw new IllegalArgumentException();
        var seen=new java.util.HashSet<Integer>(); var result=new java.util.ArrayList<String>();
        for (int i=1;i<params.length;i++) {
            String[] parts=params[i].split(":",-1);
            if (parts.length!=2) throw new IllegalArgumentException();
            int id=Integer.parseInt(parts[0]), ms=Integer.parseInt(parts[1]);
            if (!supported(id) || (id!=0 && player.getSkillLevel(id)<=0)
                    || ms<200 || ms>600000 || !seen.add(id)) throw new IllegalArgumentException();
            result.add(id+":"+ms);
        }
        return String.join(" ",result);
    }
}
