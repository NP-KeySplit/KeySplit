import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;

public class StartScreen extends JFrame {


    private final Image background = new ImageIcon(
            StartScreen.class.getResource("/images/start/background.png")).getImage();

    private final JPanel screen = new JPanel(null) {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.drawImage(background, 0, 0, 715, 390, this);
        }
    };

    private final JLabel title = new JLabel("", SwingConstants.CENTER);

    private final JButton host = new JButton("호스트");
    private final JButton join = new JButton("참여하기");
    private final JButton exit = new JButton("종료");
    private final JButton settings = new JButton("설정");

    private boolean connecting;
    private boolean enteredLobby;

    public StartScreen() {
        setTitle("키스플릿 - 시작 화면");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setResizable(false);
        screen.setPreferredSize(new Dimension(715, 390));
        setContentPane(screen);

        screen.add(title);
        screen.add(host);
        screen.add(join);
        screen.add(exit);
        screen.add(settings);

        host.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openHostDialog();
            }
        });
        join.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openJoinDialog();
            }
        });
        exit.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        settings.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                new MusicSettingsDialog(StartScreen.this).setVisible(true);
            }
        });

        title.setIcon(loadTitleIcon("title.png", 400, 88));
        title.getAccessibleContext().setAccessibleName("키스플릿");
        title.setBounds(0, 45, 715, 88);

        host.setBounds(215, 152, 285, 49);
        join.setBounds(215, 215, 285, 49);
        exit.setBounds(215, 278, 285, 49);
        settings.setBounds(610, 12, 90, 40);

        // 버튼 PNG에 글자가 포함되어 있어 별도 텍스트를 표시하지 않음
        host.setIcon(new ImageIcon(getClass().getResource("/images/start/host.png")));
        join.setIcon(new ImageIcon(getClass().getResource("/images/start/join.png")));
        exit.setIcon(new ImageIcon(getClass().getResource("/images/start/exit.png")));
        settings.setIcon(loadTitleIcon("settings.png", 90, 40));

        for (JButton b : new JButton[]{host, join, exit, settings}) {
            b.setText("");
            b.setBorderPainted(false);
            b.setContentAreaFilled(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setMargin(new Insets(0, 0, 0, 0));
        }

        pack();
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                // 로비로 연결을 넘긴 경우에는 같은 음악을 유지하고 실제 종료 시에만 해제함
                if (!enteredLobby) Music.stop();
            }
        });
        Music.play("lobby.wav");
    }

    static ImageIcon loadTitleIcon(String filename, int maxWidth, int maxHeight) {
        try {
            BufferedImage image = ImageIO.read(StartScreen.class.getResource("/images/start/" + filename));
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
            double scale = Math.min((double) maxWidth / image.getWidth(), (double) maxHeight / image.getHeight());
            return new ImageIcon(image.getScaledInstance(
                    Math.max(1, (int) Math.round(image.getWidth() * scale)),
                    Math.max(1, (int) Math.round(image.getHeight() * scale)), Image.SCALE_SMOOTH));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load start title: " + filename, e);
        }
    }

    private void openHostDialog() {
        JTextField ip = new JTextField("127.0.0.1", 15);
        JTextField port = new JTextField("5000", 8);
        JPanel fields = new JPanel(new GridLayout(2, 2, 5, 5));
        fields.add(new JLabel("서버 IP"));
        fields.add(ip);
        fields.add(new JLabel("PORT"));
        fields.add(port);

        int option = JOptionPane.showConfirmDialog(
                this, fields, "호스트 서버 설정",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (option != JOptionPane.OK_OPTION) return;

        Integer number = validPort(port.getText());
        if (ip.getText().trim().isEmpty() || number == null) {
            showInputError();
            return;
        }
        ServerScreen server = new ServerScreen(ip.getText().trim(), number);
        server.setVisible(true);
    }

    private void openJoinDialog() {
        if (connecting) return;
        JTextField name = new JTextField("사용자", 15);
        JTextField ip = new JTextField("127.0.0.1", 15);
        JTextField port = new JTextField("5000", 8);
        JPanel fields = new JPanel(new GridLayout(3, 2, 5, 5));
        fields.add(new JLabel("닉네임"));
        fields.add(name);
        fields.add(new JLabel("서버 IP"));
        fields.add(ip);
        fields.add(new JLabel("PORT"));
        fields.add(port);

        int option = JOptionPane.showConfirmDialog(
                this, fields, "서버 참여",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (option != JOptionPane.OK_OPTION) return;

        String nickname = name.getText().trim();
        String address = ip.getText().trim();
        Integer number = validPort(port.getText());
        if (number == null || address.isEmpty()
                || nickname.isEmpty() || nickname.length() > 12
                || nickname.contains("|") || nickname.contains("\t")
                || nickname.contains("\n") || nickname.contains("\r")) {
            showInputError();
            return;
        }
        connectAndEnter(address, number, nickname);
    }

    // 서버 연결과 닉네임 확인 후 대기방에 동일한 소켓 전달
    private void connectAndEnter(String ip, int port, String nickname) {
        connecting = true;
        join.setEnabled(false);

        // 연결 및 로그인 응답 대기 중에도 화면이 멈추지 않도록 별도 스레드 사용함
        new Thread(new Runnable() {
            @Override
            public void run() {
                Socket socket = null;
                boolean handedOver = false;
                try {
                    socket = new Socket();
                    socket.connect(new InetSocketAddress(ip, port), 5000);
                    socket.setSoTimeout(5000);
                    DataInputStream input = new DataInputStream(socket.getInputStream());
                    DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                    output.writeUTF("/login " + nickname);
                    output.flush();

                    String reply = input.readUTF();
                    if (!reply.startsWith("LOGIN_OK|")) {
                        String error = reply.startsWith("ERROR|")
                                ? reply.substring(6)
                                : "서버의 응답이 올바르지 않습니다.";
                        throw new IOException(error);
                    }
                    String confirmedName = reply.substring(9);
                    if (confirmedName.isEmpty()) {
                        throw new IOException("닉네임 확인에 실패했습니다.");
                    }
                    // 로그인 응답 제한 시간을 해제하여 입장 후에는 수신 대기를 계속 유지함
                    socket.setSoTimeout(0);
                    Socket connectedSocket = socket;

                    SwingUtilities.invokeAndWait(new Runnable() {
                        @Override
                        public void run() {
                            if (!isDisplayable()) {
                                try {
                                    connectedSocket.close();
                                } catch (IOException ignored) { }
                                return;
                            }
                            LobbyScreen lobby = new LobbyScreen(
                                    ip, port, confirmedName, connectedSocket,
                                    input, output);
                            lobby.setLocationRelativeTo(StartScreen.this);
                            lobby.setVisible(true);
                            enteredLobby = true;
                            dispose();
                        }
                    });
                    handedOver = !socket.isClosed();
                } catch (Exception e) {
                    final String message = e.getMessage();
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            if (isDisplayable()) {
                                JOptionPane.showMessageDialog(
                                        StartScreen.this,
                                        "서버에 참가하지 못했습니다.\n" + message,
                                        "접속 실패", JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    });
                } finally {
                    // 로비에 인계하지 못한 연결만 닫아 실패 시 소켓이 남는 현상 방지함
                    if (!handedOver && socket != null) {
                        try { socket.close(); } catch (IOException ignored) { }
                    }
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            connecting = false;
                            if (isDisplayable()) join.setEnabled(true);
                        }
                    });
                }
            }
        }).start();
    }

    private static Integer validPort(String value) {
        try {
            int result = Integer.parseInt(value.trim());
            return result >= 1 && result <= 65535 ? result : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void showInputError() {
        JOptionPane.showMessageDialog(this,
                "IP, 1~65535 포트, 닉네임(1~12자)을 확인하세요.",
                "입력 오류", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new StartScreen().setVisible(true);
            }
        });
    }
}
