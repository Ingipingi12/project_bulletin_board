import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;

/** Eén unidirectioneel kanaal A -> B met toestand (K_AB, idx_AB, tag_AB). */
public class Channel {

    private static final String SHARED_SECRET = "demo-secret";

    private byte[] key;
    private int idx;
    private byte[] tag;

    /**
     * setup_AB: beide partijen leiden dezelfde starttoestand af uit een
     * vooraf gedeelde configuratie (vervangt de out-of-band "bump").
     */
    Channel(String from, String to) {
        String seed = SHARED_SECRET + "|" + from + "->" + to + "|";
        key = Crypto.hash((seed + "key").getBytes(StandardCharsets.UTF_8));
        tag = Crypto.hash((seed + "tag").getBytes(StandardCharsets.UTF_8));
        idx = Math.floorMod(ByteBuffer.wrap(Crypto.hash((seed + "idx").getBytes(StandardCharsets.UTF_8))).getInt(), Board.N);
    }

    synchronized void send(Board board, String m) throws RemoteException {
        int nextIdx = Crypto.RANDOM.nextInt(Board.N);
        byte[] nextTag = Crypto.randomBytes(32);
        byte[] msg = m.getBytes(StandardCharsets.UTF_8);

        // u := {[ idx' || tag' || m ]}_AB
        byte[] plain = ByteBuffer.allocate(4 + 32 + msg.length).putInt(nextIdx).put(nextTag).put(msg).array();
        byte[] u = Crypto.encrypt(key, plain);

        board.add(idx, u, Crypto.hash(tag));
        idx = nextIdx;
        tag = nextTag;
        key = Crypto.kdf(key);
    }

    /** Geeft het volgende bericht terug, of null (⊥) als er geen is. */
    synchronized String receive(Board board) throws RemoteException {
        byte[] u = board.get(idx, tag);
        if (u == null) return null;
        byte[] plain = Crypto.decrypt(key, u);
        if (plain == null) return null;

        ByteBuffer buf = ByteBuffer.wrap(plain);
        idx = buf.getInt();
        tag = new byte[32];
        buf.get(tag);
        byte[] msg = new byte[buf.remaining()];
        buf.get(msg);
        key = Crypto.kdf(key);
        return new String(msg, StandardCharsets.UTF_8);
    }
}
