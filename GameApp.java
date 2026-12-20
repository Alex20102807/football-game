
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class GameApp extends JFrame {

    public GameApp() {
        setTitle("Football Slice");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        add(new FieldPanel());
        pack();
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameApp().setVisible(true));
    }

    enum Screen { PICK, PLAY, WIN, LOSE }

    static class Hero {
        String name;
        boolean gold;
        double x, y, spd;
        int r = 16, hp, maxHp, dmg, coins;

        Hero(String name, boolean gold, int maxHp, int dmg, double spd) {
            this.name = name;
            this.gold = gold;
            this.maxHp = maxHp;
            this.hp = maxHp;
            this.dmg = dmg;
            this.spd = spd;
        }
    }

    static class Ball {
        double x, y, vx, vy;
        int r = 9, dmg, bounces, cd;
        boolean gold;

        Ball(double x, double y, double vx, double vy, int dmg, int bounces, boolean gold) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.dmg = dmg; this.bounces = bounces; this.gold = gold;
        }
    }

    static class Bot {
        double x, y, spd, kx, ky;
        int r = 18, hp, maxHp, dmg;

        Bot(double x, double y, int hp, int dmg, double spd) {
            this.x = x; this.y = y; this.hp = hp; this.maxHp = hp; this.dmg = dmg; this.spd = spd;
        }
    }

    static class FieldPanel extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener {
        static final int W = 960, H = 560, L = 50, R = W - 50, T = 70, B = H - 50;

        private final Timer timer = new Timer(16, this);
        private final Random rng = new Random();
        private final ArrayList<Ball> balls = new ArrayList<>();
        private final ArrayList<Bot> bots = new ArrayList<>();
        private final boolean[] keys = new boolean[256];

        private Screen screen = Screen.PICK;
        private Hero hero;
        private boolean charging;
        private long chargeStart;
        private int mx = W / 2, my = H / 2, hitCd;

        FieldPanel() {
            setPreferredSize(new Dimension(W, H));
            setBackground(new Color(24, 34, 28));
            setFocusable(true);
            addKeyListener(this);
            addMouseListener(this);
            addMouseMotionListener(this);
            timer.start();
        }

        private void start(int pick) {
            balls.clear();
            bots.clear();
            hitCd = 0;
            if (pick == 1) hero = new Hero("Messi", false, 100, 26, 4.4);
            else if (pick == 2) hero = new Hero("Ronaldo", true, 125, 34, 3.9);
            else hero = new Hero("Mbappe", false, 95, 24, 4.9);

            hero.x = L + 140;
            hero.y = (T + B) / 2.0;

            for (int i = 0; i < 4; i++) {
                double x = R - 120 - rng.nextInt(220);
                double y = T + 60 + rng.nextInt(B - T - 120);
                bots.add(new Bot(x, y, 70, 12, 1.55 + i * 0.15));
            }
            screen = Screen.PLAY;
        }

        private double chargeRatio() {
            if (!charging) return 0;
            return Math.min(1.0, (System.currentTimeMillis() - chargeStart) / 900.0);
        }

        private void fire() {
            double p = chargeRatio();
            double ang = Math.atan2(my - hero.y, mx - hero.x);
            double spd = 8.5 + p * 10.5;
            int dmg = (int) Math.round(hero.dmg * (0.7 + p * 1.1));
            int bounces = 2 + (int) Math.round(p * 2);
            balls.add(new Ball(
                    hero.x + Math.cos(ang) * (hero.r + 10),
                    hero.y + Math.sin(ang) * (hero.r + 10),
                    Math.cos(ang) * spd, Math.sin(ang) * spd,
                    dmg, bounces, hero.gold
            ));
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            if (screen == Screen.PLAY) {
                moveHero();
                moveBalls();
                moveBots();
                if (bots.isEmpty()) screen = Screen.WIN;
            }
            repaint();
        }

        private void moveHero() {
            double dx = 0, dy = 0;
            if (keys[KeyEvent.VK_W] || keys[KeyEvent.VK_UP]) dy -= 1;
            if (keys[KeyEvent.VK_S] || keys[KeyEvent.VK_DOWN]) dy += 1;
            if (keys[KeyEvent.VK_A] || keys[KeyEvent.VK_LEFT]) dx -= 1;
            if (keys[KeyEvent.VK_D] || keys[KeyEvent.VK_RIGHT]) dx += 1;
            if (dx != 0 && dy != 0) { dx *= 0.7071; dy *= 0.7071; }

            hero.x = clamp(hero.x + dx * hero.spd, L + hero.r, R - hero.r);
            hero.y = clamp(hero.y + dy * hero.spd, T + hero.r, B - hero.r);
            if (hitCd > 0) hitCd--;
        }

        private void moveBalls() {
            Iterator<Ball> it = balls.iterator();
            while (it.hasNext()) {
                Ball b = it.next();
                b.x += b.vx; b.y += b.vy;
                b.vx *= 0.992; b.vy *= 0.992;
                if (b.cd > 0) b.cd--;

                boolean wall = false;
                if (b.x - b.r < L) { b.x = L + b.r; b.vx = Math.abs(b.vx); wall = true; }
                else if (b.x + b.r > R) { b.x = R - b.r; b.vx = -Math.abs(b.vx); wall = true; }
                if (b.y - b.r < T) { b.y = T + b.r; b.vy = Math.abs(b.vy); wall = true; }
                else if (b.y + b.r > B) { b.y = B - b.r; b.vy = -Math.abs(b.vy); wall = true; }
                if (wall) b.bounces--;

                for (Bot bot : bots) {
                    double d = Math.hypot(b.x - bot.x, b.y - bot.y);
                    if (d < b.r + bot.r && b.cd == 0) {
                        bot.hp -= b.dmg;
                        double nx = d > 0.001 ? (bot.x - b.x) / d : 1;
                        double ny = d > 0.001 ? (bot.y - b.y) / d : 0;
                        bot.kx += nx * 7.5; bot.ky += ny * 7.5;
                        double spd = Math.hypot(b.vx, b.vy);
                        b.vx = -nx * spd * 0.85; b.vy = -ny * spd * 0.85;
                        b.bounces--; b.cd = 6;
                        break;
                    }
                }
                if (b.bounces < 0 || Math.hypot(b.vx, b.vy) < 1.2) it.remove();
            }
        }

        private void moveBots() {
            Iterator<Bot> it = bots.iterator();
            while (it.hasNext()) {
                Bot bot = it.next();
                if (bot.hp <= 0) { hero.coins += 10; it.remove(); continue; }

                double ang = Math.atan2(hero.y - bot.y, hero.x - bot.x);
                bot.x = clamp(bot.x + Math.cos(ang) * bot.spd + bot.kx, L + bot.r, R - bot.r);
                bot.y = clamp(bot.y + Math.sin(ang) * bot.spd + bot.ky, T + bot.r, B - bot.r);
                bot.kx *= 0.82; bot.ky *= 0.82;

                if (Math.hypot(hero.x - bot.x, hero.y - bot.y) < hero.r + bot.r && hitCd == 0) {
                    hero.hp = Math.max(0, hero.hp - bot.dmg);
                    hitCd = 35;
                    if (hero.hp == 0) screen = Screen.LOSE;
                }
            }
        }

        private double clamp(double v, double min, double max) {
            return Math.max(min, Math.min(max, v));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (screen == Screen.PICK) {
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("SansSerif", Font.BOLD, 28));
                g2.drawString("Pick player", 210, 150);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 20));
                g2.drawString("[1] Messi   - HP 100 | DMG 26", 250, 240);
                g2.drawString("[2] Ronaldo - HP 125 | DMG 34", 250, 290);
                g2.drawString("[3] Mbappe  - HP 95  | DMG 24", 250, 340);
                return;
            }

            g2.setColor(new Color(44, 128, 66));
            g2.fillRect(L, T, R - L, B - T);
            g2.setColor(Color.WHITE);
            g2.drawRect(L, T, R - L, B - T);
            g2.drawLine(W / 2, T, W / 2, B);

            g2.drawString(hero.name + " | HP: " + hero.hp + "/" + hero.maxHp + " | Coins: " + hero.coins, L, 36);

            for (Bot bot : bots) {
                g2.setColor(new Color(215, 65, 65));
                g2.fillOval((int) (bot.x - bot.r), (int) (bot.y - bot.r), bot.r * 2, bot.r * 2);
                g2.setColor(Color.GREEN);
                g2.fillRect((int) bot.x - 18, (int) bot.y - bot.r - 10, (int) (36.0 * Math.max(0, bot.hp) / bot.maxHp), 5);
            }

            g2.setColor(hitCd > 0 ? Color.WHITE : new Color(60, 175, 255));
            g2.fillOval((int) (hero.x - hero.r), (int) (hero.y - hero.r), hero.r * 2, hero.r * 2);
            if (charging) {
                g2.setColor(Color.YELLOW);
                g2.fillRect((int) hero.x - 24, (int) hero.y + hero.r + 8, (int) (48 * chargeRatio()), 7);
            }

            for (Ball b : balls) {
                g2.setColor(b.gold ? new Color(255, 210, 45) : Color.WHITE);
                g2.fillOval((int) (b.x - b.r), (int) (b.y - b.r), b.r * 2, b.r * 2);
            }

            if (screen == Screen.WIN || screen == Screen.LOSE) {
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("SansSerif", Font.BOLD, 42));
                g2.drawString((screen == Screen.WIN ? "WIN" : "LOSE") + "  [R]", W / 2 - 110, H / 2);
            }
        }

        @Override public void keyPressed(KeyEvent e) {
            int k = e.getKeyCode();
            if (k < keys.length) keys[k] = true;
            if (screen == Screen.PICK && (k == KeyEvent.VK_1 || k == KeyEvent.VK_2 || k == KeyEvent.VK_3)) start(k - KeyEvent.VK_0);
            else if ((screen == Screen.WIN || screen == Screen.LOSE) && k == KeyEvent.VK_R) screen = Screen.PICK;
        }
        @Override public void keyReleased(KeyEvent e) { int k = e.getKeyCode(); if (k < keys.length) keys[k] = false; }
        @Override public void keyTyped(KeyEvent e) {}
        @Override public void mousePressed(MouseEvent e) { mx = e.getX(); my = e.getY(); if (screen == Screen.PLAY && SwingUtilities.isLeftMouseButton(e)) { charging = true; chargeStart = System.currentTimeMillis(); } }
        @Override public void mouseReleased(MouseEvent e) { mx = e.getX(); my = e.getY(); if (screen == Screen.PLAY && charging && SwingUtilities.isLeftMouseButton(e)) { fire(); charging = false; } }
        @Override public void mouseMoved(MouseEvent e) { mx = e.getX(); my = e.getY(); }
        @Override public void mouseDragged(MouseEvent e) { mx = e.getX(); my = e.getY(); }
        @Override public void mouseClicked(MouseEvent e) {}
        @Override public void mouseEntered(MouseEvent e) {}
        @Override public void mouseExited(MouseEvent e) {}
    }
}
