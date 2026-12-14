import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;
import java.util.List;


final class GameScreen extends JPanel {
    private static final Color NAVY = new Color(16, 37, 71);
    private static final Color TEXT = new Color(233, 242, 255);

    private final JPanel assignedKeyCaps = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    private final JLabel title = new JLabel();
    private final JLabel deaths = new JLabel("0");
    private final JLabel keyCount = new JLabel();
    private final Image keyImage = new ImageIcon(
            GameScreen.class.getResource("/images/game/key.png")).getImage();
    private final JLabel elapsed = new JLabel(formatElapsed(0));
    private final JLabel status = new JLabel();
    private final MapPanel mapPanel;
    // 화면 표시용 시간이며 최종 클리어 기록은 서버에서 계산함
    private final Timer elapsedTimer = new Timer(100, new ActionListener() {
    @Override
        public void actionPerformed(ActionEvent e) {
            long elapsedMillis = (System.nanoTime() - displayStartNanos) / 1_000_000;
            elapsed.setText(formatElapsed(elapsedMillis));
        }
    });
    private long displayStartNanos;
    private final Image gameBackground;

    private Image crashImage;
    private double crashX = -1;
    private double crashY = -1;
    private boolean showCrash = false;
    private javax.swing.Timer crashTimer;

    private Image obstacleImage;




