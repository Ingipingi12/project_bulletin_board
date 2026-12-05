import java.util.ArrayList;
import java.util.List;

/**
 * Geautomatiseerde client: java Bot <naam> <aantalBots>
 * Bot "bot-k" heeft alle andere bots (bot-0 ... bot-(n-1)) als contact
 * en stuurt om de paar seconden een bericht naar een willekeurig contact.
 */
public class Bot {

    public static void main(String[] args) throws Exception {
        String name = args[0];
        int count = Integer.parseInt(args[1]);

        List<String> contacts = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            if (!("bot-" + k).equals(name)) contacts.add("bot-" + k);
        }

        Client client = new Client(name, contacts);
        client.startReceiving();

        for (int n = 1; ; n++) {
            Thread.sleep(2000 + Crypto.RANDOM.nextInt(4000));
            String to = contacts.get(Crypto.RANDOM.nextInt(contacts.size()));
            try {
                client.send(to, "bericht " + n + " van " + name);
            } catch (Exception e) {
                System.out.println("Fout bij verzenden: " + e.getMessage());
            }
        }
    }
}
