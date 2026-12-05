import java.rmi.Naming;
import java.rmi.RemoteException;

/**
 * Client-kant van het gepartitioneerde bulletin board.
 * Het bord heeft N cellen, opgesplitst in even grote chunks: één chunk per server.
 * De index i bepaalt welke server aangesproken wordt.
 */
public class Board {

    static final int N = 300;

    private final BulletinBoard[] servers;

    /** @param hosts bv. "server-0.server:1099" */
    Board(String[] hosts) throws InterruptedException {
        servers = new BulletinBoard[hosts.length];
        for (int s = 0; s < hosts.length; s++) {
            while (servers[s] == null) {
                try {
                    servers[s] = (BulletinBoard) Naming.lookup("rmi://" + hosts[s] + "/board");
                } catch (Exception e) {
                    System.out.println("Wachten op server " + hosts[s] + "...");
                    Thread.sleep(2000);
                }
            }
        }
    }

    private BulletinBoard partition(int i) {
        return servers[i * servers.length / N];
    }

    void add(int i, byte[] v, byte[] t) throws RemoteException {
        partition(i).add(i, v, t);
    }

    byte[] get(int i, byte[] b) throws RemoteException {
        return partition(i).get(i, b);
    }
}
