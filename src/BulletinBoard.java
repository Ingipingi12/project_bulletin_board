import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.Map;

/** RMI-interface van één partitie van het bulletin board. */
public interface BulletinBoard extends Remote {

    /**
     * B[i] := B[i] ∪ {<v, t>}
     * nonce = proof-of-work: hash(i || v || t || nonce) moet met Crypto.POW_BITS nulbits beginnen.
     */
    void add(int i, byte[] v, byte[] t, long nonce) throws RemoteException;

    /** Geeft v terug (en verwijdert <v, t>) als <v, hash(b)> in B[i] zit, anders null. */
    byte[] get(int i, byte[] b) throws RemoteException;

    /** Voor de monitor: cel-index -> aantal berichten, enkel niet-lege cellen. Het bord is publiek, dus dit lekt niets extra. */
    Map<Integer, Integer> cellSizes() throws RemoteException;
}
