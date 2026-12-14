import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;

final class RankingDialog extends JDialog {
    private static final Color WOOD = new Color(79, 43, 24);
    private static final Color GOLD = new Color(193, 144, 62);
    private static final Color CREAM = new Color(250, 238, 208);
    private static final Color TEAL = new Color(32, 103, 101);

    RankingDialog(JFrame owner, DefaultTableModel model) {
        super(owner, "팀 랭킹", false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setUndecorated(true);
        setResizable(false);
        JPanel panel = new JPanel(new BorderLayout(0, 18)) {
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
        panel.setBorder(new EmptyBorder(30, 30, 26, 30));
        JLabel heading = new JLabel(LobbyScreen.loadLobbyIcon("ranking_title.png", 310, 90));
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        heading.getAccessibleContext().setAccessibleName("모험 기록 - 함께 완주한 팀의 기록");
        panel.add(heading, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setFont(new Font("Malgun Gothic", Font.PLAIN, 14));
        table.setRowHeight(38);
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(225, 204, 165));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(new Color(218, 232, 214));
        table.setSelectionForeground(WOOD);
        table.setFillsViewportHeight(true);
        table.setBackground(CREAM);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        table.getTableHeader().setBackground(TEAL);
        table.getTableHeader().setForeground(CREAM);
        table.getTableHeader().setPreferredSize(new Dimension(560, 34));
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value,
                    boolean selected, boolean focus, int row, int column) {
                super.getTableCellRendererComponent(source, value, selected, focus, row, column);
                setHorizontalAlignment(column == 1 ? LEFT : CENTER);
                setBorder(new EmptyBorder(0, 10, 0, 10));
                setFont(source.getFont().deriveFont(column == 0 ? Font.BOLD : Font.PLAIN));
                if (!selected) {
                    setBackground(row == 0 ? new Color(246, 224, 169)
                            : row % 2 == 0 ? CREAM : new Color(243, 229, 199));
                    setForeground(column == 0 ? TEAL : WOOD);
                }
                setToolTipText(value == null ? null : value.toString());
                return this;
            }
        });
        int[] widths = {55, 255, 145, 85};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(560, 260));
        scroll.setBorder(BorderFactory.createLineBorder(GOLD));
        scroll.getViewport().setBackground(CREAM);
        JPanel records = new JPanel(new BorderLayout(0, 10));
        records.setOpaque(false);
        records.add(scroll, BorderLayout.CENTER);
        records.add(label(model.getRowCount() == 0 ? "아직 클리어 기록이 없어요. 첫 모험을 시작해 보세요!"
                : "총 " + model.getRowCount() + "개 팀의 클리어 기록", 13, WOOD), BorderLayout.SOUTH);
        panel.add(records, BorderLayout.CENTER);

        JButton back = new JButton(GameMenuDialog.loadButtonIcon("back.png"));
        back.setBorderPainted(false);
        back.setContentAreaFilled(false);
        back.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        back.getAccessibleContext().setAccessibleName("돌아가기");
        back.addActionListener(e -> dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        footer.setOpaque(false);
        footer.add(back);
        panel.add(footer, BorderLayout.SOUTH);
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
        setContentPane(panel);
        pack();
    }

    private static JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font("Malgun Gothic", Font.BOLD, size));
        label.setForeground(color);
        return label;
    }
}
