import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.rmi.Naming;
import java.rmi.RemoteException;
import java.rmi.server.RMISocketFactory;
import java.util.Map;

/**
 * Client-kant van het gepartitioneerde en gerepliceerde bulletin board.
 *
 * Partitionering: het bord heeft N cellen, opgesplitst in even grote chunks (één per partitie).
 *                 De index i bepaalt welke partitie aangesproken wordt.
 * Replicatie:     elke partitie draait op meerdere servers (replica's).
 *                 add  -> naar alle bereikbare replica's schrijven.
 *                 get  -> bij alle bereikbare replica's ophalen (en dus overal verwijderen).
 *                 Zolang één replica per partitie leeft, blijft het systeem werken.
 */
public class Board {

    static final int N = 300;

    static {
        // Snelle failover: niet minutenlang blijven hangen op een verdwenen replica.
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", "3000");
        try {
            RMISocketFactory.setSocketFactory(new RMISocketFactory() {
                public Socket createSocket(String host, int port) throws IOException {
                    Socket s = new Socket();
                    s.connect(new InetSocketAddress(host, port), 2000);
                    return s;
                }
                public ServerSocket createServerSocket(int port) throws IOException {
                    return new ServerSocket(port);
                }
            });
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    final String[][] hosts;                  // [partitie][replica] = "host:poort"
    private final BulletinBoard[][] stubs;   // RMI-stubs, lazy opgezocht

    /** @param config bv. "s0:1099,s1:1099;s2:1099,s3:1099" (';' tussen partities, ',' tussen replica's) */
    Board(String config) {
        String[] partitions = config.split(";");
        hosts = new String[partitions.length][];
        stubs = new BulletinBoard[partitions.length][];
        for (int p = 0; p < partitions.length; p++) {
            hosts[p] = partitions[p].split(",");
            stubs[p] = new BulletinBoard[hosts[p].length];
        }
    }

    int partition(int i) {
        return i * hosts.length / N;
    }

    /** Voor de monitor: inhoud van replica r van partitie p, of null als die onbereikbaar is. */
    Map<Integer, Integer> cellSizes(int p, int r) {
        try {
            return stub(p, r).cellSizes();
        } catch (Exception e) {
            forget(p, r);
            return null;
        }
    }

    private synchronized BulletinBoard stub(int p, int r) throws Exception {
        if (stubs[p][r] == null) stubs[p][r] = (BulletinBoard) Naming.lookup("rmi://" + hosts[p][r] + "/board");
        return stubs[p][r];
    }

    private synchronized void forget(int p, int r) {
        stubs[p][r] = null; // bij de volgende oproep opnieuw opzoeken (server kan herstart zijn)
    }

    void add(int i, byte[] v, byte[] t) throws RemoteException {
        long nonce = Crypto.solvePow(i, v, t);
        int p = partition(i);
        boolean ok = false;
        for (int r = 0; r < hosts[p].length; r++) {
            try {
                stub(p, r).add(i, v, t, nonce);
                ok = true;
            } catch (Exception e) {
                forget(p, r);
            }
        }
        if (!ok) throw new RemoteException("partitie " + p + " onbereikbaar");
    }

    byte[] get(int i, byte[] b) throws RemoteException {
        int p = partition(i);
        boolean ok = false;
        byte[] result = null;
        for (int r = 0; r < hosts[p].length; r++) {
            try {
                byte[] v = stub(p, r).get(i, b);
                ok = true;
                if (v != null) result = v;
            } catch (Exception e) {
                forget(p, r);
            }
        }
        if (!ok) throw new RemoteException("partitie " + p + " onbereikbaar");
        return result;
    }
}
