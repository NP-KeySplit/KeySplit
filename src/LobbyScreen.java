import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import javax.swing.text.JTextComponent;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.HashSet;
import java.util.Set;

public class LobbyScreen extends JFrame {
    private static final Color LOBBY_WOOD = new Color(79, 43, 24);
    private static final Color LOBBY_GOLD = new Color(193, 144, 62);
    private static final Color LOBBY_TEAL = new Color(32, 103, 101);
    private static final Color LOBBY_MUTED = new Color(143, 122, 92);


    private final String ip;
    private final int port;
    private final String nickname;

    private final Image background = new ImageIcon(
            LobbyScreen.class.getResource("/images/lobby/background.png")).getImage();

    private final JPanel screen = new JPanel(null) {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.drawImage(background, 0, 0, getWidth(), getHeight(), this);
        }
    };

    private final ImageIcon boogiIcon = new ImageIcon(
            LobbyScreen.class.getResource("/images/mascot/boogi_117x105.png"));
    private final ImageIcon lobbyBoogiIcon = new ImageIcon(
            boogiIcon.getImage().getScaledInstance(70, 63, Image.SCALE_SMOOTH));
    private final GameScreen gameScreen;
    private final JFrame gameWindow;
    private JDialog resultDialog;
    private JDialog rankingDialog;
    private JDialog pauseDialog;
    private JDialog menuDialog;

    private final ImageIcon crownIcon = loadLobbyIcon("crown.png", 18, 18);

    private final JLabel[] nickLabels = new JLabel[4];
    private final String[] playerNames = {"", "", "", ""};
    private String hostNickname = "";
    private final JPanel[] tiles = new JPanel[4];
    private final JLabel[] avatars = new JLabel[4];
    private final JLabel[] keyLabels = new JLabel[4];

    private final JLabel status = new JLabel("서버에 연결됨");
    private final JLabel info = new JLabel();
    private final JLabel heading = new JLabel("모험 대기방", SwingConstants.CENTER);

    private final JButton backButton = new JButton("뒤로가기");
    private final JButton resetButton = new JButton("키 배정 리셋");
    private final JButton startButton = new JButton("게임 시작");
    private final JButton rankingButton = new JButton("랭킹");

    // 로비 채팅의 출력 영역, 입력칸, 전송 버튼 구성
    private final JPanel chatPanel = new JPanel(new BorderLayout(6, 6));
    private final JTextArea chatArea = new JTextArea();
    private final JTextField chatInput = new JTextField();
    private final JButton chatSendButton = new JButton("전송");

    private final Set<Character> pressed = new HashSet<>();
    private final Object writeLock = new Object();

    private volatile boolean connected = true;
    private volatile boolean closing;
    private boolean gameStarted;
    private boolean paused;
    private boolean isHost;
    private int playerCount;

    private Socket socket;
    private DataInputStream input;
    private DataOutputStream output;
    private String assignedKeys = "";

    // 시작 화면에서 확인한 닉네임과 연결된 소켓을 전달받음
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
        gameScreen = new GameScreen(boogiIcon.getImage());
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
        info.setForeground(LOBBY_WOOD);
        screen.add(info);
        screen.add(heading);

        // 참가자별 카드에 캐릭터, 담당 키, 닉네임 표시
        for (int i = 0; i < 4; i++) {
            JPanel tile = createPlayerTile();
            tiles[i] = tile;
            screen.add(tile);

            JLabel avatar = new JLabel("+", SwingConstants.CENTER);
            avatar.setOpaque(false);
            avatar.setForeground(LOBBY_MUTED);
            tile.add(avatar);
            avatars[i] = avatar;

            JLabel key = new JLabel("?", SwingConstants.CENTER);
            key.setOpaque(true);
            key.setBackground(new Color(247, 229, 189));
            key.setForeground(LOBBY_MUTED);
            key.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(LOBBY_GOLD), new EmptyBorder(2, 2, 2, 2)));
            tile.add(key);
            keyLabels[i] = key;

            JLabel nick = new JLabel("참가 대기 중", SwingConstants.CENTER);
            nick.setForeground(LOBBY_MUTED);
            tile.add(nick);
            nickLabels[i] = nick;


        }
        buildChatPanel();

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

        rankingButton.setEnabled(false);
        rankingButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                send("/ranking");
            }
        });
        screen.add(rankingButton);

        // 누른 키를 집합으로 관리하여 키를 길게 누를 때 반복 전송 방지함
        KeyAdapter keyListener = new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!connected || !gameStarted || paused || closing) return;
                // ESC는 개인 메뉴만 열며 전체 정지는 방장의 메뉴 버튼에서 요청함
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    showGameMenu();
                    return;
                }
                if (menuDialog != null) return;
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

        // 포커스를 잃으면 키 해제를 전송하고 눌림 상태 초기화함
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
                    chatInput.requestFocusInWindow();
                }
            }
        };
        addWindowListener(windowListener);
        gameWindow.addWindowListener(windowListener);

        // 715x390 고정 위치
        info.setBounds(18, 18, 215, 31);
        info.setFont(new Font("Malgun Gothic", Font.BOLD, 12));
        heading.setBounds(253, 10, 235, 41);
        heading.setIcon(loadLobbyIcon("title.png", 235, 41));
        heading.setText("");
        heading.getAccessibleContext().setAccessibleName("모험 대기방");

        for (int i = 0; i < 4; i++) {
            tiles[i].setBounds(18 + (i % 2) * 172, 74 + (i / 2) * 115, 161, 110);
            avatars[i].setBounds(10, 7, 70, 63);
            avatars[i].setFont(new Font("Malgun Gothic", Font.PLAIN, 14));
            keyLabels[i].setBounds(88, 20, 61, 38);
            keyLabels[i].setFont(new Font("Dialog", Font.BOLD, 17));
            nickLabels[i].setBounds(8, 75, 145, 27);
            nickLabels[i].setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        }

        status.setBounds(18, 305, 679, 27);
        status.setFont(new Font("Malgun Gothic", Font.BOLD, 13));
        status.setForeground(LOBBY_WOOD);
        status.setOpaque(true);
        status.setBackground(new Color(250, 238, 208));
        status.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(LOBBY_GOLD), new EmptyBorder(0, 8, 0, 8)));
        backButton.setBounds(18, 335, 158, 41);
        rankingButton.setBounds(186, 335, 177, 41);
        resetButton.setBounds(373, 335, 157, 41);
        startButton.setBounds(540, 335, 157, 41);

        // 버튼 이미지는 글자까지 포함하고 있으므로 기존 JButton 텍스트 제거
        backButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/back.png")));
        resetButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/reset.png")));
        startButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/start.png")));
        rankingButton.setIcon(new ImageIcon(getClass().getResource("/images/lobby/rank.png")));

        for (JButton b : new JButton[]{backButton, resetButton, startButton, rankingButton}) {
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setToolTipText(b.getText());
            b.setText("");
            b.setBorderPainted(false);
            b.setContentAreaFilled(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setMargin(new Insets(0, 0, 0, 0));
        }

        pack();
        setLocationByPlatform(true);
        Music.play("lobby.wav");
        startReceiving();
    }

    private ImageIcon loadLobbyIcon(String filename, int maxWidth, int maxHeight) {
        try {
            BufferedImage image = ImageIO.read(getClass().getResource("/images/lobby/" + filename));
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
            throw new IllegalStateException("Cannot load lobby image: " + filename, e);
        }
    }

    private void updatePlayerName(int index) {
        String name = playerNames[index];
        nickLabels[index].setText(name.isEmpty() ? "참가 대기 중" : name);
        nickLabels[index].setIcon(!name.isEmpty() && name.equals(hostNickname) ? crownIcon : null);
        nickLabels[index].setIconTextGap(4);
        nickLabels[index].setToolTipText(name.isEmpty() ? null : name);
    }

    private JPanel createPlayerTile() {
        JPanel tile = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D art = (Graphics2D) g.create();
                art.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean occupied = Boolean.TRUE.equals(getClientProperty("occupied"));
                boolean self = Boolean.TRUE.equals(getClientProperty("self"));
                art.setColor(LOBBY_WOOD);
                art.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                art.setPaint(new GradientPaint(0, 0,
                        occupied ? new Color(255, 247, 225) : new Color(241, 227, 200),
                        0, getHeight(), occupied ? new Color(239, 215, 171) : new Color(229, 211, 179)));
                art.fillRoundRect(3, 3, getWidth() - 6, getHeight() - 6, 9, 9);
                art.setColor(self ? LOBBY_TEAL : LOBBY_GOLD);
                art.setStroke(new BasicStroke(self ? 3f : 1f));
                art.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 9, 9);
                art.setStroke(new BasicStroke(1f));
                art.setColor(LOBBY_GOLD);
                art.drawLine(12, 75, getWidth() - 13, 75);
                art.fillRect(7, 7, 4, 4);
                art.fillRect(getWidth() - 11, 7, 4, 4);
                art.dispose();
            }
        };
        tile.setOpaque(false);
        return tile;
    }

    private void buildChatPanel() {
        chatPanel.setBounds(373, 74, 324, 225);
        chatPanel.setBorder(BorderFactory.createTitledBorder("로비 채팅"));
        screen.add(chatPanel);

        Font chatFont = new Font("Malgun Gothic", Font.PLAIN, 13);
        chatArea.setFont(chatFont);
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatPanel.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        JLabel guide = new JLabel("귓속말: /to 닉네임 내용");
        guide.setFont(chatFont.deriveFont(11f));
        bottom.add(guide, BorderLayout.NORTH);
        JPanel inputPanel = new JPanel(new BorderLayout(6, 0));
        chatInput.setFont(chatFont);
        chatInput.setToolTipText("전체 채팅 또는 /to 닉네임 내용 (내용 1~200자)");
        inputPanel.add(chatInput, BorderLayout.CENTER);
        chatSendButton.setFocusable(false);
        inputPanel.add(chatSendButton, BorderLayout.EAST);
        bottom.add(inputPanel, BorderLayout.CENTER);
        chatPanel.add(bottom, BorderLayout.SOUTH);
        styleChat(chatPanel);

        // 전송 버튼과 Enter 입력이 같은 채팅 전송 처리를 사용함
        ChatAction action = new ChatAction();
        chatSendButton.addActionListener(action);
        chatInput.addActionListener(action);
    }

    private void styleChat(Component component) {
        Color background = new Color(250, 238, 208);
        Color foreground = new Color(78, 43, 25);
        component.setBackground(background);
        component.setForeground(foreground);
        if (component instanceof JTextComponent) {
            ((JTextComponent) component).setCaretColor(foreground);
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) styleChat(child);
        }
    }

    private class ChatAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (!canChat()) return;
            String text = chatInput.getText();
            if (text.contains("\n") || text.contains("\r")) {
                appendChat("[시스템] 채팅은 한 줄로 입력해 주세요.");
                return;
            }
            text = text.trim();
            if (text.isEmpty()) return;

            if (text.equals("/to") || text.startsWith("/to ")) {
                // 귓속말 대상과 본문 길이는 서버에서 검사함
                send(text);
            } else {
                if (text.length() > 200) {
                    appendChat("[시스템] 채팅은 1~200자로 입력해 주세요.");
                    return;
                }
                send("/chat " + text);
            }
            // 내 메시지도 서버에서 수신했을 때만 출력하여 중복 표시 방지함
            if (connected && !closing) chatInput.setText("");
            chatInput.requestFocusInWindow();
        }
    }

    // 화면 갱신 스레드에서 채팅을 출력하고 마지막 메시지로 스크롤함
    private void appendChat(String message) {
        chatArea.append(message + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    // 메시지 수신은 별도 스레드에서 처리하고 화면 변경은 Swing 이벤트 스레드에 맡김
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
        if (line.startsWith("CHAT_MESSAGE|")) {
            String[] parts = line.split("\\|", 4);
            if (parts.length == 4) {
                appendChat("[" + parts[1] + "] " + parts[2] + ": " + parts[3]);
            }
        } else if (line.startsWith("CHAT_WHISPER|")) {
            String[] parts = line.split("\\|", 5);
            if (parts.length == 5) {
                String direction = parts[2].equals(nickname)
                        ? "→ " + parts[3] : "← " + parts[2];
                appendChat("[" + parts[1] + "] [귓속말 " + direction + "] " + parts[4]);
            }
        } else if (line.startsWith("CHAT_SYSTEM|")) {
            appendChat("[시스템] " + line.substring("CHAT_SYSTEM|".length()));
        } else if (line.startsWith("USERS|")) {
            String[] users = line.split("\\|", -1);
            int count = 0;
            for (int i = 0; i < 4; i++) {
                String name = i + 1 < users.length ? users[i + 1] : "";
                playerNames[i] = name;
                updatePlayerName(i);
                nickLabels[i].setForeground(name.isEmpty() ? LOBBY_MUTED : LOBBY_WOOD);
                tiles[i].putClientProperty("occupied", !name.isEmpty());
                tiles[i].putClientProperty("self", name.equals(nickname));
                tiles[i].repaint();

                // 접속한 참가자 카드에만 캐릭터 이미지 표시함
                if (name.isEmpty()) {
                    avatars[i].setIcon(null);
                    avatars[i].setText("+");
                } else {
                    avatars[i].setText("");
                    avatars[i].setIcon(lobbyBoogiIcon);
                    count++;
                }
            }
            playerCount = count;
            updateButtons();
            status.setText("접속: " + count + "/4 | 키 배정 후 게임 시작 가능");

        } else if (line.startsWith("HOST|")) {
            // 서버가 알려 준 방장만 표시하고 이전 방장의 표시는 함께 지움
            hostNickname = line.substring("HOST|".length());
            isHost = nickname.equals(hostNickname);
            for (int i = 0; i < nickLabels.length; i++) updatePlayerName(i);
            // 방장 승계 메시지를 받으면 새 권한에 맞춰 버튼 상태도 즉시 갱신함
            updateButtons();

        } else if (line.startsWith("KEYS|")) {
            String[] keys = line.split("\\|", -1);
            assignedKeys = "";
            for (int i = 0; i < 4; i++) {
                String value = i + 1 < keys.length ? keys[i + 1] : "";
                keyLabels[i].setText(value.isEmpty() ? "?" : value);
                keyLabels[i].setBackground(value.isEmpty()
                        ? new Color(247, 229, 189) : LOBBY_TEAL);
                keyLabels[i].setForeground(value.isEmpty()
                        ? LOBBY_MUTED : new Color(255, 246, 220));
                if (playerNames[i].equals(nickname)) {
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
            if (rankingDialog != null) rankingDialog.dispose();
            if (resultDialog != null) {
                JDialog previousResult = resultDialog;
                resultDialog = null;
                previousResult.dispose();
            }
            closeGameMenu();
            closePauseDialog();
            paused = false;
            gameStarted = true;
            updateButtons();
            gameScreen.start(assignedKeys);
            Music.play("game.wav");
            if (!gameWindow.isVisible()) {
                gameWindow.pack();
                gameWindow.setLocationRelativeTo(null);
                setVisible(false);
                gameWindow.setVisible(true);
            }

        } else if (gameStarted && (line.startsWith("GAME_STATE|PAUSED|")
                || line.startsWith("GAME_STATE|RESUMED|"))) {
            String[] parts = line.split("\\|", -1);
            if (parts.length != 3) return;
            try {
                long elapsedMillis = Long.parseLong(parts[2]);
                if (elapsedMillis < 0) return;
                // 요청 시점이 아닌 서버의 확정 메시지를 받은 뒤 화면과 입력 상태 변경함
                paused = parts[1].equals("PAUSED");
                pressed.clear();
                gameScreen.setPaused(paused, elapsedMillis);
                updateButtons();
                if (paused) {
                    showPauseDialog();
                } else {
                    closePauseDialog();
                    gameScreen.requestFocusInWindow();
                }
            } catch (NumberFormatException ignored) {
                // 잘못된 시간 메시지는 무시함
            }

        } else if (line.equals("GAME_STATE|WAITING")) {
            if (resultDialog == null) {
                returnToLobby();
            }

        } else if (gameStarted && line.startsWith("GAME_CLEAR|")) {
            String[] result = line.split("\\|", -1);
            if (result.length != 3 && result.length != 4) return;

            try {
                int finalDeaths = Integer.parseInt(result[1]);
                long clearMillis = Long.parseLong(result[2]);
                int rank = result.length == 4 ? Integer.parseInt(result[3]) : 0;
                if (finalDeaths >= 0 && clearMillis >= 0) {
                    showGameResult(finalDeaths, clearMillis, rank);
                }
            } catch (NumberFormatException ignored) {
                // 잘못된 결과 메시지는 무시함
            }

        } else if (line.equals("RANKING") || line.startsWith("RANKING\n")) {
            if (!gameStarted && resultDialog == null) showRanking(line);

        } else if (line.startsWith("STATUS|")) {
            showStatus(line.substring(7));

        } else if (line.startsWith("INPUT|")) {
            String[] parts = line.split("\\|", -1);

            if (parts.length >= 4 && gameStarted && parts[3].equals("DOWN")
                    && parts[2].length() == 1) {
                gameScreen.setDirection(parts[2].charAt(0));
            }

        } else if (gameStarted && line.startsWith("STAGE|")) {
            try {
                int stage = Integer.parseInt(line.substring("STAGE|".length()));
                if (stage >= 1 && stage <= GameMap.LAST_STAGE) {
                    gameScreen.setStage(stage);
                }
            } catch (NumberFormatException ignored) {
                // 잘못된 스테이지 번호를 받으면 기존 표시 유지함
            }

        } else if (gameStarted && line.startsWith("KEY_COLLECTED|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length == 3) {
                try {
                    gameScreen.collectKey(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                } catch (NumberFormatException ignored) {
                    // 잘못된 열쇠 좌표는 무시함
                }
            }

        } else if (gameStarted && line.startsWith("POSITION|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length == 3) {
                try {
                    double column = Double.parseDouble(parts[1]);
                    double row = Double.parseDouble(parts[2]);
                    if (column >= 0 && column < GameMap.COLUMNS
                            && row >= 0 && row < GameMap.ROWS) {
                        gameScreen.setPosition(column, row);
                    }
                } catch (NumberFormatException ignored) {
                    // 잘못된 좌표는 무시하고 기존 위치 유지함
                }
            }

        } else if (gameStarted && line.startsWith("DEATH_COUNT|")) {
            try {
                int deathCount = Integer.parseInt(line.substring("DEATH_COUNT|".length()));
                if (deathCount >= 0) {
                    gameScreen.setDeathCount(deathCount);
                }
            } catch (NumberFormatException ignored) {
                // 잘못된 데스 수를 받으면 기존 표시 유지함
            }

        } else if (gameStarted && line.startsWith("COLLISION|")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length >= 3) {
                try {
                    double crashX = Double.parseDouble(parts[1]);
                    double crashY = Double.parseDouble(parts[2]);
                    gameScreen.showCrash(crashX, crashY);
                } catch (NumberFormatException ignored) {
                }
            }
            return;
        } else if (gameStarted && line.startsWith("OBSTACLE|")) {
        String[] parts = line.split("\\|", -1);
        if (parts.length >= 4) {
            try {
                int index = Integer.parseInt(parts[1]);
                double dx = Double.parseDouble(parts[2]);
                double dy = Double.parseDouble(parts[3]);
                gameScreen.setObstacle(index, dx, dy);
            } catch (NumberFormatException ignored) {
            }
        }
    } else if (line.startsWith("ERROR|")) {
            status.setText(line.substring(6));
            resetButton.setEnabled(false);
            startButton.setEnabled(false);
        }
        // 메시지 수신 시 포커스를 옮기지 않아 채팅 입력이 끊기는 현상 방지함
    }

    // 연결은 유지하고 게임 창과 입력 상태를 정리한 뒤 로비로 복귀함
    private void returnToLobby() {
        closeGameMenu();
        closePauseDialog();
        paused = false;
        gameScreen.stopTimer();
        gameStarted = false;
        pressed.clear();
        Music.play("lobby.wav");
        updateButtons();
        if (gameWindow.isVisible()) {
            setLocation(gameWindow.getLocation());
            gameWindow.dispose();
            setVisible(true);
        }
    }

    // 창에는 버튼 동작만 전달하고 연결 및 게임 상태 검사는 여기서 처리함
    private void showGameMenu() {
        if (!connected || closing || !gameStarted || paused || menuDialog != null) return;
        GameMenuDialog dialog = GameMenuDialog.createMenu(gameWindow, isHost,
                new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        closeGameMenu();
                    }
                },
                new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        if (connected && !closing && gameStarted && !paused && isHost) {
                            send("/pause_game");
                        }
                    }
                },
                new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        closeAndReturn();
                    }
                });
        menuDialog = dialog;
        GameMenuDialog.showShade(gameWindow);
        dialog.showDialog();
    }

    private void closeGameMenu() {
        if (menuDialog == null) return;
        JDialog previous = menuDialog;
        menuDialog = null;
        previous.dispose();
        // 전체 정지 창이 열려 있으면 배경 덮개는 유지함
        if (pauseDialog == null) gameWindow.getGlassPane().setVisible(false);
        if (connected && !closing && gameStarted && !paused) gameScreen.requestFocusInWindow();
    }

    private void showPauseDialog() {
        closeGameMenu();
        if (pauseDialog != null) return;
        GameMenuDialog dialog = GameMenuDialog.createPause(gameWindow, isHost, chatPanel,
                new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        if (connected && !closing && gameStarted && paused && isHost) {
                            send("/resume_game");
                        }
                    }
                },
                new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        if (connected && !closing && gameStarted && paused && isHost) {
                            send("/return_lobby");
                        }
                    }
                });
        pauseDialog = dialog;
        GameMenuDialog.showShade(gameWindow);
        dialog.showDialog();
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
        chatInput.requestFocusInWindow();
    }

    private void closePauseDialog() {
        if (pauseDialog != null) {
            // 재개 또는 로비 복귀 시 패널을 원래 위치로 돌려놓아 다음 정지에서도 그대로 사용함
            screen.add(chatPanel);
            chatPanel.setPreferredSize(null);
            chatPanel.setBounds(373, 74, 324, 225);
            chatPanel.setBorder(BorderFactory.createTitledBorder("로비 채팅"));
            screen.revalidate();
            screen.repaint();
            pauseDialog.dispose();
            pauseDialog = null;
        }
        gameWindow.getGlassPane().setVisible(false);
    }

    private void showRanking(String message) {
        if (rankingDialog != null && rankingDialog.isShowing()) {
            rankingDialog.toFront();
            return;
        }

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"순위", "참가자", "클리어 시간", "데스 수"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        String[] lines = message.split("\n");
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split("\\t", 4);
            if (fields.length != 4) continue;
            try {
                model.addRow(new Object[]{fields[0], fields[3],
                        GameScreen.formatElapsed(Long.parseLong(fields[1])), fields[2]});
            } catch (NumberFormatException ignored) {
                // 형식이 잘못된 랭킹 행은 건너뜀
            }
        }

        JTable table = new JTable(model);
        table.getColumnModel().getColumn(1).setPreferredWidth(260);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(520, 200));
        rankingDialog = new JDialog(this, "팀 랭킹", false);
        rankingDialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        rankingDialog.add(scroll);
        if (model.getRowCount() == 0) {
            rankingDialog.add(new JLabel("아직 클리어 기록이 없습니다.", SwingConstants.CENTER),
                    BorderLayout.SOUTH);
        }
        rankingDialog.pack();
        rankingDialog.setLocationRelativeTo(this);
        rankingDialog.setVisible(true);
    }

    private void showGameResult(int finalDeaths, long clearMillis, int rank) {
        closeGameMenu();
        gameStarted = false;
        pressed.clear();

        JDialog dialog = new JDialog(gameWindow, "게임 클리어!", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(new Color(16, 37, 71));
        panel.setBorder(new EmptyBorder(24, 56, 26, 56));
        panel.setPreferredSize(new Dimension(400, 420));

        JLabel mascot = new JLabel(boogiIcon);
        mascot.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(mascot);
        panel.add(resultLabel("게임 클리어!", 28f, new Color(233, 242, 255)));
        panel.add(Box.createVerticalStrut(6));
        panel.add(resultLabel(GameMap.LAST_STAGE + "개 스테이지 완료", 15f, new Color(179, 202, 231)));
        panel.add(Box.createVerticalStrut(12));
        panel.add(resultLabel("클리어 시간 " + GameScreen.formatElapsed(clearMillis),
                19f, new Color(233, 242, 255)));
        panel.add(Box.createVerticalStrut(18));
        panel.add(resultLabel("팀 누적 데스", 15f, new Color(179, 202, 231)));
        panel.add(resultLabel(finalDeaths + "회", 36f, new Color(255, 209, 102)));
        panel.add(Box.createVerticalStrut(8));
        panel.add(resultLabel(rank > 0 ? "이번 기록 " + rank + "위" : "랭킹 기록 없음",
                16f, new Color(233, 242, 255)));
        panel.add(Box.createVerticalStrut(18));

        JButton back = new JButton("로비로 돌아가기");
        back.setAlignmentX(Component.CENTER_ALIGNMENT);
        back.addActionListener(e -> dialog.dispose());
        panel.add(back);

        dialog.setContentPane(panel);
        dialog.getRootPane().setDefaultButton(back);
        dialog.pack();
        dialog.setLocationRelativeTo(gameWindow);
        resultDialog = dialog;
        gameScreen.stopTimer();
        dialog.setVisible(true);
        if (resultDialog == dialog) {
            resultDialog = null;
            if (!closing) {
                returnToLobby();
            }
        }
    }

    private JLabel resultLabel(String text, float size, Color color) {
        JLabel label = new JLabel(text);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setFont(label.getFont().deriveFont(Font.BOLD, size));
        label.setForeground(color);
        return label;
    }

    private void showStatus(String message) {
        if (gameStarted) {
            gameScreen.setStatus(message);
        } else {
            status.setText(message);
        }
    }

    private boolean canChat() {
        return connected && !closing && (!gameStarted || paused);
    }

    private void updateButtons() {
        chatInput.setEnabled(canChat());
        chatSendButton.setEnabled(canChat());
        // 방장만 조작 가능하며 기존 인원 및 준비 조건도 함께 충족해야 함
        resetButton.setEnabled(connected && !closing && isHost
                && playerCount >= 2 && !gameStarted);
        rankingButton.setEnabled(connected && !closing && !gameStarted);
        startButton.setEnabled(connected && !closing && isHost && playerCount >= 2
                && !assignedKeys.isEmpty() && !gameStarted);
    }

    // 여러 호출의 메시지가 섞이지 않도록 소켓 출력을 같은 잠금으로 보호함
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
        // 시작 화면을 다시 열기 전에 이전 음악의 오디오 자원부터 해제함
        Music.stop();
        SwingUtilities.invokeLater(() -> {
            closeGameMenu();
            closePauseDialog();
            gameScreen.stopTimer();
            rankingButton.setEnabled(false);
            if (rankingDialog != null) rankingDialog.dispose();
            chatInput.setEnabled(false);
            chatSendButton.setEnabled(false);
        });
        if (socket != null) {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }
}
