import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.HashSet;
import java.util.Set;

public class LobbyScreen extends JFrame {

    private final String ip;
    private final int port;
    private final String nickname;

    private final Image background = new ImageIcon(
            LobbyScreen.class.getResource("/images/lobby/background.png")).getImage();

    private final JPanel screen = new JPanel(null) {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.drawImage(background, 0, 0, 715, 390, this);
        }
    };

    private final ImageIcon boogiIcon = new ImageIcon(
            LobbyScreen.class.getResource("/images/mascot/boogi_117x105.png"));
    private final GameScreen gameScreen;
    private final JFrame gameWindow;

    private final JLabel[] nickLabels = new JLabel[4];
    private final JPanel[] tiles = new JPanel[4];
    private final JLabel[] avatars = new JLabel[4];
    private final JLabel[] keyLabels = new JLabel[4];

    private final JLabel status = new JLabel("서버에 연결됨");
    private final JLabel info = new JLabel();
    private final JLabel heading = new JLabel("WASD | 대기방", SwingConstants.CENTER);

    private final JButton backButton = new JButton("뒤로가기");
    private final JButton resetButton = new JButton("키 배정 리셋");
    private final JButton startButton = new JButton("게임 시작");

    private final Set<Character> pressed = new HashSet<>();
    private final Object writeLock = new Object();

    private volatile boolean connected = true;
    private volatile boolean closing;
    private boolean gameStarted;
    private int playerCount;

    private Socket socket;
    private DataInputStream input;
    private DataOutputStream output;
    private String assignedKeys = "";

    // 시작 화면이 확인한 닉네임과 기존 연결을 그대로 받는다.
    public LobbyScreen(String ip, int port, String nickname,
                       Socket socket, DataInputStream input, DataOutputStream output) {
        this.ip = ip;
        this.port = port;
        this.nickname = nickname;
        this.socket = socket;
        this.input = input;
        this.output = output;

        ActionListener leaveListener = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                closeAndReturn();
            }
        };
        gameScreen = new GameScreen(boogiIcon.getImage(), leaveListener);
        gameWindow = new JFrame("WASD - " + nickname + "의 게임");
        gameWindow.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        gameWindow.setResizable(false);
        gameWindow.setContentPane(gameScreen);

        setTitle("WASD - " + nickname + "의 대기방");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setResizable(false);
        screen.setPreferredSize(new Dimension(715, 390));
        screen.setFocusable(true);
        setContentPane(screen);

        info.setText("서버 IP: " + ip + "   PORT: " + port);
        info.setForeground(new Color(10, 45, 95));
        screen.add(info);
        screen.add(heading);

        // 기존 플레이어 카드의 좌표와 네트워크 표시 구조 유지
        for (int i = 0; i < 4; i++) {
            JPanel tile = new JPanel(null);
            tile.setBackground(new Color(248, 251, 255));
            tile.setBorder(new LineBorder(new Color(21, 68, 141), 2));
            tiles[i] = tile;
            screen.add(tile);

            JLabel avatar = new JLabel("프로필", SwingConstants.CENTER);
            avatar.setOpaque(false);
            tile.add(avatar);
            avatars[i] = avatar;

            JLabel key = new JLabel("?", SwingConstants.CENTER);
            key.setBorder(new LineBorder(Color.GRAY));
            tile.add(key);
            keyLabels[i] = key;

            JLabel nick = new JLabel("빈 자리", SwingConstants.CENTER);
            tile.add(nick);
            nickLabels[i] = nick;
        }
        screen.add(status);

        backButton.setFocusable(false);
        backButton.addActionListener(leaveListener);
        screen.add(backButton);

        resetButton.setEnabled(false);
        resetButton.setFocusable(false);
        resetButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                send("/reset_keys");
            }
        });
        screen.add(resetButton);

        startButton.setEnabled(false);
        startButton.setFocusable(false);
        startButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                send("/start_game");
            }
        });
        screen.add(startButton);

        KeyAdapter keyListener = new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                char key = Character.toUpperCase(e.getKeyChar());
                if ("WASD".indexOf(key) >= 0
                        && assignedKeys.indexOf(key) >= 0
                        && pressed.add(key)) {
                    send("KEY " + key + " DOWN");
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                char key = Character.toUpperCase(e.getKeyChar());
                if (pressed.remove(key)) {
                    send("KEY " + key + " UP");
                }
            }
        };
        screen.addKeyListener(keyListener);
        gameScreen.addKeyListener(keyListener);

        FocusAdapter focusListener = new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                for (char key : pressed) {
                    send("KEY " + key + " UP");
                }
                pressed.clear();
            }
        };
        screen.addFocusListener(focusListener);
        gameScreen.addFocusListener(focusListener);

        WindowAdapter windowListener = new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeConnection();
                if (e.getWindow() == gameWindow) {
                    dispose();
                }
            }
            @Override
            public void windowActivated(WindowEvent e) {
                if (e.getWindow() == gameWindow) {
                    gameScreen.requestFocusInWindow();
                } else {
                    screen.requestFocusInWindow();
                }
            }
        };
        addWindowListener(windowListener);
        gameWindow.addWindowListener(windowListener);

        // 715x390 고정 위치
        info.setBounds(18, 18, 215, 31);
        info.setFont(new Font("Malgun Gothic", Font.BOLD, 12));
        heading.setBounds(243, 10, 272, 41);
        heading.setForeground(new Color(6, 49, 112));
        heading.setFont(new Font("Malgun Gothic", Font.BOLD, 27));

        for (int i = 0; i < 4; i++) {
            tiles[i].setBounds(18 + i * 172, 74, 161, 220);
            avatars[i].setBounds(22, 10, 117, 105);
            avatars[i].setFont(new Font("Malgun Gothic", Font.PLAIN, 14));
            keyLabels[i].setBounds(33, 124, 95, 42);
            keyLabels[i].setFont(new Font("Dialog", Font.BOLD, 17));
            nickLabels[i].setBounds(8, 175, 145, 35);
            nickLabels[i].setFont(new Font("Malgun Gothic", Font.PLAIN, 14));
        }

        status.setBounds(18, 305, 679, 27);
        status.setFont(new Font("Malgun Gothic", Font.BOLD, 13));
        status.setForeground(new Color(3, 42, 94));
        backButton.setBounds(18, 335, 158, 41);
        resetButton.setBounds(373, 335, 157, 41);
        startButton.setBounds(540, 335, 157, 41);

        // 버튼 이미지는 글자까지 포함하고 있으므로 기존 JButton 텍스트 제거
        backButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/back.png")));
        resetButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/reset.png")));
        startButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/start.png")));

        for (JButton b : new JButton[]{backButton, resetButton, startButton}) {
            b.setText("");
            b.setBorderPainted(false);
            b.setContentAreaFilled(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setMargin(new Insets(0, 0, 0, 0));
        }

        pack();
        setLocationByPlatform(true);
        startReceiving();
    }

    // 수신 스레드는 기존 소켓에서 읽고, 화면 변경은 Swing 이벤트 스레드에 맡긴다.
    private void startReceiving() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (connected) {
                        String line = input.readUTF();
                        SwingUtilities.invokeLater(() -> receive(line));
                    }
                } catch (IOException e) {
                    if (!closing) {
                        SwingUtilities.invokeLater(() ->
                                showStatus("서버와 연결이 끊겼습니다."));
                    }
                } finally {
                    closeConnection();
                    SwingUtilities.invokeLater(() -> {
                        resetButton.setEnabled(false);
                        startButton.setEnabled(false);
                    });
                }
            }
        }).start();
    }

    private void receive(String line) {
        if (closing) return;
        if (line.startsWith("USERS|")) {
            String[] users = line.split("\\|", -1);
            int count = 0;
            for (int i = 0; i < 4; i++) {
                String name = i + 1 < users.length ? users[i + 1] : "";
                nickLabels[i].setText(name.isEmpty() ? "빈 자리" : name);

                // 접속한 플레이어에게만 사용자가 보내준 상상부기 이미지를 표시
                if (name.isEmpty()) {
                    avatars[i].setIcon(null);
                    avatars[i].setText("프로필");
                } else {
                    avatars[i].setText("");
                    avatars[i].setIcon(boogiIcon);
                    count++;
                }
            }
            playerCount = count;
            updateButtons();
            status.setText("접속: " + count + "/4 | 키 배정 후 게임 시작 가능");

        } else if (line.startsWith("KEYS|")) {
            String[] keys = line.split("\\|", -1);
            assignedKeys = "";
            for (int i = 0; i < 4; i++) {
                String value = i + 1 < keys.length ? keys[i + 1] : "";
                keyLabels[i].setText(value.isEmpty() ? "?" : value);
                if (nickLabels[i].getText().equals(nickname)) {
                    assignedKeys = value;
                }
            }
            pressed.clear();
            updateButtons();
            if (!assignedKeys.isEmpty() && !gameStarted) {
                status.setText("내 키: " + assignedKeys
                        + " | 배정 리셋 또는 게임 시작 가능");
            }

        } else if (line.equals("GAME_STATE|STARTED")) {
            gameStarted = true;
            updateButtons();
            if (!gameWindow.isVisible()) {
                gameScreen.start(assignedKeys);
                gameWindow.pack();
                gameWindow.setLocation(getLocation());
                setVisible(false);
                gameWindow.setVisible(true);
            }

        } else if (line.equals("GAME_STATE|WAITING")) {
            gameStarted = false;
            updateButtons();
            if (gameWindow.isVisible()) {
                setLocation(gameWindow.getLocation());
                gameWindow.dispose();
                setVisible(true);
            }

        } else if (line.startsWith("STATUS|")) {
            showStatus(line.substring(7));

        } else if (line.startsWith("INPUT|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length >= 4) {
                showStatus(parts[1] + " : " + parts[2] + " " + parts[3]);
            }

        } else if (gameStarted && line.startsWith("POSITION|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length == 3) {
                try {
                    int column = Integer.parseInt(parts[1]);
                    int row = Integer.parseInt(parts[2]);
                    if (column >= 0 && column < GameMap.COLUMNS
                            && row >= 0 && row < GameMap.ROWS) {
                        gameScreen.setPosition(column, row);
                    }
                } catch (NumberFormatException ignored) {
                    // 잘못된 좌표는 무시하고 기존 위치를 유지한다.
                }
            }

        } else if (line.startsWith("ERROR|")) {
            status.setText(line.substring(6));
            resetButton.setEnabled(false);
            startButton.setEnabled(false);
        }
        if (gameStarted) {
            gameScreen.requestFocusInWindow();
        } else {
            screen.requestFocusInWindow();
        }
    }

    private void showStatus(String message) {
        if (gameStarted) {
            gameScreen.setStatus(message);
        } else {
            status.setText(message);
        }
    }

    private void updateButtons() {
        resetButton.setEnabled(connected && playerCount >= 2 && !gameStarted);
        startButton.setEnabled(connected && playerCount >= 2
                && !assignedKeys.isEmpty() && !gameStarted);
    }

    private void send(String msg) {
        if (!connected || output == null) return;
        synchronized (writeLock) {
            try {
                output.writeUTF(msg);
                output.flush();
            } catch (IOException e) {
                closeConnection();
            }
        }
    }

    private void closeAndReturn() {
        closeConnection();
        gameWindow.dispose();
        dispose();
        new StartScreen().setVisible(true);
    }

    private void closeConnection() {
        if (closing) return;
        closing = true;
        connected = false;
        if (socket != null) {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }
}
