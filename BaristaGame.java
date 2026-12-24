import java.io.*;
import java.util.*;

/**
 * BARISTA MILK TEA SIMULATOR - Deluxe Edition
 * Author:  Crystelle Villanueva
 * Copyright (c) 2026 Crystelle Villanueva. MIT License (see LICENSE).
 *
 * Compile:  javac BaristaGame.java
 * Run:      java BaristaGame            (color + animation)
 *           java BaristaGame --plain    (no color, for old terminals)
 *
 * Pure ASCII, so it does not depend on the console's text encoding.
 */
public class BaristaGame {

    public static void main(String[] args) {
        boolean color = true;
        for (String a : args) if (a.equals("--plain")) color = false;
        if (color) Screen.enableAnsi();
        Screen.color = color;
        try {
            new Game().start();
        } finally {
            if (Screen.color) System.out.print(C.RESET + "\u001B[?25h");
        }
    }

    // =====================================================================
    //  VIEW: colors, frame, input
    // =====================================================================

    static final class C {
        static final String RESET = "\u001B[0m", BOLD = "\u001B[1m", DIM = "\u001B[2m";
        static final String RED = "\u001B[91m", GREEN = "\u001B[92m", YELLOW = "\u001B[93m";
        static final String BLUE = "\u001B[94m", PINK = "\u001B[95m", CYAN = "\u001B[96m";
        static final String WHITE = "\u001B[97m", BROWN = "\u001B[33m", PURPLE = "\u001B[35m";

        static String paint(String color, String text) { return color + text + RESET; }
    }

    static final class Screen {
        static final int WIDTH = 78;   // fits a default 80-column window
        static final int HEIGHT = 22;  // rows inside the frame
        static boolean color = true;
        static int speed = 100;        // animation delay in percent (0 = off)
        private static final Scanner IN = new Scanner(System.in);
        private static final boolean INTERACTIVE = System.console() != null;

        /** Windows 10+ consoles need a child cmd call to switch ANSI on. */
        static void enableAnsi() {
            if (!System.getProperty("os.name").toLowerCase().contains("win")) return;
            try {
                new ProcessBuilder("cmd", "/c", "").inheritIO().start().waitFor();
            } catch (Exception e) {
                System.out.println("Could not enable colors. Try: java BaristaGame --plain");
            }
        }

