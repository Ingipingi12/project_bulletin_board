import java.rmi.Remote;
import java.rmi.RemoteException;

/** RMI-interface van één partitie van het bulletin board. */
public interface BulletinBoard extends Remote {

    /** B[i] := B[i] ∪ {<v, t>} */
    void add(int i, byte[] v, byte[] t) throws RemoteException;

    /** Geeft v terug (en verwijdert <v, t>) als <v, hash(b)> in B[i] zit, anders null. */
    byte[] get(int i, byte[] b) throws RemoteException;
}
