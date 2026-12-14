import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

final class MusicSettingsDialog extends JDialog {
    MusicSettingsDialog(JFrame owner) {
        super(owner, "설정", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);
        setUndecorated(true);
        Color text = new Color(79, 43, 24);
        Color gold = new Color(193, 144, 62);
        Color teal = new Color(32, 103, 101);
        JPanel panel = new JPanel(new BorderLayout(0, 22)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(text);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(gold);
                g.drawRect(5, 5, getWidth() - 11, getHeight() - 11);
                g.setColor(new Color(250, 238, 208));
                g.fillRect(14, 14, getWidth() - 28, getHeight() - 28);
                for (int x : new int[]{3, getWidth() - 23}) {
                    for (int y : new int[]{3, getHeight() - 23}) {
                        g.setColor(gold);
                        g.fillRect(x, y, 20, 20);
                        g.setColor(text);
                        g.fillRect(x + 5, y + 5, 10, 10);
                    }
                }
            }
        };
        panel.setBorder(new EmptyBorder(30, 34, 26, 34));
        JLabel title = new JLabel(StartScreen.loadTitleIcon("music_title.png", 320, 58));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.getAccessibleContext().setAccessibleName("배경음악 설정");
        MouseAdapter drag = new MouseAdapter() {
            private Point anchor;
            @Override public void mousePressed(MouseEvent e) { anchor = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) {
                Point point = e.getLocationOnScreen();
                setLocation(point.x - anchor.x, point.y - anchor.y);
            }
        };
        title.addMouseListener(drag);
        title.addMouseMotionListener(drag);
        panel.add(title, BorderLayout.NORTH);

        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 10));
        controls.setOpaque(false);
        JLabel value = new JLabel("볼륨 " + Music.getVolume() + "%");
        value.setFont(new Font("Malgun Gothic", Font.PLAIN, 15));
        value.setForeground(teal);
        value.setHorizontalAlignment(SwingConstants.CENTER);
        JSlider slider = new JSlider(0, 100, Music.getVolume());
        slider.setOpaque(false);
        slider.setForeground(text);
        slider.setFont(new Font("Malgun Gothic", Font.PLAIN, 12));
        slider.setUI(new BasicSliderUI(slider) {
            @Override
            public void paintTrack(Graphics g) {
                Graphics2D art = (Graphics2D) g.create();
                art.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int y = trackRect.y + trackRect.height / 2 - 3;
                art.setColor(new Color(218, 195, 151));
                art.fillRoundRect(trackRect.x, y, trackRect.width, 6, 6, 6);
                art.setColor(teal);
                art.fillRoundRect(trackRect.x, y, Math.max(0, xPositionForValue(slider.getValue()) - trackRect.x), 6, 6, 6);
                art.dispose();
            }
            @Override
            public void paintThumb(Graphics g) {
                g.setColor(text);
                g.fillRect(thumbRect.x, thumbRect.y, thumbRect.width, thumbRect.height);
                g.setColor(gold);
                g.fillRect(thumbRect.x + 2, thumbRect.y + 2, thumbRect.width - 4, thumbRect.height - 4);
            }
        });
        slider.setMajorTickSpacing(25);
        slider.setPaintTicks(true);
        slider.setPaintLabels(true);
        slider.setPreferredSize(new Dimension(320, 50));
        // 슬라이더를 움직일 때 현재 재생 중인 음악에도 즉시 반영함
        slider.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                Music.setVolume(slider.getValue());
                value.setText("볼륨 " + Music.getVolume() + "%");
            }
        });
        JCheckBox mute = new JCheckBox("음소거", Music.isMuted());
        mute.setOpaque(false);
        mute.setForeground(text);
        mute.setHorizontalAlignment(SwingConstants.CENTER);
        mute.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        mute.setFont(new Font("Malgun Gothic", Font.PLAIN, 15));
        mute.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // 볼륨 값은 유지하여 음소거를 해제하면 설정한 크기로 복원함
                Music.setMuted(mute.isSelected());
            }
        });
        controls.add(value);
        controls.add(slider);
        controls.add(mute);
        panel.add(controls, BorderLayout.CENTER);
        JButton close = new JButton(GameMenuDialog.loadButtonIcon("back.png"));
        close.setBorderPainted(false);
        close.setContentAreaFilled(false);
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.getAccessibleContext().setAccessibleName("돌아가기");
        close.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        panel.add(close, BorderLayout.SOUTH);
        setContentPane(panel);
        pack();
        setLocationRelativeTo(owner);
    }
}
