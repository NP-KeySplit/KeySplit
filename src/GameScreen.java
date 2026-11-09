import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionListener;

final class GameScreen extends JPanel {
    private static final Color NAVY = new Color(16, 37, 71);
    private static final Color TEXT = new Color(233, 242, 255);
    private static final Color MUTED = new Color(179, 202, 231);

    // #은 벽, S는 시작 위치, G는 도착점이다.
    private static final String[] MAP = {
            "###############",
            "#S....#.......#",
            "#.###.#.#####.#",
            "#...#...#...#.#",
            "###.#####.#.#.#",
            "#.........#..G#",
            "###############"
    };

    private final JLabel keys = new JLabel();
    private final JLabel status = new JLabel();

    GameScreen(Image mascot, ActionListener leaveListener) {
        setLayout(new BorderLayout(0, 10));
        setPreferredSize(new Dimension(715, 390));
        setBorder(new EmptyBorder(14, 20, 14, 20));
        setBackground(NAVY);
        setFocusable(true);

        JLabel title = new JLabel("KEYSPLIT  /  01");
        title.setForeground(TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        keys.setForeground(TEXT);
        keys.setFont(keys.getFont().deriveFont(Font.BOLD, 15f));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(title, BorderLayout.WEST);
        header.add(keys, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(new GameMap(mascot), BorderLayout.CENTER);

        JButton leave = new JButton("나가기");
        leave.setFocusable(false);
        leave.addActionListener(leaveListener);
        status.setForeground(MUTED);

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        footer.add(leave, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    void start(String assignedKeys) {
        keys.setText("내 담당 키   " + assignedKeys.replace(",", "  "));
        setStatus("담당 키를 누르면 입력 상태가 여기에 표시됩니다.");
    }

    void setStatus(String message) {
        status.setText(message);
    }

    private static final class GameMap extends JPanel {
        private static final Color FLOOR = new Color(25, 52, 88);
        private static final Color GRID = new Color(32, 62, 100);
        private static final Color WALL = new Color(55, 88, 131);
        private static final Color GOAL = new Color(47, 132, 106);

        private final Image mascot;

        GameMap(Image mascot) {
            this.mascot = mascot;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int columns = MAP[0].length();
            int tile = Math.min(getWidth() / columns, getHeight() / MAP.length);
            int left = (getWidth() - columns * tile) / 2;
            int top = (getHeight() - MAP.length * tile) / 2;

            for (int row = 0; row < MAP.length; row++) {
                for (int column = 0; column < columns; column++) {
                    drawTile(g, MAP[row].charAt(column),
                            left + column * tile, top + row * tile, tile);
                }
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

            if (cell == 'S') {
                g.drawImage(mascot, x + 3, y + 4, size - 6, size - 8, this);
            } else if (cell == 'G') {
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
