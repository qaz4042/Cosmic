package server;

/** Project-only ETC item; never reuse an ordinary drop as money. */
public final class MesoNotes {
    public static final int ITEM_ID = 4000999;
    public static final int VALUE = 100_000_000;
    public static final int STACK_MAX = 100;

    public record Credit(int mesos, int notes) {}

    /** Convert whole incoming hundreds of millions, or enough existing cash to fit a small credit. */
    public static Credit credit(int balance, int gain) {
        long total = (long) balance + gain;
        if (total <= Integer.MAX_VALUE) return new Credit((int) Math.max(0, total), 0);
        int notes = (int) Math.max(gain / VALUE,
                (total - Integer.MAX_VALUE + VALUE - 1) / VALUE);
        return new Credit((int) (total - (long) notes * VALUE), notes);
    }

    private MesoNotes() {}
}
