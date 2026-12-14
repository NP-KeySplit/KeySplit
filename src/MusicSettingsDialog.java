import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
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
        Color text = new Color(233, 242, 255);
        JPanel panel = new JPanel(new BorderLayout(0, 20));
        panel.setBackground(new Color(16, 37, 71));
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(142, 190, 246), 2),
                new EmptyBorder(24, 28, 24, 28)));
        JLabel title = new JLabel("배경음악 설정", SwingConstants.CENTER);
        title.setFont(new Font("Malgun Gothic", Font.BOLD, 23));
        title.setForeground(text);
        panel.add(title, BorderLayout.NORTH);

        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 10));
        controls.setOpaque(false);
        JLabel value = new JLabel("볼륨 " + Music.getVolume() + "%");
        value.setFont(new Font("Malgun Gothic", Font.PLAIN, 15));
        value.setForeground(text);
        JSlider slider = new JSlider(0, 100, Music.getVolume());
        slider.setOpaque(false);
        slider.setForeground(text);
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
        JButton close = new JButton("닫기");
        close.setFont(new Font("Malgun Gothic", Font.BOLD, 17));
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
