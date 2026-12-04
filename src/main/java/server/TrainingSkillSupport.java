package server;
public final class TrainingSkillSupport {
    private TrainingSkillSupport() {}
    public static boolean canUse(client.Character player, int id) {
        return id == 0 || (id > 0 && id % 10000 >= 1000 && player.getSkillLevel(id) > 0);
    }

    public static String validate(client.Character player, String[] params) {
        if (params.length<2 || params.length>5) throw new IllegalArgumentException();
        var seen=new java.util.HashSet<Integer>(); var result=new java.util.ArrayList<String>();
        for (int i=1;i<params.length;i++) {
            String[] parts=params[i].split(":",-1);
            if (parts.length!=2) throw new IllegalArgumentException();
            int id=Integer.parseInt(parts[0]), ms=Integer.parseInt(parts[1]);
            if (!canUse(player, id)
                    || ms<200 || ms>600000 || !seen.add(id)) throw new IllegalArgumentException();
            result.add(id+":"+ms);
        }
        return String.join(" ",result);
    }
}