        static String rep(String s, int n) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < n; i++) b.append(s);
            return b.toString();
        }

        static String strip(String s) { return s.replaceAll("\u001B\\[[;\\d]*m", ""); }

        static String pad(String s, int width) {
            return s + rep(" ", Math.max(0, width - strip(s).length()));
        }

        /** Pads every line to one width so ASCII art stays aligned when centered. */
        static List<String> block(String color, String... art) {
            int w = 0;
            for (String s : art) w = Math.max(w, s.length());
            List<String> out = new ArrayList<>();
            for (String s : art) out.add(C.paint(color, pad(s, w)));
            return out;
        }

        static void draw(String title, List<String> lines) {
            int inner = WIDTH - 2;
            String edge = C.paint(C.BROWN, "|");
            String bar = C.paint(C.BROWN, "+" + rep("=", inner) + "+");
            List<String> rows = new ArrayList<>();
            rows.add(bar);
            rows.add(edge + center(C.paint(C.BOLD + C.YELLOW, title), inner) + edge);
            rows.add(C.paint(C.BROWN, "+" + rep("-", inner) + "+"));
            int top = Math.max(0, (HEIGHT - lines.size()) / 2);
            for (int i = 0; i < Math.max(HEIGHT, lines.size()); i++) {
                int k = i - top;
                String s = (k >= 0 && k < lines.size()) ? lines.get(k) : "";
                rows.add(edge + center(s, inner) + edge);
            }
            rows.add(bar);

            // Overwrite in place (no full clear) and send in one write: no flicker.
            StringBuilder out = new StringBuilder();
            if (color) {
                out.append("\u001B[?25l\u001B[H");
                for (String r : rows) out.append(r).append("\u001B[K\n");
                out.append("\u001B[J");
            } else {
                out.append(rep("\n", 40));
                for (String r : rows) out.append(strip(r)).append('\n');
            }
            System.out.print(out);
            System.out.flush();
        }

        private static int waiting() {
            try { return System.in.available(); }
            catch (IOException e) { return 0; }
        }

        /** True if the player pressed Enter while a scene was playing. */
        static boolean skipPressed() {
            if (!INTERACTIVE || waiting() == 0 || !IN.hasNextLine()) return false;
            IN.nextLine();
            return true;
        }

        private static String center(String s, int width) {
            int left = Math.max(0, (width - strip(s).length()) / 2);
            return pad(rep(" ", left) + s, width);
        }

        static void sleep(int ms) {
            try { Thread.sleep((long) ms * speed / 100); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }

        static String ask(String prompt) {
            while (skipPressed()) { }     // ignore keys mashed during animations
            if (color) System.out.print("\u001B[?25h");
            String p = " " + prompt + " > ";
            System.out.print(color ? C.paint(C.CYAN, p) : p);
            System.out.flush();
            if (!IN.hasNextLine()) {        // input closed (Ctrl+D / Ctrl+Z)
                System.out.println("\nGoodbye!");
                System.exit(0);
            }
            return IN.nextLine().trim();
        }

        static void pause() { ask("Press Enter"); }

        static void page(String title, String... lines) {
            draw(title, Arrays.asList(lines));
            pause();
        }

        static int choose(String title, List<String> lines, int min, int max) {
            while (true) {
                draw(title, lines);
                try {
                    int n = Integer.parseInt(ask("Choose " + min + "-" + max));
                    if (n >= min && n <= max) return n;
                } catch (NumberFormatException ignored) { }
            }
        }
    }

    // =====================================================================
    //  ANIMATION ENGINE: a character canvas plus particles
    // =====================================================================

    interface Painter { void paint(Canvas c, int t); }

    static final class Canvas {
        static final int W = Screen.WIDTH - 2, H = Screen.HEIGHT;
        private final char[][] ch = new char[H][W];
        private final String[][] col = new String[H][W];

        Canvas() {
            for (char[] row : ch) Arrays.fill(row, ' ');
        }

        /** Spaces are transparent, so sprites can overlap scenery. */
        void put(int x, int y, String text, String color) {
            if (y < 0 || y >= H) return;
            for (int i = 0; i < text.length(); i++) {
                int px = x + i;
                if (px < 0 || px >= W || text.charAt(i) == ' ') continue;
                ch[y][px] = text.charAt(i);
                col[y][px] = color;
            }
        }

        void sprite(int x, int y, String color, String... rows) {
            for (int i = 0; i < rows.length; i++) put(x, y + i, rows[i], color);
        }

        void center(int y, String text, String color) { put((W - text.length()) / 2, y, text, color); }

        void iris(double r) {
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    double d = Math.hypot((x - W / 2) / 2.0, y - H / 2);
                    if (d > r) ch[y][x] = ' ';
                    else if (d > r - 1) { ch[y][x] = '*'; col[y][x] = C.YELLOW; }
                }
        }

        List<String> lines() {
            List<String> out = new ArrayList<>();
            for (int y = 0; y < H; y++) {
                StringBuilder b = new StringBuilder();
                String current = null;
                for (int x = 0; x < W; x++) {
                    if (col[y][x] != null && !col[y][x].equals(current)) {
                        current = col[y][x];
                        b.append(current);
                    }
                    b.append(ch[y][x]);
                }
                out.add(b.append(C.RESET).toString());
            }
            return out;
        }
    }

    static final class Particles {
        private static final Random R = new Random();
        private static final String[] COLORS = { C.RED, C.GREEN, C.YELLOW, C.PINK, C.CYAN, C.WHITE };
        private final List<double[]> list = new ArrayList<>();   // x, y, vx, vy, life, color, glyph
        private final List<double[]> rings = new ArrayList<>();  // x, y, radius
        private final String glyphs;
        private final double gravity;

        Particles(String glyphs, double gravity) { this.glyphs = glyphs; this.gravity = gravity; }

        void burst(double x, double y, int count) {
            int color = R.nextInt(COLORS.length);
            rings.add(new double[] { x, y, 1 });
            for (int i = 0; i < count; i++) {
                double angle = R.nextDouble() * Math.PI * 2, power = 0.3 + R.nextDouble() * 0.9;
                list.add(new double[] { x, y, Math.cos(angle) * power * 2.2, Math.sin(angle) * power,
                    12 + R.nextInt(16), i % 3 == 0 ? R.nextInt(COLORS.length) : color, R.nextInt(glyphs.length()) });
            }
        }

        void step(Canvas c) {
            for (Iterator<double[]> it = rings.iterator(); it.hasNext(); ) {
                double[] g = it.next();
                for (int a = 0; a < 36; a++)
                    c.put((int) Math.round(g[0] + Math.cos(a * Math.PI / 18) * g[2] * 2),
                          (int) Math.round(g[1] + Math.sin(a * Math.PI / 18) * g[2]),
                          g[2] < 5 ? "+" : ".", C.WHITE);
                g[2] += 1.2;
                if (g[2] > 11) it.remove();
            }
            for (Iterator<double[]> it = list.iterator(); it.hasNext(); ) {
                double[] p = it.next();
                p[0] += p[2];
                p[1] += p[3];
                p[2] *= 0.93;                 // air drag
                p[3] = p[3] * 0.93 + gravity;
                if (--p[4] <= 0) { it.remove(); continue; }
                String glyph = p[4] < 5 ? "." : String.valueOf(glyphs.charAt((int) p[6]));
                c.put((int) Math.round(p[0] - p[2]), (int) Math.round(p[1] - p[3]), "'", COLORS[(int) p[5]]);
                c.put((int) Math.round(p[0]), (int) Math.round(p[1]), glyph, COLORS[(int) p[5]]);
            }
        }
    }

    // =====================================================================
    //  SCENES AND CUTSCENES (all original ASCII art)
    // =====================================================================

    static final class Art {
        static final String[] LOGO = {
            " ____   ___   ____    _      ____   _   _  ___  ____",
            "| __ ) / _ \\ | __ )  / \\    / ___| | | | |/ _ \\|  _ \\",
            "|  _ \\| | | ||  _ \\ / _ \\   \\___ \\ | |_| | | | | |_) |",
            "| |_) | |_| || |_) / ___ \\   ___) ||  _  | |_| |  __/",
            "|____/ \\___/ |____/_/   \\_\\ |____/ |_| |_|\\___/|_|"
        };
        private static final Random R = new Random();

        /** Runs a scene at about 25 frames per second. Enter skips it. */
        static void play(String title, int frames, Painter painter) {
            if (Screen.speed == 0) return;
            long next = System.nanoTime();
            for (int t = 0; t < frames; t++) {
                Canvas c = new Canvas();
                painter.paint(c, t);
                if (t < 14) c.iris(ease(t / 14.0) * 46);
                Screen.draw(title, c.lines());
                next += 330_000L * Screen.speed;      // steady 30 fps at normal speed
                long wait = (next - System.nanoTime()) / 1_000_000;
                if (wait > 0) try { Thread.sleep(wait); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                if (Screen.skipPressed()) return;
            }
        }

        /** Starts fast and settles gently (0..1). */
        static double ease(double p) {
            p = Math.max(0, Math.min(1, p));
            return 1 - Math.pow(1 - p, 3);
        }

        /** Types out dialogue over a backdrop, then waits for Enter. */
        static void talk(String title, Painter backdrop, String... text) {
            int total = 0;
            for (String s : text) total += s.length();
            final int length = total;
            Painter p = (c, t) -> {
                backdrop.paint(c, t);
                c.put(2, 15, "+" + Screen.rep("-", 70) + "+", C.WHITE);
                for (int i = 16; i < 21; i++) { c.put(2, i, "|", C.WHITE); c.put(73, i, "|", C.WHITE); }
                c.put(2, 21, "+" + Screen.rep("-", 70) + "+", C.WHITE);
                int left = t * 2;
                for (int i = 0; i < text.length && left > 0; i++) {
                    c.put(5, 16 + i, text[i].substring(0, Math.min(left, text[i].length())), C.YELLOW);
                    left -= text[i].length();
                }
            };
            play(title, length / 2 + 4, p);
            Canvas last = new Canvas();
            p.paint(last, length);
            Screen.draw(title, last.lines());
            Screen.pause();
        }

        // ---------- reusable pieces ----------

        private static void stars(Canvas c, int t) {
            for (int i = 0; i < 28; i++) {
                int x = (i * 37 + 5) % Canvas.W, y = (i * 5) % 7;
                c.put(x, y, (t / 4 + i) % 7 == 0 ? "*" : ".", C.WHITE);
            }
        }

        private static void shop(Canvas c, boolean lit, int t) {
            String sign = lit && (t / 6) % 2 == 0 ? C.PINK : C.CYAN;
            c.sprite(44, 4, C.BROWN,
                "      __________________      ",
                "     /                  \\     ",
                "    /____________________\\    ",
                "    |                    |    ",
                "    |  ____        ____  |    ",
                "    | |    |      |    | |    ",
                "    | |____|      |____| |    ",
                "    |        ____        |    ",
                "    |       |    |       |    ",
                "    |_______|___o|_______|    ");
            c.put(52, 6, "BOBA SHOP", lit ? sign : C.DIM);
            if (lit) {
                c.put(51, 9, "::::", C.YELLOW);
                c.put(63, 9, "::::", C.YELLOW);
            }
            c.put(0, 14, Screen.rep("=", Canvas.W), C.WHITE);
        }

        private static void walker(Canvas c, int x, int y, int t, String face, String hat, String color) {
            boolean step = (t / 3) % 2 == 0;
            c.sprite(x, y, color,
                "  " + hat, " " + face, step ? "  /|_|\\" : "  \\|_|/", "   |_|", step ? "   / \\" : "    ||");
        }

        private static void landlord(Canvas c, int x, int t) {
            walker(c, x, 9, x > 24 ? t : 0, "(>_>)", "_|=|_", C.RED);
        }

        // ---------- title ----------

        static void intro() {
            Particles fw = new Particles("*+o@", 0.04);
            String[] steam = { " ) )  ( ( ", "( (    ) )" };
            play("Press Enter to skip", 130, (c, t) -> {
                for (int i = 0; i < 24; i++) {          // raining boba pearls
                    int y = (t * (1 + i % 3) / 2 + i * 7) % 26;
                    c.put((i * 29 + 3) % Canvas.W, y, i % 4 == 0 ? "O" : "o", i % 2 == 0 ? C.PURPLE : C.BROWN);
                }
                for (int i = 0; i < LOGO.length; i++) {   // rows slide in from both sides
                    int off = Math.max(0, 80 - t * 3 + i * 5);
                    c.put(10 + (i % 2 == 0 ? -off : off), 3 + i, LOGO[i], (t / 8 + i) % 2 == 0 ? C.PINK : C.YELLOW);
                }
                if (t > 40) {
                    c.sprite(33, 11, C.WHITE, steam[(t / 5) % 2]);
                    c.sprite(32, 12, C.BROWN, " ________ ", "|        |]", "|  BOBA  |", " \\______/ ");
                    c.center(18, "~ MILK TEA SIMULATOR ~", C.CYAN);
                }
                if (t > 45 && t % 14 == 0) fw.burst(8 + R.nextInt(60), 2 + R.nextInt(14), 40);
                fw.step(c);
            });
        }

        // ---------- story ----------

        static void openingStory(String name) {
            play("PROLOGUE  (Enter skips)", 90, (c, t) -> {
                stars(c, t);
                c.sprite(66, 1, C.YELLOW, " _ ", "( (", " \\_)");
                shop(c, t > 65, t);
                walker(c, Math.min(34, t / 2 - 4), 9, t < 76 ? t : 0, "(^_^)", " ~~~", C.CYAN);
                c.center(17, "One quiet night on Mabini Street...", C.WHITE);
                if (t > 65) c.center(19, "*click*  The lights come on.", C.YELLOW);
            });
            talk("PROLOGUE", (c, t) -> { stars(c, t); shop(c, true, t); walker(c, 30, 9, 0, "(^o^)", " ~~~", C.CYAN); },
                name + ": This is it. My very own milk tea shop.",
                "Every saved coin went into these keys.",
                "Tomorrow, we open.");
            play("A KNOCK AT THE DOOR", 45, (c, t) -> {
                stars(c, t);
                shop(c, true, t);
                walker(c, 36, 9, 0, t < 20 ? "(^_^)" : "(O_O)", " ~~~", C.CYAN);
                landlord(c, Math.max(20, 76 - t * 2), t);
                if (t > 25) c.put(20, 7 - (t / 3) % 2, "KNOCK KNOCK!", C.RED);
            });
            talk("THE LANDLORD", (c, t) -> {
                    stars(c, t); shop(c, true, t);
                    walker(c, 36, 9, 0, "(O_O)", " ~~~", C.CYAN);
                    landlord(c, 20, t);
                },
                "Mr. Reyes: So you are my new tenant.",
                "Rent is $" + Game.RENT + ", due on the night of day " + Game.DAYS + ".",
                "Not a cent less. Sleep well!");
        }

        static void midWeek(int money) {
            Painter scene = (c, t) -> {
                shop(c, true, t);
                walker(c, 36, 9, 0, "(-_-)", " ~~~", C.CYAN);
                landlord(c, Math.max(22, 70 - t * 2), t);
            };
            play("A SURPRISE VISIT", 30, scene);
            talk("HALFWAY THERE", (c, t) -> scene.paint(c, 100),
                "Mr. Reyes: Just passing by. Definitely not checking on you.",
                "You have $" + money + " of the $" + Game.RENT + " rent.",
                money >= Game.RENT / 2 ? "Hmph. Not bad at all." : "You had better pick up the pace.");
        }

        static void sunrise(int day, Event event) {
            Particles fw = new Particles("*+.", 0.04);
            Painter p = (c, t) -> {
                int sunY = Math.max(1, 9 - t / 5);
                c.sprite(34, sunY, C.YELLOW, "  \\ | /  ", "-- (O) --", "  / | \\  ");
                c.sprite((t / 2) % 90 - 14, 2, C.WHITE, "   .--.  ", " .(    ). ", "(___.__)__)");
                c.sprite(70 - (t / 3) % 90, 5, C.WHITE, "  _  ", "_( )_", "(_____)");
                String bird = (t / 4) % 2 == 0 ? "v" : "-";
                c.put(t - 8, 4, bird + "  " + bird, C.CYAN);
                shop(c, false, t);
                walker(c, 30, 9, 0, "(^_^)", " ~~~", C.CYAN);
                if (event == Event.RAINY) {
                    for (int i = 0; i < 40; i++) c.put((i * 31 + 80 - t % 76) % Canvas.W, (i * 3 + t) % 14, "/", C.BLUE);
                } else if (event == Event.HEATWAVE) {
                    for (int i = 0; i < 6; i++) c.put(i * 13 + (t / 3 + i) % 4, 13, "~^~", C.RED);
                } else if (event == Event.RUSH) {
                    for (int i = 0; i < 4; i++) walker(c, (t + i * 9) % 46 - 8, 9, t + i, "(o_o)", " ___", C.BLUE);
                } else if (event == Event.FESTIVAL) {
                    if (t % 12 == 0) fw.burst(8 + R.nextInt(60), 2 + R.nextInt(6), 30);
                    fw.step(c);
                } else if (event == Event.CRITIC && (t / 5) % 2 == 0) {
                    c.center(1, "!! THE CRITIC IS COMING !!", C.PURPLE);
                }
                c.center(16, "DAY " + day + " of " + Game.DAYS, C.WHITE);
                c.center(18, event.label.toUpperCase(), C.CYAN);
                c.center(19, event.text, C.WHITE);
            };
            play("Good morning!", 65, p);
            Canvas last = new Canvas();
            p.paint(last, 64);
            Screen.draw("Day " + day + " forecast", last.lines());
            Screen.pause();
        }

        // ---------- serving ----------

        static List<String> person(Customer c, boolean step) {
            return Screen.block(c.type.color,
                "  " + c.type.hat + "  ",
                " " + c.type.face + " ",
                "  /|_|\\  ",
                step ? "   / \\   " : "   | |   ");
        }

        private static void counter(Canvas c) {
            c.sprite(50, 9, C.BROWN, " _______________________", "|_______________________|",
                " ||                   ||", " ||                   ||");
            c.sprite(62, 6, C.WHITE, " ___ ", "|[_]|", "|___|");
            c.put(0, 14, Screen.rep("=", Canvas.W), C.WHITE);
        }

        static void walkIn(Customer cu) {
            if (cu.type == Type.CRITIC) {
                play("SOMEONE IMPORTANT...", 45, (c, t) -> {
                    for (int y = 0; y < 14; y++) c.put(36 - y, y, "/" + Screen.rep((t / 3) % 2 == 0 ? " ." : ". ", y) + " \\", C.YELLOW);
                    if (t > 18) walker(c, 32, 9, 0, cu.type.face, cu.type.hat, C.PURPLE);
                    if (t > 22) c.center(17, "THE FOOD CRITIC HAS ARRIVED", (t / 4) % 2 == 0 ? C.PURPLE : C.WHITE);
                });
            }
            play("*ding-dong*  A customer!", 42, (c, t) -> {
                counter(c);
                c.sprite(1, 4, C.BROWN, " ______ ", "|      |", "|      |", "|      |", "|     o|",
                    "|      |", "|      |", "|      |", "|      |", "|______|");
                int x = 2 + (int) Math.round(32 * ease(t / 32.0));
                walker(c, x, 9, t < 32 ? t : 0, cu.type.face, cu.type.hat.trim(), cu.type.color);
                if (t < 12) c.put(10, 3, "*ding*", C.YELLOW);
                if (t > 32) c.put(Math.max(2, x - 6), 7, "( " + cu.drink.label + ", please! )", C.PINK);
            });
        }

        /** Pours each ingredient into the cup, shakes it, then seals it. */
        static void brew(List<Ingredient> used) {
            int rows = 10, n = used.size(), each = 16;
            play("BREWING...", n * each + 40, (c, t) -> {
                int shaking = t - n * each;
                int x = 31 + (shaking >= 0 && shaking < 24 ? (int) Math.round(Math.sin(shaking * 1.6) * 6) : 0);
                int pouring = Math.min(n - 1, t / each);
                double filled = Math.min(rows, rows * Math.min(t, n * each) / (double) (n * each));
                c.sprite(x, 6, C.WHITE, " __________ ");
                for (int r = 0; r < rows; r++) {
                    int y = 16 - r;
                    c.put(x, y, "|          |", C.WHITE);
                    if (r < filled) {
                        Ingredient g = used.get(Math.min(n - 1, r * n / rows));
                        c.put(x + 1, y, Screen.rep(g.fill, 10), g.color);
                    }
                }
                c.put(x, 17, " \\________/ ", C.WHITE);
                Ingredient g = used.get(pouring);
                if (shaking < 0) {
                    for (int y = 3; y < 16 - (int) filled; y++) c.put(x + 5 + (y + t) % 2, y, g.fill, g.color);
                    c.sprite(x + 6, 1, g.color, " ____ ", "/    |", "\\____|");
                    c.center(19, "Adding " + g.label, g.color);
                } else if (shaking < 24) {
                    c.center(19, "SHAKE  SHAKE  SHAKE!", (t / 3) % 2 == 0 ? C.PINK : C.YELLOW);
                    c.put(x - 5, 10 + t % 3, "))", C.CYAN);
                    c.put(x + 15, 12 - t % 3, "((", C.CYAN);
                } else {
                    int lid = Math.min(5, shaking - 24);
                    c.put(x, lid, "[==========]", C.RED);
                    c.put(x + 5, lid - 1, "||", C.PINK);
                    c.put(x + 5, lid - 2, "||", C.PINK);
                    c.center(19, "Sealed!", C.GREEN);
                }
            });
        }

        static void reaction(Customer cu, boolean happy, String line) {
            Particles p = new Particles(happy ? "*+$o@" : "';:~,", happy ? 0.05 : 0.1);
            play(happy ? "DELICIOUS!" : "OH NO...", 55, (c, t) -> {
                int shake = !happy && t < 20 ? (t % 2) * 4 - 2 : 0;
                int jump = happy && (t / 4) % 2 == 0 ? 1 : 0;
                if (happy && (t == 0 || t == 12 || t == 24)) p.burst(t == 0 ? 38 : t == 12 ? 16 : 60, 7, 70);
                if (!happy && t == 4) p.burst(38, 9, 80);
                p.step(c);
                c.sprite(34 + shake, 8 - jump, happy ? C.GREEN : C.RED,
                    happy ? "\\(^o^)/" : " (>_<)", "  |_|", "  / \\");
                if (!happy) c.sprite(46 + shake, 12, C.BROWN, "  __", " /  \\___", "~~~~~~~~~~~");
                c.center(2 + Math.max(0, 6 - t), happy ? "Y U M !" : "Y U C K !", happy ? C.YELLOW : C.RED);
                c.center(16, cu.name + ": \"" + line + "\"", C.WHITE);
            });
        }

        static void combo(int streak) {
            Particles p = new Particles("*+#@", 0.04);
            play("COMBO!", 45, (c, t) -> {
                if (t % 8 == 0 && t < 32) p.burst(8 + R.nextInt(60), 3 + R.nextInt(14), 50);
                p.step(c);
                String col = (t / 3) % 2 == 0 ? C.YELLOW : C.PINK;
                c.center(9, "<<<  " + streak + " IN A ROW  >>>", col);
                c.center(11, streak >= 12 ? "UNSTOPPABLE!" : streak >= 8 ? "ON FIRE!" : "NICE STREAK!", C.CYAN);
            });
        }

        static void trophy(String label) {
            Particles p = new Particles("*+.", 0.03);
            play("ACHIEVEMENT UNLOCKED", 50, (c, t) -> {
                if (t == 14 || t == 26) p.burst(38, 9, 80);
                p.step(c);
                c.sprite(30, Math.min(5, t - 8), C.YELLOW, "  ___________  ", " '._==_==_=_.' ", " .-\\:      /-. ",
                    " | (|:.     |) |", "  '-|:.    |-'  ", "    \\::.   /    ", "     '::..'      ",
                    "     _.' '._     ", "    '-------'    ");
                c.center(17, label, (t / 4) % 2 == 0 ? C.PINK : C.WHITE);
            });
        }

        // ---------- night and finale ----------

        static void nightClose(int day, int earned, int wallet) {
            play("CLOSING TIME", 65, (c, t) -> {
                stars(c, t);
                c.sprite(8, 1 + Math.max(0, 4 - t / 5), C.YELLOW, " _ ", "( (", " \\_)");
                shop(c, t < 45, t);
                walker(c, 30 - Math.max(0, t - 40), 9, t > 40 ? t : 0, "(-o-)", " ~~~", C.CYAN);
                int counted = earned * Math.min(t, 40) / 40;
                c.center(17, "Day " + day + " earnings: $" + counted, C.GREEN);
                c.center(19, "Wallet: $" + (wallet - earned + counted), C.YELLOW);
                if (t < 40 && t % 3 != 0) c.put(20 + (t * 7) % 36, 16 + t % 5, "($)", C.YELLOW);
            });
        }

        static void rentDay(int money) {
            play("THE FINAL NIGHT", 75, (c, t) -> {
                stars(c, t);
                shop(c, true, t);
                walker(c, 36, 9, 0, "(o_o)", " ~~~", C.CYAN);
                landlord(c, Math.max(20, 70 - t), t);
                c.center(17, "Mr. Reyes counts the money...", C.WHITE);
                if (t > 30) c.center(19, "$" + money * Math.min(t - 30, 30) / 30 + "  of  $" + Game.RENT, C.YELLOW);
            });
        }
    }

    // =====================================================================
    //  STORY: a rival, three hard choices, eight endings
    // =====================================================================

    static final class Story {
        int kind;            // how much the neighbourhood loves you (0..6)
        boolean soldOut;     // took the rival's powder deal

        private static final String[] CAT = { " /\\_/\\ ", "( o.o )", " > ^ < " };
        private static final String[] DUKE = { "  _===_ ", " (-_-)  ", "  /|$|\\ ", "   / \\  " };
        private static final String[] CART = { " _________ ", "/_/_/_/_/_\\", " | TEA  o| ", " |_______| ", "  (O)  (O) " };

        private static void person(Canvas c, int x, int y, String face, String color) {
            c.sprite(x, y, color, face, " /|\\", " / \\");
        }

        private static void rain(Canvas c, int t, int drops, String g) {
            for (int i = 0; i < drops; i++) c.put((i * 31 + i / 3) % Canvas.W, (i * 5 + t) % 14, g, C.BLUE);
        }

        /** Shows the scene, then the question. Returns 1, 2 or 3. */
        private static int ask(String title, Painter scene, String[] talk, String... options) {
            Art.play(title, 60, scene);
            Art.talk(title, (c, t) -> scene.paint(c, 60), talk);
            return Screen.choose("WHAT DO YOU DO?", Screen.block(C.WHITE, options), 1, options.length);
        }

        private static void after(String... lines) {
            Art.talk("...", (c, t) -> c.sprite(35, 6, C.YELLOW, CAT), lines);
        }

        /** Returns {money change, reputation change}. */
        int[] chapter(int day) {
            if (day == 2) {
                int n = ask("THE RIVAL", (c, t) -> {
                        int drop = (int) (8 * Art.ease(t / 25.0));
                        c.sprite(3, drop - 6, C.RED, " ____________ ", "| MEGA-SIP!! |", "|  $1 BOBA   |",
                            "|   _    _   |", "|  |_|  |_|  |", "|____________|");
                        if (drop == 8) c.put(3, 10, "** BOOM! **", C.YELLOW);
                        c.sprite(70 - (int) (30 * Art.ease((t - 20) / 30.0)), 9, C.PURPLE, DUKE);
                    },
                    new String[] { "Duke: Cute little shop. It would be a shame if it starved.",
                                   "Use my instant powder. I'll pay you $40 today.",
                                   "Nobody will ever know." },
                    "[1] \"No. My tea is brewed fresh.\"", "[2] Take the money and the powder",
                    "[3] Offer Duke a cup and ask what happened to him");
                if (n == 1) { kind++; after("Duke: Pride doesn't pay rent.", "A neighbour heard you. She tells everyone."); return new int[] { 0, 1 }; }
                if (n == 2) { soldOut = true; after("The cash is warm. The tea tastes like chalk."); return new int[] { 40, -1 }; }
                kind += 2; after("Duke stares into the cup for a long time.", "Duke: ...I had a shop like this once.");
                return new int[] { -5, 0 };
            }
            if (day == 4) {
                int n = ask("THE RAINY STRANGER", (c, t) -> {
                        rain(c, t, 50, "/");
                        person(c, (int) (34 * Art.ease(t / 45.0)), 10, "(;_;)", C.CYAN);
                        c.sprite(60, 11, C.YELLOW, CAT);
                    },
                    new String[] { "Lola Nena: My husband and I drank tea here every Friday.",
                                   "He is gone now. I have no money today.",
                                   "May I just sit for a while?" },
                    "[1] Make her his favourite, free", "[2] Offer half price", "[3] \"Sorry, customers only.\"");
                if (n == 1) { kind += 2; after("She cries into the cup, then smiles.", "Lola Nena: You kept this place warm."); return new int[] { -10, 1 }; }
                if (n == 2) { kind++; after("She counts out coins, slowly. She thanks you anyway."); return new int[] { 3, 0 }; }
                after("The door closes. The cat will not look at you."); return new int[] { 0, -1 };
            }
            if (day == 6) {
                Particles glass = new Particles("/\\<>'", 0.09);
                int n = ask("THE STORM", (c, t) -> {
                        rain(c, t, 90, "/");
                        if (t % 23 < 3) c.sprite(12, 0, C.YELLOW, "  __/", " /_  ", "  / ", " /  ");
                        int fall = (int) Math.min(8, t * t / 60.0);
                        c.put(32, 3 + fall, "[ BOBA SHOP ]", C.PINK);
                        if (t == 22) glass.burst(38, 11, 70);
                        glass.step(c);
                    },
                    new String[] { "CRASH! The sign is in pieces.",
                                   "A note is taped to the door: 'Should have joined me.'",
                                   "Tomorrow is rent day AND the critic." },
                    "[1] Ask the neighbours for help", "[2] Pay $30 for a rush repair", "[3] Post Duke's note online");
                if (n == 1 && kind >= 2) { kind += 2; after("Lanterns. Hammers. Half the street shows up.", "You did not have to do this alone."); return new int[] { 0, 1 }; }
                if (n == 1) { after("You knock on six doors. Nobody knows you yet.", "You tape the sign together by yourself."); return new int[] { 0, -1 }; }
                if (n == 2) { after("The sign glows again. Your wallet does not."); return new int[] { -30, 1 }; }
                if (soldOut) { after("Duke posts your powder receipts in reply.", "The comments are brutal."); return new int[] { 0, -2 }; }
                kind--; after("The post goes viral. So does the fighting."); return new int[] { 20, 0 };
            }
            return new int[] { 0, 0 };
        }

        enum End {
            CLOSED("LIGHTS OUT", C.BLUE, "The shelves are bare. Nobody came.", "You leave the key under the mat."),
            ALONE("EVICTED", C.RED, "Mr. Reyes changes the lock.", "You walk to the bus stop in the rain."),
            CART("THE LITTLE CART", C.CYAN, "You lost the shop, not the people.", "Lola Nena is first in line at your cart."),
            MIRACLE("MIRACLE ON MABINI", C.PINK, "A jar of coins sits on your counter.", "The whole street paid what you could not."),
            HOLLOW("THE HOLLOW CROWN", C.PURPLE, "Rent is paid. MegaSip's logo hangs on your door.", "You cannot remember how real tea smells."),
            QUIET("A QUIET VICTORY", C.GREEN, "Mr. Reyes nods and takes the envelope.", "You sleep well for the first time all week."),
            HOME("A SECOND HOME", C.YELLOW, "Mr. Reyes: My wife ran a tea shop in this room.", "Keep it open. Next month, pay what you can."),
            LEGEND("LEGEND OF MABINI", C.YELLOW, "Lanterns, drums, a line around the block!", "Even Duke queues up, holding his own cup.");

            final String title, color, one, two;
            End(String title, String color, String one, String two) {
                this.title = title; this.color = color; this.one = one; this.two = two;
            }
            boolean keepsShop() { return ordinal() >= MIRACLE.ordinal() && this != CLOSED; }
        }

        End judge(int reputation, int money) {
            if (reputation == 0) return End.CLOSED;
            boolean loved = kind >= 4 && !soldOut;
            if (money < Game.RENT) {
                if (loved && Game.RENT - money <= 60) return End.MIRACLE;
                return kind >= 3 ? End.CART : End.ALONE;
            }
            if (soldOut) return End.HOLLOW;
            if (loved) return reputation >= 4 ? End.LEGEND : End.HOME;
            return End.QUIET;
        }

        static void cutscene(End e) {
            Particles p = new Particles("*+o@$", 0.04);
            Random r = new Random();
            Painter scene = (c, t) -> {
                switch (e) {
                    case CLOSED:
                        c.sprite(30, 5, t < 40 || (t < 70 && t % 6 < 3) ? C.YELLOW : C.DIM,
                            "    _|_    ", "   /   \\   ", "  (_____)  ");
                        for (int i = 0; i < 12; i++) c.put((i * 13 + t / 6) % Canvas.W, (i * 3 + t / 3) % 14, ".", C.DIM);
                        person(c, 34 + Math.max(0, t - 60) / 2, 10, "(u_u)", C.BLUE);
                        break;
                    case ALONE:
                        rain(c, t, 90, "|");
                        c.sprite(60, 6, C.WHITE, " ____ ", "|BUS |", "|STOP|", "  ||  ", "  ||  ", "  ||  ", "  ||  ", "  ||  ");
                        person(c, (int) (50 * Art.ease(t / 110.0)), 10, "(T_T)", C.CYAN);
                        break;
                    case CART:
                        c.sprite(34, 2, C.YELLOW, "\\ | /", "- O -", "/ | \\");
                        c.sprite((int) (30 * Art.ease(t / 60.0)), 9, C.BROWN, CART);
                        person(c, 78 - (int) (34 * Art.ease((t - 30) / 60.0)), 10, "(^-^)", C.PINK);
                        break;
                    case MIRACLE:
                        c.sprite(32, 7, C.WHITE, " _______ ", "[_______]", "|       |", "| $ $ $ |", "|_______|");
                        for (int i = 0; i < 6; i++) c.put(34 + i % 5, (t + i * 4) % 9, "($)", C.YELLOW);
                        for (int i = 0; i < 6; i++) person(c, (i < 3 ? i * 9 + 2 : i * 9 + 22), 11 - (t / 5 + i) % 2, "(;u;)", i % 2 == 0 ? C.PINK : C.CYAN);
                        break;
                    case HOLLOW:
                        c.center(2, t % 20 < 17 ? "M E G A - S I P" : "M E G A - S  P", C.RED);
                        for (int i = 0; i < 8; i++) c.put((i * 10 + t / 2) % Canvas.W, 6, "[_]", C.DIM);
                        c.put(0, 7, Screen.rep("=o", 38), C.DIM);
                        person(c, 35, 10, "(-_-)", C.PURPLE);
                        break;
                    case QUIET:
                        for (int i = 0; i < 20; i++) c.put((i * 37) % Canvas.W, i % 7, (t / 8 + i) % 5 == 0 ? "*" : ".", C.WHITE);
                        c.sprite(36, 6 - (t / 8) % 2, C.WHITE, " ) ) ");
                        c.sprite(34, 8, C.BROWN, " _______ ", "|       |]", " \\_____/ ");
                        c.sprite(50, 11, C.YELLOW, CAT);
                        c.put(57, 10 - (t / 10) % 3, "z", C.CYAN);
                        break;
                    case HOME:
                        for (int i = 0; i < 9; i++) c.put((i * 11 + t / 7) % Canvas.W, 13 - (t / 3 + i * 4) % 13, "<3", C.PINK);
                        person(c, 8 + (int) (20 * Art.ease(t / 70.0)), 10, "(;_;)", C.RED);
                        person(c, 44, 10, "(^_^)", C.CYAN);
                        c.sprite(56, 11, C.YELLOW, CAT);
                        break;
                    default:
                        if (t % 8 == 0 && t < 130) p.burst(6 + r.nextInt(66), 2 + r.nextInt(7), 60);
                        p.step(c);
                        for (int x = 2; x < 74; x += 8) c.sprite(x, (t / 6 + x) % 2, C.RED, "(@)");
                        for (int i = 0; i < 8; i++) person(c, i * 9 + 2, 11 - (t / 4 + i) % 2, "\\(^o^)/", i % 2 == 0 ? C.GREEN : C.PINK);
                }
                c.put(0, 14, Screen.rep("=", Canvas.W), C.WHITE);
                if (t > 40) c.center(17, e.one.substring(0, Math.min(e.one.length(), t - 40)), C.WHITE);
                if (t > 90) c.center(19, e.two.substring(0, Math.min(e.two.length(), t - 90)), C.WHITE);
                if (t > 140) c.center(21, "~ " + e.title + " ~", e.color);
            };
            Art.play(e.title, 170, scene);
            Canvas last = new Canvas();
            scene.paint(last, 171);
            Screen.draw(e.title, last.lines());
            Screen.pause();
        }
    }

    // =====================================================================
    //  MODEL
    // =====================================================================

    enum Ingredient {
        BLACK_TEA("Black Tea", C.BROWN, "~"), GREEN_TEA("Green Tea", C.GREEN, "~"),
        MILK("Milk", C.WHITE, "="), OAT_MILK("Oat Milk", C.YELLOW, "="),
        TARO("Taro", C.PURPLE, "%"), MATCHA("Matcha", C.GREEN, "%"),
        STRAWBERRY("Strawberry", C.RED, "*"), MANGO("Mango", C.YELLOW, "*"),
        BROWN_SUGAR("Brown Sugar", C.BROWN, ":"), TAPIOCA("Tapioca", C.PURPLE, "o"),
        CHEESE_FOAM("Cheese Foam", C.WHITE, "^"), JELLY("Coconut Jelly", C.CYAN, "#"),
        COFFEE("Coffee", C.BROWN, "@"), HONEY("Honey", C.YELLOW, "+");

        final String label, color, fill;
        Ingredient(String label, String color, String fill) {
            this.label = label; this.color = color; this.fill = fill;
        }
    }

    enum Drink {
        CLASSIC("Classic Milk Tea", 1, 4, "BLACK_TEA MILK"),
        BOBA("Pearl Milk Tea", 1, 5, "BLACK_TEA MILK TAPIOCA"),
        TARO("Taro Milk Tea", 1, 5, "TARO MILK TAPIOCA"),
        MATCHA("Matcha Latte", 2, 5, "MATCHA MILK"),
        STRAWBERRY("Strawberry Boba", 2, 6, "STRAWBERRY MILK TAPIOCA"),
        SUGAR("Brown Sugar Boba", 3, 6, "BROWN_SUGAR MILK TAPIOCA"),
        MANGO("Mango Green Tea", 3, 6, "GREEN_TEA MANGO JELLY"),
        HONEY("Honey Green Tea", 4, 5, "GREEN_TEA HONEY"),
        FOAM("Cheese Foam Tea", 4, 6, "BLACK_TEA CHEESE_FOAM"),
        DIRTY("Dirty Boba Latte", 5, 7, "COFFEE MILK BROWN_SUGAR TAPIOCA"),
        CLOUD("Taro Cloud", 6, 7, "TARO OAT_MILK CHEESE_FOAM JELLY");

        final String label;
        final int unlockDay, price;
        final List<Ingredient> recipe = new ArrayList<>();
        Drink(String label, int unlockDay, int price, String parts) {
            this.label = label; this.unlockDay = unlockDay; this.price = price;
            for (String p : parts.split(" ")) recipe.add(Ingredient.valueOf(p));
        }

        String recipeText() {
            List<String> names = new ArrayList<>();
            for (Ingredient i : recipe) names.add(i.label);
            return String.join(" + ", names);
        }
    }

    enum Type {
        REGULAR("Regular", "(^_^)", "  _  ", C.CYAN, 30, 1, 1.0,
                "Hi! Can I get a drink?", "Perfect, thank you!", "Hmm, not quite."),
        STUDENT("Student", "(o_o)", " [=] ", C.BLUE, 26, 0, 1.0,
                "Exam in ten minutes, help!", "You saved my grade!", "I'll fail AND be thirsty."),
        GRANNY("Granny", "(@v@)", " ~~~ ", C.PINK, 45, 2, 1.0,
                "Take your time, dear.", "Lovely, just lovely.", "Oh... that's all right, dear."),
        GRUMPY("Grumpy", "(-_-)", " ___ ", C.BROWN, 20, 2, 1.0,
                "Make it quick.", "...Fine. It's good.", "Unbelievable."),
        VIP("VIP", "(B-B)", " $$$ ", C.YELLOW, 25, 5, 1.5,
                "I expect perfection.", "Exquisite!", "I expected better."),
        CRITIC("Food Critic", "(0.0)", " ,^, ", C.PURPLE, 28, 6, 2.0,
                "I write for Sip Weekly. Impress me.", "Five stars in my column!", "My readers will hear of this.");

        final String label, face, hat, color, hello, happy, angry;
        final int patience, tip;
        final double scoreBoost;
        Type(String label, String face, String hat, String color, int patience, int tip,
             double scoreBoost, String hello, String happy, String angry) {
            this.label = label; this.face = face; this.hat = hat; this.color = color;
            this.patience = patience; this.tip = tip; this.scoreBoost = scoreBoost;
            this.hello = hello; this.happy = happy; this.angry = angry;
        }
    }

    enum Event {
        SUNNY("Sunny Day", "A calm day. Nothing special."),
        RAINY("Rainy Day", "Fewer customers, but each tips $1 extra."),
        RUSH("Rush Hour", "Two extra customers today!"),
        HEATWAVE("Heatwave", "Everyone wants FULL ice (from Day 3)."),
        FESTIVAL("Night Market Festival", "Drinks sell for $1 more."),
        CRITIC("Critic in Town", "A food critic will visit. Double points!");

        final String label, text;
        Event(String label, String text) { this.label = label; this.text = text; }
    }

    enum Upgrade {
        SEALER("Turbo Cup Sealer", 25, "+8 seconds of customer patience"),
        TIPJAR("Cute Tip Jar", 30, "+$1 tip on every correct drink"),
        POSTER("Recipe Poster", 35, "Recipes are always shown"),
        PLUSH("Lucky Boba Plush", 40, "Your first mistake each day keeps your streak");

        final String label, text;
        final int cost;
        Upgrade(String label, int cost, String text) { this.label = label; this.cost = cost; this.text = text; }
    }

    enum Achievement {
        FIRST("First Pour", "Serve your first correct drink"),
        STREAK5("On a Roll", "5 correct drinks in a row"),
        STREAK12("Unstoppable", "12 correct drinks in a row"),
        SPEED("Lightning Hands", "Finish an order in under 6 seconds"),
        PERFECT("Flawless Day", "No mistakes for a whole day"),
        CRITIC("Critic's Choice", "Impress the food critic"),
        SHOPPER("Renovator", "Buy your first upgrade"),
        RENT("Rent Paid!", "Survive the whole week"),
        TYCOON("Boba Tycoon", "Score 6000 points in one run");

        final String label, text;
        Achievement(String label, String text) { this.label = label; this.text = text; }
    }

    static final class Customer {
        final String name;
        final Type type;
        final Drink drink;
        int sugar = -1;     // -1 means "no preference"
        char ice = ' ';
        Customer(String name, Type type, Drink drink) { this.name = name; this.type = type; this.drink = drink; }
    }

    static final class Profile {
        String name;
        int bestScore, games, served;
        final Set<Achievement> achievements = EnumSet.noneOf(Achievement.class);
        Profile(String name) { this.name = name; }
    }

    // =====================================================================
    //  SAVE DATA (plain text file)
    // =====================================================================

    static final class SaveData {
        private static final File FILE = new File("barista_save.properties");
        private final Properties data = new Properties();

        SaveData() {
            if (!FILE.exists()) return;
            try (InputStream in = new FileInputStream(FILE)) {
                data.load(in);
            } catch (IOException e) {
                System.out.println("Could not read save file: " + e.getMessage());
                Screen.pause();
            }
        }

        boolean exists(String name) { return data.containsKey(name + ".best"); }

        Profile load(String name) {
            Profile p = new Profile(name);
            p.bestScore = number(name + ".best");
            p.games = number(name + ".games");
            p.served = number(name + ".served");
            for (String s : data.getProperty(name + ".ach", "").split(",")) {
                for (Achievement a : Achievement.values()) if (a.name().equals(s)) p.achievements.add(a);
            }
            return p;
        }

        private int number(String key) {
            try { return Integer.parseInt(data.getProperty(key, "0")); }
            catch (NumberFormatException e) { return 0; }
        }

        void save(Profile p) {
            data.setProperty(p.name + ".best", "" + p.bestScore);
            data.setProperty(p.name + ".games", "" + p.games);
            data.setProperty(p.name + ".served", "" + p.served);
            List<String> ach = new ArrayList<>();
            for (Achievement a : p.achievements) ach.add(a.name());
            data.setProperty(p.name + ".ach", String.join(",", ach));
            try (OutputStream out = new FileOutputStream(FILE)) {
                data.store(out, "Barista Boba Shop save");
            } catch (IOException e) {
                System.out.println("Could not save: " + e.getMessage());
                Screen.pause();
            }
        }

        List<Profile> ranking() {
            List<Profile> all = new ArrayList<>();
            for (String k : data.stringPropertyNames()) {
                if (k.endsWith(".best")) all.add(load(k.substring(0, k.length() - 5)));
            }
            all.sort((a, b) -> b.bestScore - a.bestScore);
            return all;
        }
    }

    // =====================================================================
    //  GAME CONTROLLER
    // =====================================================================

    static final class Game {
        static final int DAYS = 7;
        static final int RENT = 200;
        private static final String[] NAMES = { "Alice", "Bob", "Charlie", "Diana", "Edward", "Fiona",
            "George", "Zoe", "Mika", "Jun", "Paolo", "Bea", "Kenji", "Liza" };

        private final SaveData saves = new SaveData();
        private final Random random = new Random();
        private Profile player;

        // state of the current run
        private final Set<Upgrade> upgrades = EnumSet.noneOf(Upgrade.class);
        private int money, score, streak, reputation, day;
        private int made, missed, earned, dayScore;
        private boolean quit, shield;
        private Story story;

        void start() {
            if (Screen.color) System.out.print("\u001B[2J\u001B[3J");
            Art.intro();
            while (true) {
                List<String> m = new ArrayList<>(Screen.block(C.PINK, Art.LOGO));
                m.add("");
                m.add(player == null ? C.paint(C.DIM, "Not logged in")
                                     : C.paint(C.GREEN, "Barista: " + player.name + "  |  Best: " + player.bestScore));
                m.add("");
                m.addAll(Screen.block(C.WHITE,
                    "[1] Open the Shop      [5] Recipe Book",
                    "[2] Tutorial           [6] Achievements",
                    "[3] Login / Register   [7] Settings",
                    "[4] Leaderboard        [8] Exit"));
                switch (Screen.choose("MILK TEA SIMULATOR - Deluxe", m, 1, 8)) {
                    case 1: play(); break;
                    case 2: tutorial(); break;
                    case 3: login(); break;
                    case 4: leaderboard(); break;
                    case 5: recipeBook(DAYS); break;
                    case 6: achievements(); break;
                    case 7: settings(); break;
                    default:
                        Screen.page("See you soon!", C.paint(C.YELLOW, "Thanks for playing!"), "", "( ^_^)/");
                        return;
                }
            }
        }

        // ---------- menus ----------

        private void login() {
            Screen.draw("WHO IS BREWING?", Arrays.asList("Type your name.", "",
                "A new name creates a new profile.", "Leave it blank to go back."));
            String name = Screen.ask("Name");
            if (name.isEmpty()) return;
            if (!name.matches("[A-Za-z0-9_]{1,12}")) {
                Screen.page("Invalid name", "Use 1-12 letters, numbers or underscores.");
                return;
            }
            boolean known = saves.exists(name);
            player = saves.load(name);
            saves.save(player);
            Screen.page("Hello!", (known ? "Welcome back, " : "Profile created, ") + name + "!");
        }

        private void tutorial() {
            Screen.page("TUTORIAL 1/4 - Your goal",
                "You run a milk tea shop for " + DAYS + " days.",
                "", "On the last night the landlord collects " + C.paint(C.YELLOW, "$" + RENT + " rent") + ".",
                "Serve drinks correctly to earn money and tips.");
            Screen.page("TUTORIAL 2/4 - Taking orders",
                "Each ingredient has a number on the shelf.",
                "", "Type the numbers with spaces:   " + C.paint(C.CYAN, "1 3 10"),
                "or the names with commas:       " + C.paint(C.CYAN, "black tea, milk, tapioca"),
                "", "Extra or missing ingredients ruin the drink.",
                "Type " + C.paint(C.CYAN, "r") + " for the recipe book, " + C.paint(C.CYAN, "q") + " to quit the run.");
            Screen.page("TUTORIAL 3/4 - Scoring",
                "Faster drinks earn more points.",
                "If patience runs out, you still sell the drink but get no tip.",
                "", "Correct drinks in a row build a " + C.paint(C.PINK, "STREAK") + " bonus.",
                "From Day 3, customers also choose sugar and ice.",
                "Between days you can buy upgrades. Spend wisely: rent is coming!");

            // hands-on practice
            Customer c = new Customer("Coach Mika", Type.GRANNY, Drink.BOBA);
            while (true) {
                Screen.draw("TUTORIAL 4/4 - Try it!", orderScreen(c, true));
                String in = Screen.ask("Ingredients (or 'skip')");
                if (in.equalsIgnoreCase("skip")) return;
                Set<Ingredient> got = parse(in);
                if (got != null && got.equals(EnumSet.copyOf(c.drink.recipe))) break;
                Screen.page("Almost!", "The recipe is: " + c.drink.recipeText(), "", "Hint: type  1 3 10");
            }
            Art.brew(c.drink.recipe);
            Art.reaction(c, true, "You're a natural!");
            Screen.page("Tutorial complete", "You're ready. Open the shop from the main menu!");
        }

        private void recipeBook(int upToDay) {
            List<String> rows = new ArrayList<>();
            for (Drink d : Drink.values()) {
                String left = Screen.pad(d.label, 18) + "$" + d.price + "  ";
                rows.add(Screen.pad(C.paint(C.PINK, left), 22)
                    + (d.unlockDay <= upToDay ? d.recipeText() : C.paint(C.DIM, "unlocks on day " + d.unlockDay)));
            }
            int w = 0;
            for (String r : rows) w = Math.max(w, Screen.strip(r).length());
            for (int i = 0; i < rows.size(); i++) rows.set(i, Screen.pad(rows.get(i), w));
            Screen.draw("RECIPE BOOK", rows);
            Screen.pause();
        }

        private void leaderboard() {
            List<String> rows = new ArrayList<>();
            List<Profile> all = saves.ranking();
            for (int i = 0; i < Math.min(10, all.size()); i++) {
                Profile p = all.get(i);
                rows.add(C.paint(i == 0 ? C.YELLOW : C.WHITE,
                    String.format("%2d. %-12s %6d pts", i + 1, p.name, p.bestScore)));
            }
            if (rows.isEmpty()) rows.add("No baristas yet. Be the first!");
            Screen.draw("LEADERBOARD", rows);
            Screen.pause();
        }

        private void achievements() {
            List<String> rows = new ArrayList<>();
            for (Achievement a : Achievement.values()) {
                boolean has = player != null && player.achievements.contains(a);
                String row = String.format("%s %-16s %-36s", has ? "[*]" : "[ ]", a.label, a.text);
                rows.add(C.paint(has ? C.GREEN : C.DIM, row));
            }
            if (player != null) rows.add("Drinks served all-time: " + player.served + "   Runs: " + player.games);
            Screen.draw("ACHIEVEMENTS", rows);
            Screen.pause();
        }

        private void settings() {
            int n = Screen.choose("SETTINGS", Screen.block(C.WHITE,
                "[1] Animation: normal", "[2] Animation: fast", "[3] Animation: off",
                "[4] Toggle color", "[5] Back"), 1, 5);
            if (n == 1) Screen.speed = 100;
            if (n == 2) Screen.speed = 40;
            if (n == 3) Screen.speed = 0;
            if (n == 4) Screen.color = !Screen.color;
        }

        // ---------- the week ----------

        private void play() {
            if (player == null) login();
            if (player == null) return;
            upgrades.clear();
            money = 0; score = 0; streak = 0; reputation = 3; quit = false;
            story = new Story();

            Art.openingStory(player.name);

            for (day = 1; day <= DAYS && !quit && reputation > 0; day++) {
                int[] effect = story.chapter(day);
                money = Math.max(0, money + effect[0]);
                reputation = Math.max(1, Math.min(5, reputation + effect[1]));
                runDay();
                if (quit || reputation == 0) break;
                if (day == 4) Art.midWeek(money);
                if (day < DAYS) shop();
            }
            finish();
        }

        private void runDay() {
            Event event = day == 1 ? Event.SUNNY
                : day == DAYS ? Event.CRITIC
                : Event.values()[random.nextInt(Event.values().length)];
            made = missed = earned = dayScore = 0;
            shield = upgrades.contains(Upgrade.PLUSH);
            Art.sunrise(day, event);

            int count = 4 + day / 3;
            if (event == Event.RUSH) count += 2;
            if (event == Event.RAINY) count -= 1;
            int criticAt = event == Event.CRITIC ? random.nextInt(count) : -1;

            for (int i = 0; i < count && !quit && reputation > 0; i++) {
                serve(newCustomer(event, i == criticAt), event, i + 1, count);
            }
            if (quit) return;
            if (missed == 0 && made > 0) unlock(Achievement.PERFECT);
            saves.save(player);
            Art.nightClose(day, earned, money);
            Screen.page("Day " + day + " closed",
                C.paint(C.GREEN, "Correct drinks : " + made),
                C.paint(C.RED, "Mistakes       : " + missed),
                "Money today    : $" + earned,
                "Points today   : " + dayScore,
                "", "Wallet: $" + money + " / rent $" + RENT,
                "Reputation: " + hearts());
        }

        private Customer newCustomer(Event event, boolean critic) {
            Type type = Type.REGULAR;
            if (critic) type = Type.CRITIC;
            else if (day > 1) type = Type.values()[random.nextInt(Type.CRITIC.ordinal())];
            List<Drink> menu = new ArrayList<>();
            for (Drink d : Drink.values()) if (d.unlockDay <= day) menu.add(d);
            Customer c = new Customer(NAMES[random.nextInt(NAMES.length)], type,
                                      menu.get(random.nextInt(menu.size())));
            if (day >= 3) {
                c.sugar = random.nextInt(5) * 25;
                c.ice = event == Event.HEATWAVE ? 'f' : "nlf".charAt(random.nextInt(3));
            }
            return c;
        }

        private String hearts() {
            return C.paint(C.RED, Screen.rep("<3 ", reputation)) + C.paint(C.DIM, Screen.rep("-- ", 5 - reputation));
        }

        private List<String> orderScreen(Customer c, boolean showRecipe) {
            List<String> f = new ArrayList<>(Art.person(c, false));
            f.add(C.paint(c.type.color, c.name + " the " + c.type.label) + ": \"" + c.type.hello + "\"");
            f.add("");
            f.add(C.paint(C.BOLD + C.PINK, "ORDER: " + c.drink.label));
            if (c.sugar >= 0) f.add("Sugar " + c.sugar + "%  |  Ice: " + iceName(c.ice));
            f.add(showRecipe ? C.paint(C.GREEN, "Recipe: " + c.drink.recipeText())
                             : C.paint(C.DIM, "Recipe hidden - type r to peek"));
            f.add("");
            f.add(C.paint(C.BROWN, "---------------------- INGREDIENT SHELF ----------------------"));
            Ingredient[] all = Ingredient.values();
            for (int i = 0; i < all.length; i += 4) {
                String row = "";
                for (int j = i; j < i + 4; j++) {
                    row += j < all.length
                        ? Screen.pad(C.paint(all[j].color, String.format("[%2d] %s", j + 1, all[j].label)), 19)
                        : Screen.rep(" ", 19);
                }
                f.add(row);
            }
            return f;
        }

        private static String iceName(char ice) {
            return ice == 'n' ? "none (n)" : ice == 'l' ? "less (l)" : "full (f)";
        }

        /** Returns null if anything typed is not a real ingredient. */
        private static Set<Ingredient> parse(String input) {
            Set<Ingredient> out = EnumSet.noneOf(Ingredient.class);
            String in = input.toLowerCase().trim();
            String[] parts = in.matches("[0-9 ,]+") ? in.split("[ ,]+") : in.split("\\s*,\\s*");
            for (String p : parts) {
                if (p.isEmpty()) continue;
                Ingredient found = null;
                for (Ingredient g : Ingredient.values()) {
                    if (p.equals("" + (g.ordinal() + 1)) || p.equals(g.label.toLowerCase())) found = g;
                }
                if (p.equals("boba") || p.equals("pearls")) found = Ingredient.TAPIOCA;
                if (found == null) return null;
                out.add(found);
            }
            return out.isEmpty() ? null : out;
        }

        private void serve(Customer c, Event event, int number, int total) {
            Art.walkIn(c);
            boolean peek = day <= 2 || upgrades.contains(Upgrade.POSTER);
            String warning = "";
            long start = System.currentTimeMillis();
            Set<Ingredient> got;
            while (true) {
                List<String> f = orderScreen(c, peek);
                if (!warning.isEmpty()) f.add(C.paint(C.RED, warning));
                Screen.draw("Day " + day + " | Guest " + number + "/" + total + " | $" + money
                    + " | Streak x" + streak, f);
                String in = Screen.ask("Ingredients");
                if (in.equalsIgnoreCase("q")) { quit = true; return; }
                if (in.equalsIgnoreCase("r")) { recipeBook(day); continue; }
                got = parse(in);
                if (got != null) break;
                warning = "I don't know that ingredient. Try numbers, like 1 3 10";
            }

            boolean optionsOk = true;
            if (c.sugar >= 0) {
                System.out.println(" Wanted: sugar " + c.sugar + "%, ice " + c.ice);
                String[] o = Screen.ask("Sugar and ice (example: 50 l)").toLowerCase().split("[ ,%]+");
                optionsOk = o.length == 2 && o[0].equals("" + c.sugar) && o[1].equals("" + c.ice);
            }
            double seconds = (System.currentTimeMillis() - start) / 1000.0;

            Art.brew(new ArrayList<>(got));
            boolean ingredientsOk = got.equals(EnumSet.copyOf(c.drink.recipe));
            if (ingredientsOk && optionsOk) success(c, event, seconds);
            else failure(c, ingredientsOk);
        }

        private void success(Customer c, Event event, double seconds) {
            int patience = c.type.patience + (upgrades.contains(Upgrade.SEALER) ? 8 : 0);
            boolean inTime = seconds <= patience;
            streak++;
            made++;
            player.served++;

            int price = c.drink.price + (event == Event.FESTIVAL ? 1 : 0);
            int tip = 0;
            if (inTime) {
                tip = c.type.tip + (upgrades.contains(Upgrade.TIPJAR) ? 1 : 0) + (event == Event.RAINY ? 1 : 0);
            }
            int speedBonus = (int) Math.max(0, 60 * (1 - seconds / patience));
            int streakBonus = Math.min(50, (streak - 1) * 10);
            int points = (int) ((100 + speedBonus + streakBonus) * c.type.scoreBoost);
            money += price + tip;
            earned += price + tip;
            score += points;
            dayScore += points;
            if (c.type == Type.CRITIC) reputation = Math.min(5, reputation + 1);

            Art.reaction(c, true, inTime ? c.type.happy : "Tasty, but SO slow...");
            if (streak == 3 || streak == 5 || streak == 8 || streak % 12 == 0) Art.combo(streak);
            unlock(Achievement.FIRST);
            if (streak >= 5) unlock(Achievement.STREAK5);
            if (streak >= 12) unlock(Achievement.STREAK12);
            if (seconds < 6) unlock(Achievement.SPEED);
            if (c.type == Type.CRITIC) unlock(Achievement.CRITIC);
            Screen.page("RECEIPT",
                Screen.pad(c.drink.label, 22) + "$" + price,
                Screen.pad("Tip", 22) + "$" + tip,
                C.paint(C.GREEN, Screen.pad("Total", 22) + "$" + (price + tip)),
                "",
                String.format("Time %.1fs of %ds patience", seconds, patience),
                "Speed +" + speedBonus + "   Streak +" + streakBonus,
                C.paint(C.YELLOW, "+" + points + " POINTS"));
        }

        private void failure(Customer c, boolean ingredientsOk) {
            missed++;
            if (shield) shield = false;
            else streak = 0;
            reputation = Math.max(0, reputation - (c.type == Type.CRITIC ? 2 : 1));
            Art.reaction(c, false, c.type.angry);
            Screen.page("What went wrong",
                ingredientsOk ? "Ingredients were right, but sugar or ice was wrong."
                              : "Wrong ingredients.",
                "", "Recipe: " + c.drink.recipeText(),
                c.sugar >= 0 ? "Wanted: sugar " + c.sugar + "%, ice " + iceName(c.ice) : "",
                "", "Reputation: " + hearts());
        }

        private void shop() {
            while (true) {
                List<String> rows = new ArrayList<>();
                Upgrade[] all = Upgrade.values();
                rows.add(C.paint(C.GREEN, "Wallet: $" + money) + "   (rent due: $" + RENT + ")");
                rows.add("");
                for (int i = 0; i < all.length; i++) {
                    String tag = upgrades.contains(all[i]) ? "SOLD" : "$" + all[i].cost;
                    rows.add(String.format("[%d] %-18s %-5s %-46s", i + 1, all[i].label, tag, all[i].text));
                }
                rows.add("");
                rows.add("[0] Close up and go home");
                int n = Screen.choose("SUPPLY SHOP", rows, 0, all.length);
                if (n == 0) return;
                Upgrade u = all[n - 1];
                if (upgrades.contains(u)) Screen.page("Shop", "You already own that.");
                else if (money < u.cost) Screen.page("Shop", "Not enough money yet.");
                else {
                    money -= u.cost;
                    upgrades.add(u);
                    unlock(Achievement.SHOPPER);
                }
            }
        }

        private void unlock(Achievement a) {
            if (!player.achievements.add(a)) return;
            Art.trophy(a.label);
            Screen.page("ACHIEVEMENT UNLOCKED", C.paint(C.YELLOW, a.label), a.text);
        }

        private void finish() {
            Story.End end = quit ? null : story.judge(reputation, money);
            if (end != null && end.keepsShop()) unlock(Achievement.RENT);
            if (score >= 6000) unlock(Achievement.TYCOON);
            player.games++;
            boolean record = score > player.bestScore;
            if (record) player.bestScore = score;
            saves.save(player);

            if (end != null) {
                if (end != Story.End.CLOSED) Art.rentDay(money);
                Story.cutscene(end);
            }
            Screen.page(end == null ? "Shift ended early" : end.title,
                end == null ? "You flip the sign to CLOSED." : "Ending " + (end.ordinal() + 1) + " of 8",
                "", "Final score: " + score + (record ? C.paint(C.PINK, "   NEW BEST!") : ""),
                "Wallet: $" + money);
        }
    }
}
