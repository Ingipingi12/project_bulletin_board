import java.util.Map;

/**
 * Toont elke seconde wat de servers zien: per partitie en replica het aantal berichten in elke cel.
 * Er staan geen namen op het bord, dus ook de monitor ziet niet wie met wie praat.
 */
public class Monitor {

    public static void main(String[] args) throws Exception {
        Board board = new Board(System.getenv().getOrDefault("SERVERS", "localhost:1099"));
        while (true) {
            StringBuilder out = new StringBuilder("\033[H\033[2J"); // ANSI-code: scherm leegmaken
            out.append("Bulletin board met ").append(Board.N).append(" cellen   (. = leeg, 1-9 = aantal berichten)\n\n");

            for (int p = 0; p < board.hosts.length; p++) {
                for (int r = 0; r < board.hosts[p].length; r++) {
                    String name = board.hosts[p][r].split("\\.")[0]; // "server-0.server:1099" -> "server-0"
                    out.append(String.format("P%d %-15s", p, name));

                    Map<Integer, Integer> sizes = board.cellSizes(p, r);
                    if (sizes == null) {
                        out.append("DOWN\n");
                        continue;
                    }
                    for (int i = 0; i < Board.N; i++) {
                        if (board.partition(i) != p) continue; // enkel de cellen van deze partitie
                        int c = sizes.getOrDefault(i, 0);
                        out.append(c == 0 ? '.' : c > 9 ? '+' : (char) ('0' + c));
                    }
                    int total = sizes.values().stream().mapToInt(Integer::intValue).sum();
                    out.append("  ").append(total).append(" berichten\n");
                }
                out.append('\n');
            }
            System.out.print(out);
            Thread.sleep(1000);
        }
    }
}
