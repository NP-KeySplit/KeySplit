import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;

final class GameScreen extends JPanel {
    private static final Color NAVY = new Color(16, 37, 71);
    private static final Color TEXT = new Color(233, 242, 255);
    private static final Color MUTED = new Color(179, 202, 231);

    private final JLabel keys = new JLabel();
    private final JLabel title = new JLabel();
    private final JLabel deaths = new JLabel("데스 0");
    private final JLabel elapsed = new JLabel("시간 " + formatElapsed(0));
    private final JLabel status = new JLabel();
    private final MapPanel mapPanel;
    private final Timer elapsedTimer = new Timer(100, new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {
            long elapsedMillis = (System.nanoTime() - displayStartNanos) / 1_000_000;
            elapsed.setText("시간 " + formatElapsed(elapsedMillis));
        }
    });
    private long displayStartNanos;

    private Image crashImage;
    private double crashX = -1;
    private double crashY = -1;
    private boolean showCrash = false;
    private javax.swing.Timer crashTimer;

    GameScreen(Image mascot, ActionListener leaveListener) {
        setLayout(new BorderLayout(0, 10));
        setPreferredSize(new Dimension(1000, 600));
        setBorder(new EmptyBorder(14, 20, 14, 20));
        setBackground(NAVY);
        setFocusable(true);

        setStage(1);
        title.setForeground(TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        keys.setForeground(TEXT);
        keys.setFont(keys.getFont().deriveFont(Font.BOLD, 15f));

        JPanel header = new JPanel(new GridLayout(1, 3));
        header.setOpaque(false);
        header.add(title);
        deaths.setForeground(TEXT);
        deaths.setFont(keys.getFont());
        deaths.setHorizontalAlignment(SwingConstants.CENTER);
        elapsed.setForeground(TEXT);
        elapsed.setFont(keys.getFont());
        elapsed.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel stats = new JPanel(new GridLayout(1, 2));
        stats.setOpaque(false);
        stats.add(elapsed);
        stats.add(deaths);
        header.add(stats);
        keys.setHorizontalAlignment(SwingConstants.RIGHT);
        header.add(keys);
        add(header, BorderLayout.NORTH);
        mapPanel = new MapPanel(mascot);
        add(mapPanel, BorderLayout.CENTER);

        JButton leave = new JButton("나가기");
        leave.setFocusable(false);
        leave.addActionListener(leaveListener);
        status.setForeground(MUTED);

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        footer.add(leave, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        crashImage = new ImageIcon(GameScreen.class.getResource("/images/crash/crash.png")).getImage();
    }

    void start(String assignedKeys) {
        setStage(1);
        setDeathCount(0);
        elapsed.setText("시간 " + formatElapsed(0));
        displayStartNanos = System.nanoTime();
        elapsedTimer.restart();
        keys.setText("내 담당 키   " + assignedKeys.replace(",", "  "));
        setPosition(GameMap.START_COLUMN, GameMap.START_ROW);
        setStatus("담당 키를 눌러 캐릭터를 한 칸씩 이동하세요.");
    }

    void setStage(int stage) {
        title.setText("KEYSPLIT  /  0" + stage);
    }

    void stopTimer() {
        elapsedTimer.stop();
    }

    void setDeathCount(int deathCount) {
        deaths.setText("데스 " + deathCount);
    }

    void setPosition(double column, double row) {
        mapPanel.column = column;
        mapPanel.row = row;
        mapPanel.repaint();
    }

    void setStatus(String message) {
        status.setText(message);
    }

    public void showCrash(double x, double y) {
        this.crashX = x;
        this.crashY = y;
        this.showCrash = true;

        if (crashTimer != null && crashTimer.isRunning()) {
            crashTimer.stop();
        }

        crashTimer = new javax.swing.Timer(300, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showCrash = false;
                repaint();
            }
        });
        crashTimer.setRepeats(false);
        crashTimer.start();
        mapPanel.repaint();
    }

    static String formatElapsed(long millis) {
        long totalSeconds = millis / 1_000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d",
                totalSeconds / 3_600, totalSeconds / 60 % 60, totalSeconds % 60);
    }

    private  final class MapPanel extends JPanel {
        private static final Color FLOOR = new Color(25, 52, 88);
        private static final Color GRID = new Color(32, 62, 100);
        private static final Color WALL = new Color(55, 88, 131);
        private static final Color GOAL = new Color(47, 132, 106);

        private final Image mascot;
        private double column = GameMap.START_COLUMN;
        private double row = GameMap.START_ROW;

        MapPanel(Image mascot) {
            this.mascot = mascot;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int tile = Math.min(getWidth() / GameMap.COLUMNS, getHeight() / GameMap.ROWS);
            int left = (getWidth() - GameMap.COLUMNS * tile) / 2;
            int top = (getHeight() - GameMap.ROWS * tile) / 2;

            for (int r = 0; r < GameMap.ROWS; r++) {
                for (int c = 0; c < GameMap.COLUMNS; c++) {
                    drawTile(g, GameMap.tileAt(c, r), left + c * tile, top + r * tile, tile);
                }
            }
            if (!showCrash) {
                g.drawImage(mascot, (int) (left + column * tile + 3), (int) (top + row * tile + 4),
                        tile - 6, tile - 8, this);
            }

            if (showCrash && crashImage != null) {
                g.drawImage(crashImage,
                        (int) (left + crashX * tile),
                        (int) (top + crashY * tile),
                        tile,
                        tile,
                        this);
            }
        }

        private void drawTile(Graphics g, char cell, int x, int y, int size) {
            g.setColor(GRID);
            g.fillRect(x, y, size, size);
            if (cell == '#') {
                g.setColor(WALL);
            } else if (cell == 'G') {
                g.setColor(GOAL);
            } else {
                g.setColor(FLOOR);
            }
            g.fillRect(x + 1, y + 1, size - 2, size - 2);

            if (cell == 'G') {
                g.setColor(TEXT);
                g.setFont(getFont().deriveFont(Font.BOLD, 12f));
                FontMetrics metrics = g.getFontMetrics();
                String label = "도착";
                g.drawString(label, x + (size - metrics.stringWidth(label)) / 2,
                        y + (size - metrics.getHeight()) / 2 + metrics.getAscent());
            }
        }
    }

}
