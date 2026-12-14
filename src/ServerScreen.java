
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class ServerScreen extends JFrame {

    private final String ip;
    private final int port;

    private final Vector<ClientHandler> users = new Vector<>();
    private final RankingStore ranking = new RankingStore(new File("ranking.txt"));
    private final ArrayList<String> gamePlayers = new ArrayList<>();
    private final JTextArea inputLog = new JTextArea();
    private final JLabel status =
            new JLabel("서버 시작 중...");

    private final DefaultTableModel model =
            new DefaultTableModel(
                    new String[]{"닉네임", "접속 IP", "담당 키"}, 0) {
                @Override
                public boolean isCellEditable(int row, int col) {
                    return false;
                }
            };

    private volatile boolean running;
    private boolean gameStarted;
    private boolean paused;
    private long pauseStartNanos;
    private long totalPausedNanos;
    // 닉네임 대신 접속 객체로 방장 구분. 퇴장 시 해당 객체를 기준으로 권한 승계함
    private ClientHandler host;
    private ServerSocket serverSocket;

    // 이동 스레드 필드
    private Thread movementThread;
    private volatile boolean moving = false;      // 캐릭터의 연속 이동 여부. 스레드 자체의 실행 여부와는 별개임
    private volatile char currentDirection = ' '; // 현재 이동 방향. 공백이면 방향이 지정되지 않은 상태임

    private CharacterPoint position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
    private int deathCount;
    private long gameStartNanos;
    private int stage = 1;
    private List<Point> remainingKeys = new ArrayList<>();
    private List<Obstacle> obstacles = new ArrayList<>();



    public ServerScreen(String ip, int port) {
        this.ip = ip;
        this.port = port;

        setTitle("WASD - 서버 관리 창");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(600, 360);
        setMinimumSize(new Dimension(600, 360));
        setLocationRelativeTo(null);

        buildGui();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopServer();
            }
        });

        startServer();
    }

    private void buildGui() {
        Font font =
                new Font("Malgun Gothic", Font.PLAIN, 11);

        JPanel root =
                new JPanel(new BorderLayout(6, 6));

        root.setBorder(
                BorderFactory.createEmptyBorder(8, 8, 8, 8));
        setContentPane(root);

        JPanel header = new JPanel(new BorderLayout());

        JLabel address = new JLabel(
                "서버 IP: " + ip + "     PORT: " + port);
        address.setFont(font.deriveFont(Font.BOLD, 13f));
        header.add(address, BorderLayout.NORTH);

        JPanel subheader = new JPanel(new BorderLayout());
        status.setFont(font);
        subheader.add(status, BorderLayout.CENTER);

        JButton stop = new JButton("서버 종료");
        stop.setFont(font);
        stop.addActionListener(e -> {
            stopServer();
            stop.setEnabled(false);
        });
        subheader.add(stop, BorderLayout.EAST);

        header.add(subheader, BorderLayout.SOUTH);
        root.add(header, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(22);
        table.setFont(font);
        table.getTableHeader().setFont(
                font.deriveFont(Font.BOLD));

        JScrollPane tablePane = new JScrollPane(table);
        tablePane.setBorder(
                BorderFactory.createTitledBorder(
                        "접속 사용자 (최대 4명)"));
        tablePane.setPreferredSize(new Dimension(245, 170));
        root.add(tablePane, BorderLayout.WEST);

        inputLog.setEditable(false);
        inputLog.setFont(font);

        JScrollPane logPane = new JScrollPane(inputLog);
        logPane.setBorder(
                BorderFactory.createTitledBorder(
                        "WASD 키 입력 및 접속 기록 (채팅 없음)"));
        root.add(logPane, BorderLayout.CENTER);

        JLabel guide = new JLabel(
                "2명 이상 접속 → 키 배정 리셋 → 게임 시작 "
                        + "(게임 화면은 추후 구현)");
        guide.setFont(font.deriveFont(10f));
        root.add(guide, BorderLayout.SOUTH);
    }

    // 서버 실행
    private void startServer() {
        try {
            serverSocket = new ServerSocket();

            serverSocket.bind(
                    new InetSocketAddress(ip, port));

            running = true;
            status.setText("서버 실행 중 / 접속 대기");
            append("[서버] " + ip + ":" + port + " 접속 대기");

            Thread accept = new Thread(this::acceptClients);
            accept.setDaemon(true);
            accept.start();

            // 서버 시작 시 이동 스레드도 한 번만 생성하여 대기시킴
            ensureMovementThread();

        } catch (IOException e) {
            status.setText(
                    "서버 시작 실패: " + e.getMessage());

            append("[오류] " + e.getMessage());

            JOptionPane.showMessageDialog(
                    this,
                    "서버를 시작할 수 없습니다.\n"
                            + e.getMessage(),
                    "서버 오류",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // 클라이언트 연결 수락
    private void acceptClients() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();

                synchronized (users) {
                    if (users.size() >= 4) {
                        DataOutputStream out =
                                new DataOutputStream(
                                        socket.getOutputStream());

                        out.writeUTF(
                                "ERROR|최대 4명까지 접속할 수 있습니다.");
                        socket.close();
                        continue;
                    }

                    ClientHandler user =
                            new ClientHandler(socket);

                    users.add(user);
                    user.start();
                }

            } catch (IOException e) {
                if (running) {
                    append("[접속 오류] " + e.getMessage());
                }
            }
        }
    }

    private void append(String msg) {
        SwingUtilities.invokeLater(() -> {
            inputLog.append(msg + "\n");
            inputLog.setCaretPosition(
                    inputLog.getDocument().getLength());
        });
    }

    // 접속자 테이블 갱신
    private void updateTable() {
        SwingUtilities.invokeLater(() -> {

            model.setRowCount(0);

            synchronized (users) {
                for (ClientHandler u : users) {
                    if (!u.loggedIn) continue;

                    model.addRow(new Object[]{
                            u.nickname,
                            u.socket.getInetAddress()
                                    .getHostAddress(),
                            u.assignedKeys.isEmpty()
                                    ? "-" : u.assignedKeys
                    });
                }
            }
        });
    }

    // 모든 클라이언트에게 접속자와 키 배정 정보 전달
    private void broadcastUsersAndKeys() {
        synchronized (users) {

            StringBuilder list = new StringBuilder("USERS");
            StringBuilder keys = new StringBuilder("KEYS");
            int count = 0;

            for (ClientHandler u : users) {
                if (!u.loggedIn) continue;

                list.append('|').append(u.nickname);
                keys.append('|').append(u.assignedKeys);
                count++;
            }

            for (int i = count; i < 4; i++) {
                list.append('|');
                keys.append('|');
            }

            for (ClientHandler u : users) {
                if (u.loggedIn) {
                    u.send(list.toString());
                    u.send(keys.toString());
                    // 클라이언트가 방장 표시 위치를 찾을 수 있도록 참가자 목록을 먼저 전송함
                    u.send("HOST|" + (host == null ? "" : host.nickname));
                }
            }
        }

        updateTable();
    }

    private void broadcast(String message) {
        synchronized (users) {
            for (ClientHandler u : users) {
                if (u.loggedIn) u.send(message);
            }
        }
    }

    // 서버에서 검증한 채팅 메시지를 전체 참가자에게 전달함
    private void handleChat(ClientHandler user, String content) {
        synchronized (users) {
            if (gameStarted && !paused) {
                user.send("CHAT_SYSTEM|채팅은 로비 또는 일시정지 중에 사용할 수 있습니다.");
                return;
            }

            // 명령어 뒤의 내용 전체를 사용하여 본문에 포함된 |도 유지함
            if (content.contains("\n") || content.contains("\r")) {
                user.send("CHAT_SYSTEM|채팅은 한 줄로 입력해 주세요.");
                return;
            }
            content = content.trim();
            if (content.isEmpty() || content.length() > 200) {
                user.send("CHAT_SYSTEM|채팅은 1~200자로 입력해 주세요.");
                return;
            }

            String time = new SimpleDateFormat("HH:mm").format(new Date());
            broadcast("CHAT_MESSAGE|" + time + "|" + user.nickname + "|" + content);
            append("[채팅] [" + time + "] " + user.nickname + ": " + content);
        }
    }

    // 참가자 목록에서 귓속말 대상을 찾아 개별 전송함
    private void handleWhisper(ClientHandler sender, String arguments) {
        synchronized (users) {
            if (gameStarted && !paused) {
                sender.send("CHAT_SYSTEM|귓속말은 로비 또는 일시정지 중에 사용할 수 있습니다.");
                return;
            }
            if (arguments.contains("\n") || arguments.contains("\r")) {
                sender.send("CHAT_SYSTEM|귓속말은 한 줄로 입력해 주세요.");
                return;
            }
            arguments = arguments.trim();
            if (arguments.isEmpty() || arguments.indexOf(' ') < 0) {
                sender.send("CHAT_SYSTEM|사용법: /to 닉네임 내용");
                return;
            }

            ClientHandler target = null;
            // 공백이 포함된 닉네임도 지원함. 여러 이름이 일치하면 가장 긴 이름을 선택함
            for (int i = 0; i < users.size(); i++) {
                ClientHandler candidate = users.get(i);
                if (candidate.loggedIn
                        && arguments.startsWith(candidate.nickname + " ")
                        && (target == null || candidate.nickname.length() > target.nickname.length())) {
                    target = candidate;
                }
            }
            if (target == null) {
                sender.send("CHAT_SYSTEM|대상 닉네임과 내용을 확인해 주세요. 사용법: /to 닉네임 내용");
                return;
            }

            String content = arguments.substring(target.nickname.length()).trim();
            if (content.isEmpty() || content.length() > 200) {
                sender.send("CHAT_SYSTEM|귓속말은 1~200자로 입력해 주세요.");
                return;
            }
            String time = new SimpleDateFormat("HH:mm").format(new Date());
            String message = "CHAT_WHISPER|" + time + "|" + sender.nickname
                    + "|" + target.nickname + "|" + content;
            target.send(message);
            if (target != sender) {
                sender.send(message);
            }
        }
    }

    private void resetKeys() {
        synchronized (users) {
            for (ClientHandler user : users) {
                user.assignedKeys = "";
            }
        }
    }

    // WASD 키 배정
    private void assignKeys(ClientHandler requester) {
        synchronized (users) {
            // 권한 확인과 실행을 같은 잠금 안에서 처리하여 방장 변경과 엇갈리는 상황 방지함
            if (requester != host) {
                requester.send("STATUS|방장만 키를 배정할 수 있습니다.");
                return;
            }

            ArrayList<ClientHandler> active = new ArrayList<>();

            for (ClientHandler u : users) {
                if (u.loggedIn) active.add(u);
            }

            int n = active.size();

            if (n < 2) {
                broadcast(
                        "STATUS|키를 배정하려면 최소 2명이 필요합니다.");
                return;
            }

            if (gameStarted) {
                broadcast(
                        "STATUS|게임이 시작되어 키를 다시 배정할 수 없습니다.");
                return;
            }

            ArrayList<String> allKeys = new ArrayList<>(
                    Arrays.asList("W", "A", "S", "D"));

            int[] allocation;
            if (n == 2) {
                allocation = new int[]{2, 2};
            } else if (n == 3) {
                allocation = new int[]{1, 1, 1};
                allocation[(int) (Math.random() * 3)]++; // 0, 1, 2 중 랜덤 한 명만 2가 됨
            } else {
                allocation = new int[]{1, 1, 1, 1};
            }

            String oldAssignment = "";

            for (ClientHandler u : active) {
                oldAssignment += "|" + u.assignedKeys;
            }

            String newAssignment;

            // 이전 배정과 완전히 같은 결과가 나오면 다시 섞음
            do {
                Collections.shuffle(allKeys);

                int pos = 0;
                StringBuilder candidate = new StringBuilder();

                for (int share : allocation) {
                    candidate.append('|');

                    for (int j = 0; j < share; j++) {
                        if (j > 0) candidate.append(',');
                        candidate.append(allKeys.get(pos++));
                    }
                }

                newAssignment = candidate.toString();

            } while (newAssignment.equals(oldAssignment));

            String[] newKeys =
                    newAssignment.substring(1).split("\\|");

            for (int i = 0; i < active.size(); i++) {
                active.get(i).assignedKeys = newKeys[i];

                append("[배정] "
                        + active.get(i).nickname
                        + " = " + newKeys[i]);
            }

            broadcastUsersAndKeys();
            broadcast("CHAT_SYSTEM|WASD 키가 배정되었습니다.");

            broadcast(
                    "STATUS|WASD 키를 새로 배정했습니다. "
                            + "게임 시작 버튼을 누르세요.");
        }
    }

    // 게임 시작
    private void startGame(ClientHandler requester) {
        synchronized (users) {
            // 화면의 버튼 상태와 별개로 서버에서도 요청자의 방장 권한 확인함
            if (requester != host) {
                requester.send("STATUS|방장만 게임을 시작할 수 있습니다.");
                return;
            }

            if (gameStarted) return;

            ArrayList<String> players = new ArrayList<>();
            boolean allReady = true;

            for (ClientHandler user : users) {
                if (!user.loggedIn) continue;

                players.add(user.nickname);

                if (user.assignedKeys.isEmpty()) {
                    allReady = false;
                }
            }

            if (players.size() < 2 || !allReady) {
                broadcast(
                        "STATUS|먼저 2명 이상 접속하고 키를 배정해 주세요.");
                return;
            }

            gamePlayers.clear();
            gamePlayers.addAll(players);
            position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
            deathCount = 0;
            stage = 1;
            remainingKeys = GameMap.createKeys(stage);
            obstacles = GameMap.createObstacles(stage);
            moving = false;
            currentDirection = ' ';
            paused = false;
            pauseStartNanos = 0;
            totalPausedNanos = 0;
            gameStartNanos = System.nanoTime();
            gameStarted = true;
            append("[게임 시작] 참가자 "
                    + gamePlayers.size() + "명 / 시작 신호 전송");

            broadcast("GAME_STATE|STARTED");
            broadcast("STAGE|" + stage);
            broadcastPosition();
        }
    }

    // 통신 스레드는 유지하고 게임 갱신만 멈춰 재개 요청을 계속 받을 수 있도록 함
    private void setPaused(ClientHandler requester, boolean pause) {
        synchronized (users) {
            if (requester != host) {
                requester.send("STATUS|방장만 일시정지와 재개를 할 수 있습니다.");
                return;
            }
            if (!gameStarted || paused == pause) return;

            long now = System.nanoTime();
            if (pause) {
                pauseStartNanos = now;
                paused = true;
            } else {
                // 정지 구간을 누적하여 화면 시간과 최종 기록에서 동일하게 제외함
                totalPausedNanos += now - pauseStartNanos;
                pauseStartNanos = 0;
                paused = false;
            }
            // 이동 여부와 방향은 보존하고 스레드만 대기시켜 재개 시 이전 움직임을 이어감
            broadcast("GAME_STATE|" + (paused ? "PAUSED|" : "RESUMED|") + elapsedMillis());
            // 상태 변경과 같은 잠금에서 대기 중인 이동 스레드를 깨워 재개 신호 유실 방지함
            if (!paused) users.notifyAll();
        }
    }

    // 접속과 방장은 유지하고 진행 중인 게임만 종료하여 전체 참가자를 로비로 돌려보냄
    private void returnAllToLobby(ClientHandler requester) {
        synchronized (users) {
            if (requester != host) {
                requester.send("STATUS|방장만 전체 참가자를 로비로 이동시킬 수 있습니다.");
                return;
            }
            if (!gameStarted || !paused) return;

            // 중도 종료이므로 랭킹은 저장하지 않고 다음 게임에 필요한 상태 초기화함
            gameStarted = false;
            paused = false;
            moving = false;
            currentDirection = ' ';
            gameStartNanos = 0;
            pauseStartNanos = 0;
            totalPausedNanos = 0;
            stage = 1;
            deathCount = 0;
            position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
            remainingKeys.clear();
            obstacles.clear();
            gamePlayers.clear();
            resetKeys();

            broadcastUsersAndKeys();
            broadcast("GAME_STATE|WAITING");
            broadcast("CHAT_SYSTEM|방장이 게임을 종료하여 모두 로비로 돌아왔습니다.");
            // 정지 중 대기하던 이동 스레드도 깨워 다음 게임을 받을 수 있도록 함
            users.notifyAll();
        }
    }

    // users 잠금 안에서 호출하며 정지 중에는 정지 시작 시각을 기준으로 시간 고정함
    private long elapsedMillis() {
        long end = paused ? pauseStartNanos : System.nanoTime();
        return (end - gameStartNanos - totalPausedNanos) / 1_000_000;
    }

    private void broadcastPosition() {
        broadcast("POSITION|" + position.x + "|" + position.y);
    }

    private void handleKeyInput(ClientHandler user, String key, String state) {
        synchronized (users) {
            // 정지 중 들어온 키 입력도 서버에서 차단하여 위치와 방향 변경 방지함
            if (!gameStarted || paused || user.assignedKeys.indexOf(key) < 0) return;

            append("[키 입력] " + user.nickname + " : " + key + " " + state);
            broadcast("INPUT|" + user.nickname + "|" + key + "|" + state);

            if (!gameStarted) return;

            if (state.equals("DOWN")) {
                char dir = key.charAt(0);

                // 이미 같은 방향으로 계속 전진 중이면 중복 입력 무시
                if (moving && currentDirection == dir) {
                    return;
                }

                // 새로운 방향으로 전환하고 연속 이동 시작
                currentDirection = dir;
                moving = true;
                moveCharacter(dir);
            }
            // UP 상태일 때는 멈추지 않고 기존 방향으로 계속 이동해야 하므로 별도 처리 없음
        }
    }

    // 캐릭터 이동 스레드 메서드
    private synchronized void ensureMovementThread() {
        if (movementThread != null && movementThread.isAlive()) {
            return;
        }

        movementThread = new Thread(() -> {
            while (running) {
                try {
                    Thread.sleep(4); // 반복마다 4ms 대기 후 장애물과 캐릭터 상태 갱신함
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                synchronized (users) {
                    // 정지 중에는 반복 확인 대신 대기함. wait 중에는 잠금이 풀려 통신 처리 가능함
                    while (running && gameStarted && paused) {
                        try {
                            users.wait();
                        } catch (InterruptedException e) {
                            // 서버 종료 시 대기를 끝내고 이동 스레드 종료함
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                    // 깨어난 뒤에도 실행 상태를 확인하여 종료 또는 로비 복귀 시 갱신 방지함
                    if (!running) return;
                    if (!gameStarted) continue;
                    for (int i = 0; i < obstacles.size(); i++) {
                        Obstacle obs = obstacles.get(i);
                        obs.update();
                        broadcast("OBSTACLE|" + i + "|" + obs.dx + "|" + obs.dy);

                        if (obs.isHit(position)) {
                            handleDeath(position.x, position.y, "장애물에 닿아 시작 위치로 복귀했습니다.");
                            break;
                        }
                    }

                    char dir = currentDirection;
                    if (gameStarted && moving && dir != ' ') {
                        moveCharacter(dir);
                    }
                }
            }
        });

        movementThread.setDaemon(true);
        movementThread.start();
    }

    // 사망 처리를 모아 위치, 열쇠, 이동 상태와 전체 참가자 표시를 함께 갱신함
    private void handleDeath(double crashX, double crashY, String logMsg) {
        position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
        remainingKeys = GameMap.createKeys(stage);
        moving = false;
        currentDirection = ' ';
        append("[충돌] " + logMsg);
        broadcast("COLLISION|" + crashX + "|" + crashY);
        deathCount++;
        broadcast("DEATH_COUNT|" + deathCount);
        broadcastPosition();
    }

    private void moveCharacter(char direction) {
        CharacterPoint previous = position;
        CharacterPoint next = GameMap.move(stage, position, direction);
        if (!next.equals(position)) {
            double crashX = position.x;
            double crashY = position.y;

            position = next;
            if (Double.compare(position.x, GameMap.START_COLUMN) == 0
                    && Double.compare(position.y, GameMap.START_ROW) == 0) {
                handleDeath(crashX, crashY, "벽에 닿아 시작 위치로 복귀했습니다.");
                return;
            }

            // 실수 좌표를 가장 가까운 타일로 변환하여 열쇠 획득 여부 확인함
            Point tile = new Point((int) (position.x + 0.5), (int) (position.y + 0.5));
            if (remainingKeys.remove(tile)) {
                append("[열쇠 획득] " + stage + "단계 | 남은 열쇠 " + remainingKeys.size() + "개");
                broadcast("KEY_COLLECTED|" + tile.x + "|" + tile.y);
            }

            if (GameMap.isGoal(stage, position)) {
                // 도착점에 있어도 현재 스테이지의 열쇠를 모두 모아야 통과 가능함
                if (!remainingKeys.isEmpty()) {
                    if (!GameMap.isGoal(stage, previous)) {
                        broadcast("STATUS|열쇠를 모두 모아야 통과할 수 있습니다. 남은 열쇠 " + remainingKeys.size() + "개");
                    }
                    broadcastPosition();
                    return;
                }
                moving = false;
                currentDirection = ' ';
                if (stage == GameMap.LAST_STAGE) {
                    // 마지막 스테이지에서만 전체 플레이 시간을 계산하고 랭킹 저장함
                    long clearMillis = elapsedMillis();
                    gameStarted = false;
                    broadcastPosition();
                    append("[게임 클리어] " + stage + "/" + GameMap.LAST_STAGE
                            + " 완료 | 총 데스 " + deathCount + "회");
                    int rank = 0;
                    try {
                        rank = ranking.save(clearMillis, deathCount, gamePlayers);
                    } catch (IOException e) {
                        append("[랭킹 저장 실패] " + e.getMessage());
                    }
                    broadcast("GAME_CLEAR|" + deathCount + "|" + clearMillis + "|" + rank);
                    return;
                }
                stage++;
                remainingKeys = GameMap.createKeys(stage);
                obstacles = GameMap.createObstacles(stage);
                position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
                append("[스테이지 클리어] " + (stage - 1) + "/" + GameMap.LAST_STAGE
                        + " 완료 → " + stage + "스테이지 시작 | 누적 데스 " + deathCount + "회");
                broadcast("STAGE|" + stage);
            }
            broadcastPosition();
        }
    }



    // 서버 종료
    private void stopServer() {
        running = false;
        moving = false;
        currentDirection = ' ';

        // 대기 중인 이동 스레드에 인터럽트를 보내 반복 종료함
        if (movementThread != null) {
            movementThread.interrupt();
        }

        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }

        synchronized (users) {
            for (ClientHandler u : users) {
                u.closeSocket();
            }
        }

        status.setText("서버 종료");
        append("[서버] 종료되었습니다.");
    }

    // 중복되지 않는 닉네임 생성
    // users 목록을 synchronized한 상태에서 호출
    private String uniqueNickname(String requested) {

        String candidate = requested;
        int number = 1;

        while (isNicknameUsed(candidate)) {

            String suffix = String.valueOf(number++);

            // 숫자를 붙인 결과도 최대 12자 유지
            int baseLength =
                    Math.max(0, 12 - suffix.length());

            candidate = requested.substring(
                    0,
                    Math.min(requested.length(), baseLength)
            ) + suffix;
        }

        return candidate;
    }

    // 현재 닉네임이 사용 중인지 검사
    private boolean isNicknameUsed(String candidate) {

        for (ClientHandler user : users) {
            if (user.loggedIn
                    && user.nickname.equals(candidate)) {
                return true;
            }
        }

        return false;
    }

    // 클라이언트별 통신 스레드
    private class ClientHandler extends Thread {

        private final Socket socket;

        private DataInputStream input;
        private DataOutputStream output;

        private String nickname = "";
        private String assignedKeys = "";

        private volatile boolean loggedIn;

        ClientHandler(Socket socket) {
            this.socket = socket;
            setDaemon(true);
        }

        @Override
        public void run() {
            try {
                input = new DataInputStream(
                        socket.getInputStream());

                output = new DataOutputStream(
                        socket.getOutputStream());

                // 첫 메시지는 닉네임 로그인 요청
                String first = input.readUTF().trim();

                if (!first.startsWith("/login ")) {
                    send("ERROR|먼저 닉네임으로 접속해야 합니다.");
                    return;
                }

                String want = first.substring(7).trim();

                if (want.isEmpty()
                        || want.length() > 12
                        || want.contains("|")
                        || want.contains("\t")
                        || want.contains("\n")
                        || want.contains("\r")) {

                    send("ERROR|닉네임은 1~12자만 가능합니다.");
                    return;
                }

                // 중복 검사와 닉네임 확정을 한번에 처리
                synchronized (users) {

                    if (gameStarted) {
                        send("ERROR|게임이 이미 시작되어 "
                                + "새로 참가할 수 없습니다.");
                        return;
                    }

                    // 서버가 실제 사용할 닉네임 결정
                    nickname = uniqueNickname(want);
                    loggedIn = true;
                    // 접속과 닉네임 검증이 완료된 첫 참가자를 방장으로 지정함
                    if (host == null) host = this;

                    // 시작 화면에 접속 성공 메시지를 먼저 보냄
                    send("LOGIN_OK|" + nickname);

                    resetKeys();

                    append("[접속] " + nickname + " 입장 / "
                            + socket.getInetAddress()
                            .getHostAddress());

                    broadcastUsersAndKeys();
                    broadcast("GAME_STATE|WAITING");
                    broadcast("CHAT_SYSTEM|" + nickname + "님이 입장했습니다.");

                    broadcast("STATUS|"
                            + nickname + "님이 입장했습니다.");
                }

                // 이후 대기방 및 게임 메시지 처리
                while (running && !socket.isClosed()) {

                    String msg = input.readUTF();

                    if (msg.equals("/chat") || msg.startsWith("/chat ")) {
                        handleChat(this, msg.length() == 5 ? "" : msg.substring(6));
                        continue;
                    }
                    if (msg.equals("/to") || msg.startsWith("/to ")) {
                        handleWhisper(this, msg.length() == 3 ? "" : msg.substring(4));
                        continue;
                    }

                    msg = msg.trim();
                    if (msg.equals("/exit")) break;

                    if (msg.equals("/reset_keys")) {
                        assignKeys(this);

                    } else if (msg.equals("/start_game")) {
                        startGame(this);

                    } else if (msg.equals("/pause_game")) {
                        setPaused(this, true);

                    } else if (msg.equals("/resume_game")) {
                        setPaused(this, false);

                    } else if (msg.equals("/return_lobby")) {
                        returnAllToLobby(this);

                    } else if (msg.equals("/ranking")) {
                        synchronized (users) {
                            try {
                                send("RANKING" + ranking.topTen());
                            } catch (IOException e) {
                                append("[랭킹 조회 실패] " + e.getMessage());
                                send("STATUS|랭킹을 불러오지 못했습니다.");
                            }
                        }

                    } else if (msg.startsWith("KEY ")) {

                        String[] parts = msg.split(" ");
                        if (parts.length != 3) continue;

                        String key = parts[1].toUpperCase();
                        String state = parts[2].toUpperCase();

                        if (!"WASD".contains(key)
                                || key.length() != 1
                                || !(state.equals("DOWN")
                                || state.equals("UP"))) {
                            continue;
                        }

                        handleKeyInput(this, key, state);
                    }
                }

            } catch (IOException e) {
                if (running && loggedIn) {
                    append("[연결 종료] " + nickname);
                }

            } finally {
                closeSocket();

                synchronized (users) {
                    users.remove(this);
                    // 방장이 나간 경우에만 접속 순서상 첫 번째 입장 완료자에게 권한 승계함
                    if (host == this) {
                        host = null;
                        for (ClientHandler user : users) {
                            if (user.loggedIn) {
                                host = user;
                                break;
                            }
                        }
                    }

                    if (loggedIn) {
                        if (running) {
                            broadcast("CHAT_SYSTEM|" + nickname + "님이 퇴장했습니다.");
                        }
                        append("[퇴장] " + nickname);
                        // 참가자 변경 시 기존 키 배정을 비우고 진행 중인 게임을 대기 상태로 전환함
                        resetKeys();
                        gameStarted = false;
                        paused = false;
                        pauseStartNanos = 0;
                        totalPausedNanos = 0;
                        // 참가자 퇴장으로 정지가 해제된 경우에도 이동 스레드의 대기를 풀어줌
                        users.notifyAll();
                        moving = false;          // 이동 스레드 정지
                        currentDirection = ' ';  // 이동 방향 초기화

                        broadcastUsersAndKeys();
                        broadcast("GAME_STATE|WAITING");

                        broadcast(
                                "STATUS|참여자가 변경되어 "
                                        + "키를 다시 배정해야 합니다.");
                    }
                }
            }
        }

        private synchronized void send(String message) {
            if (output == null) return;

            try {
                output.writeUTF(message);
                output.flush();

            } catch (IOException e) {
                closeSocket();
            }
        }

        private void closeSocket() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
