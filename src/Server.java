import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Eén partitie (chunk) van het bulletin board.
 * Welke cellen bij deze server horen, bepaalt de client (zie Board).
 */
public class Server implements BulletinBoard {

    // cel-index -> (gehashte tag t -> waarde v)
    private final Map<Integer, Map<String, byte[]>> cells = new ConcurrentHashMap<>();

    private static Server instance; // houdt het geëxporteerde object in leven

    @Override
    public void add(int i, byte[] v, byte[] t, long nonce) throws RemoteException {
        if (!Crypto.validPow(i, v, t, nonce)) throw new RemoteException("ongeldige proof-of-work");
        cells.computeIfAbsent(i, k -> new ConcurrentHashMap<>()).put(HexFormat.of().formatHex(t), v);
        System.out.println("add cel " + i);
    }

    @Override
    public byte[] get(int i, byte[] b) {
        Map<String, byte[]> cell = cells.get(i);
        if (cell == null) return null;
        byte[] v = cell.remove(HexFormat.of().formatHex(Crypto.hash(b)));
        if (v != null) System.out.println("get cel " + i);
        return v;
    }

    @Override
    public Map<Integer, Integer> cellSizes() {
        Map<Integer, Integer> sizes = new HashMap<>();
        cells.forEach((i, cell) -> { if (!cell.isEmpty()) sizes.put(i, cell.size()); });
        return sizes;
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 1099;
        instance = new Server();
        BulletinBoard stub = (BulletinBoard) UnicastRemoteObject.exportObject(instance, port);
        LocateRegistry.createRegistry(port).rebind("board", stub);
        System.out.println("Server draait op poort " + port);
    }
}
