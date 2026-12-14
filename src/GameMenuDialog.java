import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;

// 창 구성만 담당하며 서버 요청과 게임 상태 변경은 전달받은 리스너에서 처리함
final class GameMenuDialog extends JDialog {
    private static final Color NAVY = new Color(16, 37, 71);
    private static final Color TEXT = new Color(233, 242, 255);
    private static final Color MUTED = new Color(179, 202, 231);
    private final JPanel panel = new JPanel(new BorderLayout(0, 24));
    private JButton primaryButton;

    private GameMenuDialog(JFrame owner, String title, String description, JPanel chatPanel) {
        super(owner, title, false);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setResizable(false);
        panel.setBackground(NAVY);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(142, 190, 246), 2),
                new EmptyBorder(28, 36, 28, 36)));
        JPanel message = new JPanel(new GridLayout(0, 1, 0, 12));
        message.setOpaque(false);
        message.add(label(title, 28f, TEXT));
        message.add(label(description, 16f, MUTED));
        panel.add(message, chatPanel == null ? BorderLayout.CENTER : BorderLayout.NORTH);
        if (chatPanel != null) {
            // 전달받은 패널 자체를 배치하여 기존 채팅 기록과 입력 내용을 유지함
            chatPanel.setPreferredSize(new Dimension(430, 250));
            chatPanel.setBorder(BorderFactory.createTitledBorder("채팅"));
            panel.add(chatPanel, BorderLayout.CENTER);
        }
        setContentPane(panel);
    }

    static GameMenuDialog createMenu(JFrame owner, boolean isHost,
            ActionListener closeAction, ActionListener pauseAction, ActionListener leaveAction) {
        GameMenuDialog dialog = new GameMenuDialog(owner, "게임 메뉴", "게임은 계속 진행 중입니다", null);
        KeyAdapter menuKeys = new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    closeAction.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "close"));
                }
            }
        };
        dialog.addKeyListener(menuKeys);
        JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 10));
        buttons.setOpaque(false);
        JButton back = dialog.button("돌아가기", "back.png", true, closeAction);
        back.addKeyListener(menuKeys);
        buttons.add(back);
        if (isHost) {
            JButton pause = dialog.button("일시정지", "pause.png", false, pauseAction);
            pause.addKeyListener(menuKeys);
            buttons.add(pause);
        }
        JButton leave = dialog.button("방 나가기", "leave.png", false, leaveAction);
        leave.addKeyListener(menuKeys);
        buttons.add(leave);
        dialog.panel.add(buttons, BorderLayout.SOUTH);
        // 개인 메뉴의 X와 ESC도 돌아가기 버튼과 같은 닫기 처리를 사용함
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeAction.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "close"));
            }
        });
        return dialog;
    }

    static GameMenuDialog createPause(JFrame owner, boolean isHost, JPanel chatPanel,
            ActionListener resumeAction, ActionListener lobbyAction) {
        GameMenuDialog dialog = new GameMenuDialog(owner, "일시정지", isHost
                ? "모두의 게임과 시간이 멈췄어요" : "방장이 게임을 일시정지했습니다", chatPanel);
        if (isHost) {
            JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 10));
            buttons.setOpaque(false);
            buttons.add(dialog.button("게임 재개", "resume.png", true, resumeAction));
            buttons.add(dialog.button("로비로 돌아가기", "back_to_lobby.png", false, lobbyAction));
            dialog.panel.add(buttons, BorderLayout.SOUTH);
        } else {
            dialog.panel.add(label("방장의 게임 재개를 기다려 주세요", 14f, MUTED), BorderLayout.SOUTH);
        }
        // 전체 정지 창은 서버의 상태 메시지를 받은 호출부에서만 닫음
        return dialog;
    }

    private JButton button(String text, String imageName, boolean primary, ActionListener action) {
        JButton button = new JButton();
        button.setIcon(loadButtonIcon(imageName));
        button.setPreferredSize(new Dimension(330, 60));
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setMargin(new Insets(2, 2, 2, 2));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setToolTipText(text);
        button.getAccessibleContext().setAccessibleName(text);
        if (primary) primaryButton = button;
        button.addActionListener(action);
        return button;
    }

    private static ImageIcon loadButtonIcon(String imageName) {
        try {
            BufferedImage image = ImageIO.read(GameMenuDialog.class.getResource("/images/game/" + imageName));
            // Ignore transparent padding so every plaque has the same visible size.
            int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if ((image.getRGB(x, y) >>> 24) > 32) {
                        left = Math.min(left, x);
                        top = Math.min(top, y);
                        right = Math.max(right, x);
                        bottom = Math.max(bottom, y);
                    }
                }
            }
            if (right >= left && bottom >= top) {
                image = image.getSubimage(left, top, right - left + 1, bottom - top + 1);
            }
            double scale = Math.min(326.0 / image.getWidth(), 56.0 / image.getHeight());
            return new ImageIcon(image.getScaledInstance(
                    Math.max(1, (int) Math.round(image.getWidth() * scale)),
                    Math.max(1, (int) Math.round(image.getHeight() * scale)), Image.SCALE_SMOOTH));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load menu button: " + imageName, e);
        }
    }

    private static JLabel label(String text, float size, Color color) {
        JLabel label = new JLabel(text);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setFont(label.getFont().deriveFont(Font.BOLD, size));
        label.setForeground(color);
        return label;
    }

    void showDialog() {
        pack();
        setLocationRelativeTo(getOwner());
        setVisible(true);
        if (primaryButton != null) primaryButton.requestFocusInWindow();
    }

    // 게임 내용 위에 반투명 패널을 덮어 배경 클릭을 차단함
    static void showShade(JFrame owner) {
        JPanel shade = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(0, 0, 0, 140));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        shade.setOpaque(false);
        shade.addMouseListener(new MouseAdapter() { });
        owner.setGlassPane(shade);
        shade.setVisible(true);
    }
}
