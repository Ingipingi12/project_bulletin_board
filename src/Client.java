import java.rmi.RemoteException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Een client met per contact twee onafhankelijke kanalen (ik -> contact en contact -> ik).
 * main() is de manuele client: java Client <naam> <contact> [<contact> ...]
 */
public class Client {

    final String name;
    final Board board;
    final Map<String, Channel> sendChannels = new HashMap<>();
    final Map<String, Channel> receiveChannels = new HashMap<>();

    Client(String name, List<String> contacts) {
        this.name = name;
        this.board = new Board(System.getenv().getOrDefault("SERVERS", "localhost:1099"));
        for (String c : contacts) {
            sendChannels.put(c, new Channel(name, c));
            receiveChannels.put(c, new Channel(c, name));
        }
    }

    void send(String contact, String message) throws RemoteException {
        sendChannels.get(contact).send(board, message);
    }

    /** Pollt in een achtergrondthread elke seconde alle ontvangstkanalen. */
    void startReceiving() {
        Thread t = new Thread(() -> {
            while (true) {
                for (var entry : receiveChannels.entrySet()) {
                    try {
                        String m;
                        while ((m = entry.getValue().receive(board)) != null) {
                            System.out.println("[" + entry.getKey() + " -> " + name + "] " + m);
                        }
                    } catch (RemoteException e) {
                        System.out.println("Fout bij ontvangen: " + e.getMessage());
                    }
                }
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    public static void main(String[] args) throws Exception {
        Client client = new Client(args[0], List.of(args).subList(1, args.length));
        client.startReceiving();
        System.out.println("Ingelogd als " + client.name + ". Typ: <contact> <bericht>");

        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String[] parts = in.nextLine().trim().split(" ", 2);
            if (parts.length < 2 || !client.sendChannels.containsKey(parts[0])) {
                System.out.println("Gebruik: <contact> <bericht>   contacten: " + client.sendChannels.keySet());
                continue;
            }
            try {
                client.send(parts[0], parts[1]);
            } catch (RemoteException e) {
                System.out.println("Fout bij verzenden: " + e.getMessage());
            }
        }
    }
}
