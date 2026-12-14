import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

final class ResultDialog extends JDialog {
    private static final Color WOOD = new Color(79, 43, 24);
    private static final Color GOLD = new Color(193, 144, 62);
    private static final Color CREAM = new Color(250, 238, 208);
    private static final Color TEAL = new Color(32, 103, 101);

    ResultDialog(JFrame owner, int deaths, long millis, int rank) {
        super(owner, "게임 클리어!", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(WOOD);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(GOLD);
                g.drawRect(5, 5, getWidth() - 11, getHeight() - 11);
                g.setColor(CREAM);
                g.fillRect(14, 14, getWidth() - 28, getHeight() - 28);
                for (int x : new int[]{3, getWidth() - 23}) {
                    for (int y : new int[]{3, getHeight() - 23}) {
                        g.setColor(GOLD);
                        g.fillRect(x, y, 20, 20);
                        g.setColor(WOOD);
                        g.fillRect(x + 5, y + 5, 10, 10);
                    }
                }
            }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(28, 32, 26, 32));
        JLabel mascot = new JLabel(new ImageIcon(ResultDialog.class.getResource("/images/mascot/fox_down.png")));
        mascot.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(mascot);
        panel.add(Box.createVerticalStrut(12));
        JLabel title = label("게임 클리어!", 28, WOOD);
        if (ResultDialog.class.getResource("/images/game/clear_title.png") != null) {
            title.setText("");
            title.setIcon(GameMenuDialog.loadButtonIcon("clear_title.png"));
        }
        title.getAccessibleContext().setAccessibleName("게임 클리어!");
        panel.add(title);
        panel.add(Box.createVerticalStrut(24));
        panel.add(stat("clock.png", GameScreen.formatElapsed(millis), "클리어 시간"));
        panel.add(Box.createVerticalStrut(10));
        panel.add(stat("skull.png", deaths + "회", "데스 수"));
        panel.add(Box.createVerticalStrut(20));
        panel.add(label(rank > 0 ? "이번 기록 " + rank + "위" : "랭킹 저장 실패", 19, TEAL));
        panel.add(Box.createVerticalStrut(22));
        JButton back = new JButton(GameMenuDialog.loadButtonIcon("back_to_lobby.png"));
        back.setAlignmentX(Component.CENTER_ALIGNMENT);
        back.setBorderPainted(false);
        back.setContentAreaFilled(false);
        back.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        back.getAccessibleContext().setAccessibleName("로비로 돌아가기");
        back.addActionListener(e -> dispose());
        panel.add(back);
        getRootPane().setDefaultButton(back);
        setContentPane(panel);
        pack();
    }

    private JPanel stat(String imageName, String text, String tooltip) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD), new EmptyBorder(8, 14, 8, 14)));
        panel.setMaximumSize(new Dimension(326, 58));
        JLabel value = label(text, 23, WOOD);
        ImageIcon source = new ImageIcon(ResultDialog.class.getResource("/images/game/" + imageName));
        double scale = 34.0 / Math.max(source.getIconWidth(), source.getIconHeight());
        value.setIcon(new ImageIcon(source.getImage().getScaledInstance(
                (int) Math.round(source.getIconWidth() * scale),
                (int) Math.round(source.getIconHeight() * scale), Image.SCALE_SMOOTH)));
        value.setIconTextGap(12);
        value.setToolTipText(tooltip);
        value.getAccessibleContext().setAccessibleName(tooltip + " " + text);
        panel.add(value);
        return panel;
    }

    private JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("Malgun Gothic", Font.BOLD, size));
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }
}
