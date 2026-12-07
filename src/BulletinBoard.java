import java.rmi.Remote;
import java.rmi.RemoteException;

/** RMI-interface van één partitie van het bulletin board. */
public interface BulletinBoard extends Remote {

    /**
     * B[i] := B[i] ∪ {<v, t>}
     * nonce = proof-of-work: hash(i || v || t || nonce) moet met Crypto.POW_BITS nulbits beginnen.
     */
    void add(int i, byte[] v, byte[] t, long nonce) throws RemoteException;

    /** Geeft v terug (en verwijdert <v, t>) als <v, hash(b)> in B[i] zit, anders null. */
    byte[] get(int i, byte[] b) throws RemoteException;
}