    private JPanel createStatBox(JLabel value, String imageName, int width) {
        value.setForeground(TEXT);
        value.setFont(new Font(Font.MONOSPACED, Font.BOLD, 17));
        value.setHorizontalAlignment(SwingConstants.CENTER);
        ImageIcon source = new ImageIcon(GameScreen.class.getResource("/images/game/" + imageName));
        double scale = 32.0 / Math.max(source.getIconWidth(), source.getIconHeight());
        value.setIcon(new ImageIcon(source.getImage().getScaledInstance(
                Math.max(1, (int) Math.round(source.getIconWidth() * scale)),
                Math.max(1, (int) Math.round(source.getIconHeight() * scale)), Image.SCALE_SMOOTH)));
        value.setIconTextGap(8);
        JPanel box = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D graphics = (Graphics2D) g.create();
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics.setColor(new Color(16, 37, 71, 225));
                graphics.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                graphics.setColor(new Color(221, 174, 86));
                graphics.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                graphics.dispose();
            }
        };
        box.setOpaque(false);
        box.setBorder(new EmptyBorder(5, 8, 5, 8));
        box.setPreferredSize(new Dimension(width, 46));
        box.add(value, BorderLayout.CENTER);
        return box;
    }

    private JPanel createParchmentPanel() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D graphics = (Graphics2D) g.create();
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                graphics.setColor(new Color(104, 61, 25));
                graphics.fillRoundRect(0, 3, getWidth() - 1, getHeight() - 4, 12, 12);
                graphics.setPaint(new GradientPaint(0, 0, new Color(255, 246, 218),
                        0, getHeight(), new Color(238, 205, 147)));
                graphics.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 5, 12, 12);
                graphics.setColor(new Color(206, 158, 73));
                graphics.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 5, 12, 12);
                graphics.dispose();
            }
        };
        panel.setOpaque(false);
        return panel;
    }

    private void updateAssignedKeys(String assignedKeys) {
        assignedKeyCaps.removeAll();
        for (String key : assignedKeys.split(",")) {
            if (key.trim().isEmpty()) continue;
            JPanel cap = createParchmentPanel();
            cap.setLayout(new BorderLayout());
            cap.setPreferredSize(new Dimension(42, 46));
            cap.setBorder(new EmptyBorder(0, 0, 4, 0));
            JLabel label = new JLabel(key.trim().toUpperCase(Locale.ROOT), SwingConstants.CENTER);
            label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 21));
            label.setForeground(new Color(102, 58, 24));
            cap.add(label, BorderLayout.CENTER);
            assignedKeyCaps.add(cap);
        }
        assignedKeyCaps.revalidate();
        assignedKeyCaps.repaint();
    }

    GameScreen(Image mascot) {
        setLayout(new BorderLayout(0, 10));
        Dimension gameSize = new Dimension(1440, 810);
        if (!GraphicsEnvironment.isHeadless()) {
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            double scale = Math.min(1.0, Math.min(
                    (screen.width - 24) / (double) gameSize.width,
                    (screen.height - 48) / (double) gameSize.height));
            gameSize.setSize(gameSize.width * scale, gameSize.height * scale);
        }
        setPreferredSize(gameSize);
        setBorder(new EmptyBorder(14, 20, 14, 20));
        setBackground(NAVY);
        var background = GameScreen.class.getResource("/images/game/background.png");
        gameBackground = background == null ? null : new ImageIcon(background).getImage();
        setFocusable(true);

        setStage(1);
        title.setForeground(new Color(102, 58, 24));
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        JPanel stageBadge = createParchmentPanel();
        stageBadge.setLayout(new BorderLayout());
        stageBadge.setBorder(new EmptyBorder(8, 16, 8, 16));
        stageBadge.add(title, BorderLayout.CENTER);
        header.add(stageBadge, BorderLayout.WEST);
        JPanel stats = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        stats.setOpaque(false);
        stats.add(createStatBox(elapsed, "clock.png", 154));
        stats.add(createStatBox(deaths, "skull.png", 104));
        stats.add(createStatBox(keyCount, "key.png", 114));
        header.add(stats, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        controls.setOpaque(false);
        JLabel controlsTitle = new JLabel("\uB0B4 \uC870\uC791 \uD0A4");
        controlsTitle.setForeground(new Color(255, 232, 185));
        controlsTitle.setFont(controlsTitle.getFont().deriveFont(Font.BOLD, 15f));
        assignedKeyCaps.setOpaque(false);
        controls.add(controlsTitle);
        controls.add(assignedKeyCaps);
        header.add(controls, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        mapPanel = new MapPanel(mascot);
        updateKeyCount();
        add(mapPanel, BorderLayout.CENTER);

        crashImage = new ImageIcon(GameScreen.class.getResource("/images/crash/crash.png")).getImage();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (gameBackground != null) {
            g.drawImage(gameBackground, 0, 0, getWidth(), getHeight(), this);
        }
    }

    void start(String assignedKeys) {
        setStage(1);
        setDeathCount(0);
        elapsed.setText(formatElapsed(0));
        displayStartNanos = System.nanoTime();
        elapsedTimer.restart();
        updateAssignedKeys(assignedKeys);
        mapPanel.setDirection('D');
        setPosition(GameMap.START_COLUMN, GameMap.START_ROW);
        setStatus("담당 키를 눌러 캐릭터를 한 칸씩 이동하세요.");
    }

    void setStage(int stage) {
        title.setText("STAGE " + stage);
        if (mapPanel != null) {
            mapPanel.setStage(stage);
            updateKeyCount();
        }
    }

    void collectKey(int column, int row) {
        if (mapPanel.remainingKeys.remove(new Point(column, row))) {
            updateKeyCount();
            mapPanel.repaint();
        }
    }

    private void updateKeyCount() {
        int total = mapPanel.totalKeys;
        int collected = total - mapPanel.remainingKeys.size();
        keyCount.setText(collected + " / " + total);
        keyCount.setForeground(collected == total ? new Color(255, 214, 122) : TEXT);
    }

    void setObstacle(int index, double dx, double dy) {
        mapPanel.setObstacle(index, dx, dy);
    }

    // 서버가 보낸 플레이 시간으로 화면을 맞춘 뒤 재개 시점부터 다시 증가시킴
    void setPaused(boolean paused, long elapsedMillis) {
        elapsedTimer.stop();
        elapsed.setText(formatElapsed(elapsedMillis));
        displayStartNanos = System.nanoTime() - elapsedMillis * 1_000_000;
        if (paused) {
            if (crashTimer != null) crashTimer.stop();
        } else {
            elapsedTimer.start();
            if (showCrash && crashTimer != null) crashTimer.restart();
        }
    }

    void stopTimer() {
        elapsedTimer.stop();
    }

    void setDeathCount(int deathCount) {
        deaths.setText(Integer.toString(deathCount));
    }

    void setPosition(double column, double row) {
        mapPanel.column = column;
        mapPanel.row = row;
        mapPanel.repaint();
    }

    void setStatus(String message) {
        status.setText(message);
    }

    // 사망 시 열쇠 표시를 초기화하고 충돌 위치에 300ms 동안 효과 표시함
    public void showCrash(double x, double y) {
        mapPanel.remainingKeys = GameMap.createKeys(mapPanel.currentStage);
        updateKeyCount();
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

        private static final double CAMERA_ZOOM = 2; // 화면 확대 배율

        private int currentStage = 1;
        private Image mapImage = loadMapImage(1);
        private List<Obstacle> obstacles = GameMap.createObstacles(1);
        private List<Point> remainingKeys = GameMap.createKeys(1);
        private int totalKeys = remainingKeys.size();

        private final Image mascotUp;
        private final Image mascotDown;
        private final Image mascotLeft;
        private final Image mascotRight;
        private Image currentMascot;

        private Image loadMapImage(int stage) {
            var resource = GameScreen.class.getResource("/images/map/stage" + stage + ".png");
            if (resource == null) {
                return null;
            }

            ImageIcon icon = new ImageIcon(resource);
            return icon.getIconWidth() > 0 ? icon.getImage() : null;
        }
        void setStage(int stage) {
            this.currentStage = stage;
            this.mapImage = loadMapImage(stage);
            this.obstacles = GameMap.createObstacles(stage);
            this.remainingKeys = GameMap.createKeys(stage);
            this.totalKeys = remainingKeys.size();
            repaint();
        }

        void setObstacle(int index, double dx, double dy) {
            if (index >= 0 && index < obstacles.size()) {
                Obstacle obs = obstacles.get(index);
                obs.dx = dx;
                obs.dy = dy;
                repaint();
            }
        }
        private double column = GameMap.START_COLUMN;
        private double row = GameMap.START_ROW;

        MapPanel(Image mascot) {
            this.mascotUp = new ImageIcon(GameScreen.class.getResource("/images/mascot/fox_up.png")).getImage();
            this.mascotDown = new ImageIcon(GameScreen.class.getResource("/images/mascot/fox_down.png")).getImage();
            this.mascotLeft = new ImageIcon(GameScreen.class.getResource("/images/mascot/fox_left.png")).getImage();
            this.mascotRight = new ImageIcon(GameScreen.class.getResource("/images/mascot/fox_right.png")).getImage();
            this.currentMascot = mascotDown;
            setOpaque(false);
            try {
                // 장애물 표시용 파이어볼 이미지 불러옴
                obstacleImage = new ImageIcon(GameScreen.class.getResource("/images/game/obstacle.png")).getImage();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        void setDirection(char dir) {
            switch (dir) {
                case 'W': currentMascot = mascotUp; break;
                case 'A': currentMascot = mascotLeft; break;
                case 'S': currentMascot = mascotDown; break;
                case 'D': currentMascot = mascotRight; break;
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            int baseTile = Math.min(getWidth() / GameMap.COLUMNS, getHeight() / GameMap.ROWS);
            if (baseTile <= 0) {
                return;
            }

            // 1. 기본 타일 크기에 확대 배율 적용
            int tile = Math.max(1, (int) Math.round(baseTile * CAMERA_ZOOM));
            int mapWidth = GameMap.COLUMNS * tile;
            int mapHeight = GameMap.ROWS * tile;

            // 2. 카메라 중심 대상 (충돌 이펙트 중이면 충돌 위치, 평소엔 캐릭터 위치)
            double focusX = (showCrash && crashX >= 0) ? crashX : column;
            double focusY = (showCrash && crashY >= 0) ? crashY : row;

            // 3. 캐릭터가 화면 중앙에 오도록 계산 + 맵 바깥 빈 여백 방지
            int left;
            if (mapWidth > getWidth()) {
                left = (getWidth() / 2) - (int) Math.round((focusX + 0.5) * tile);
                left = Math.max(getWidth() - mapWidth, Math.min(0, left));
            } else {
                left = (getWidth() - mapWidth) / 2;
            }

            int top;
            if (mapHeight > getHeight()) {
                top = (getHeight() / 2) - (int) Math.round((focusY + 0.5) * tile);
                top = Math.max(getHeight() - mapHeight, Math.min(0, top));
            } else {
                top = (getHeight() - mapHeight) / 2;
            }

            if (mapImage != null) {
                g.drawImage(mapImage, left, top, mapWidth, mapHeight, this);
            } else {
                for (int r = 0; r < GameMap.ROWS; r++) {
                    for (int c = 0; c < GameMap.COLUMNS; c++) {
                        drawTile(g, GameMap.tileAt(currentStage, c, r), left + c * tile, top + r * tile, tile);
                    }
                }
            }

            int keySize = Math.max(1, (int) Math.round(tile * 0.9));
            int keyOffset = (tile - keySize) / 2;
            for (Point key : remainingKeys) {
                g.drawImage(keyImage, left + key.x * tile + keyOffset,
                        top + key.y * tile + keyOffset, keySize, keySize, this);
            }

            int ballSize = (int) Math.round(tile * 0.5);
            int offset = (tile - ballSize) / 2;

            for (Obstacle obs : obstacles) {
                for (int i = 0; i < obs.getPointCount(); i++) {
                    int bx = left + (int) Math.round(obs.getPointX(i) * tile) + offset;
                    int by = top + (int) Math.round(obs.getPointY(i) * tile) + offset;
                    // 장애물 위치에 파이어볼 이미지 표시함
                    g.drawImage(obstacleImage, bx, by, ballSize, ballSize, this);
                }
            }

            if (!showCrash) {
                int imageWidth = currentMascot.getWidth(this);
                int imageHeight = currentMascot.getHeight(this);

                if (imageWidth > 0 && imageHeight > 0) {
                    double hitboxSize = tile * (1.0 - 2.0 * GameMap.MARGIN);
                    double scale = Math.min(hitboxSize / imageWidth,
                            hitboxSize * 2.0 / imageHeight);
                    int width = (int) (imageWidth * scale);
                    int height = (int) (imageHeight * scale);

                    int x = left + (int) Math.round((column + 0.5) * tile - width / 2.0);
                    int y = top + (int) Math.round(
                            (row + 1.0 - GameMap.MARGIN - 0.5) * tile) - height;

                    g.drawImage(currentMascot, x, y, width, height, this);
                }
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


    void setDirection(char dir) {
        mapPanel.setDirection(dir);
        mapPanel.repaint();
    }


}
