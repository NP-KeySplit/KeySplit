import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;

final class ConnectionDialog extends JDialog {
    private static final Color WOOD = new Color(79, 43, 24);
    private static final Color GOLD = new Color(193, 144, 62);
    private static final Color CREAM = new Color(250, 238, 208);
    private static final Color TEAL = new Color(32, 103, 101);
    private boolean confirmed;

    private ConnectionDialog(JFrame owner, String title, JPanel fields) {
        super(owner, title, true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        JPanel panel = new JPanel(new BorderLayout(0, 12)) {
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
        panel.setBorder(new EmptyBorder(22, 22, 20, 22));
        JLabel heading = new JLabel(title, SwingConstants.CENTER);
        heading.setFont(new Font("Malgun Gothic", Font.BOLD, 18));
        heading.setForeground(WOOD);
        panel.add(heading, BorderLayout.NORTH);
        MouseAdapter drag = new MouseAdapter() {
            private Point anchor;
            @Override public void mousePressed(MouseEvent e) { anchor = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) {
                Point point = e.getLocationOnScreen();
                setLocation(point.x - anchor.x, point.y - anchor.y);
            }
        };
        heading.addMouseListener(drag);
        heading.addMouseMotionListener(drag);
        fields.setOpaque(false);
        GridLayout layout = (GridLayout) fields.getLayout();
        layout.setVgap(6);
        layout.setHgap(6);
        fields.setPreferredSize(new Dimension(270, layout.getRows() * 28 + (layout.getRows() - 1) * 6));
        for (Component component : fields.getComponents()) {
            component.setFont(new Font("Malgun Gothic", Font.PLAIN, 12));
            component.setForeground(WOOD);
            if (component instanceof JTextField) {
                JTextField field = (JTextField) component;
                field.setBackground(new Color(255, 249, 232));
                field.setCaretColor(WOOD);
                field.setSelectionColor(new Color(203, 224, 209));
                field.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(GOLD), new EmptyBorder(3, 6, 3, 6)));
            }
        }
        panel.add(fields, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new GridLayout(1, 2, 12, 0));
        buttons.setOpaque(false);
        JButton cancel = button("취소", CREAM, WOOD);
        cancel.addActionListener(e -> dispose());
        JButton confirm = button("확인", TEAL, CREAM);
        confirm.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        buttons.add(confirm);
        buttons.add(cancel);
        panel.add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(confirm);
        setContentPane(panel);
        pack();
        setLocationRelativeTo(owner);
    }

    private JButton button(String text, Color background, Color foreground) {
        JButton button = new JButton(text);
        button.setFont(new Font("Malgun Gothic", Font.BOLD, 13));
        button.setBackground(background);
        button.setForeground(foreground);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD), new EmptyBorder(5, 8, 5, 8)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    static boolean showForm(JFrame owner, String title, JPanel fields) {
        ConnectionDialog dialog = new ConnectionDialog(owner, title, fields);
        dialog.setVisible(true);
        return dialog.confirmed;
    }
}
