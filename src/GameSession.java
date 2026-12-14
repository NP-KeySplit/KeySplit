import java.awt.Point;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class GameSession {
    private final Object lock;
    private final BooleanSupplier running;
    private final Consumer<String> broadcast;
    private final Consumer<String> log;
    private final RankingStore ranking;
    private final ArrayList<String> gamePlayers = new ArrayList<>();
    private boolean gameStarted;
    private boolean paused;
    private long pauseStartNanos;
    private long totalPausedNanos;
    private Thread movementThread;
    private volatile boolean moving;
    private volatile char currentDirection = ' ';
    private CharacterPoint position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
    private int deathCount;
    private long gameStartNanos;
    private int stage = 1;
    private List<Point> remainingKeys = new ArrayList<>();
    private List<Obstacle> obstacles = new ArrayList<>();

    GameSession(Object lock, BooleanSupplier running, Consumer<String> broadcast,
                Consumer<String> log, RankingStore ranking) {
        this.lock = lock;
        this.running = running;
        this.broadcast = broadcast;
        this.log = log;
        this.ranking = ranking;
    }

    // Access game state while holding the same lock as the server's user list.
    boolean isStarted() { return gameStarted; }
    boolean isPaused() { return paused; }

    void start(List<String> players) {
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
        log.accept("[게임 시작] 참가자 "
                + gamePlayers.size() + "명 / 시작 신호 전송");

        broadcast.accept("GAME_STATE|STARTED");
        broadcast.accept("STAGE|" + stage);
        broadcastPosition();
    }

    void setPaused(boolean pause) {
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
        broadcast.accept("GAME_STATE|" + (paused ? "PAUSED|" : "RESUMED|") + elapsedMillis());
        // 상태 변경과 같은 잠금에서 대기 중인 이동 스레드를 깨워 재개 신호 유실 방지함
        if (!paused) lock.notifyAll();
    }

    void returnToLobby() {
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
    }

    void playerLeft() {
        gameStarted = false;
        paused = false;
        pauseStartNanos = 0;
        totalPausedNanos = 0;
        // 참가자 퇴장으로 정지가 해제된 경우에도 이동 스레드의 대기를 풀어줌
        lock.notifyAll();
        moving = false;          // 이동 스레드 정지
        currentDirection = ' ';  // 이동 방향 초기화

    }

    void stop() {
        moving = false;
        currentDirection = ' ';

        // 대기 중인 이동 스레드에 인터럽트를 보내 반복 종료함
        if (movementThread != null) {
            movementThread.interrupt();
        }
    }

    // Called while holding the server user-list lock.
    private long elapsedMillis() {
        long end = paused ? pauseStartNanos : System.nanoTime();
        return (end - gameStartNanos - totalPausedNanos) / 1_000_000;
    }

    private void broadcastPosition() {
        broadcast.accept("POSITION|" + position.x + "|" + position.y);
    }

    void handleKeyInput(String nickname, String assignedKeys, String key, String state) {
        synchronized (lock) {
            // 정지 중 들어온 키 입력도 서버에서 차단하여 위치와 방향 변경 방지함
            if (!gameStarted || paused || assignedKeys.indexOf(key) < 0) return;

            log.accept("[키 입력] " + nickname + " : " + key + " " + state);
            broadcast.accept("INPUT|" + nickname + "|" + key + "|" + state);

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
    synchronized void ensureMovementThread() {
        if (movementThread != null && movementThread.isAlive()) {
            return;
        }

        movementThread = new Thread(() -> {
            while (running.getAsBoolean()) {
                try {
                    Thread.sleep(4); // 반복마다 4ms 대기 후 장애물과 캐릭터 상태 갱신함
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                synchronized (lock) {
                    // 정지 중에는 반복 확인 대신 대기함. wait 중에는 잠금이 풀려 통신 처리 가능함
                    while (running.getAsBoolean() && gameStarted && paused) {
                        try {
                            lock.wait();
                        } catch (InterruptedException e) {
                            // 서버 종료 시 대기를 끝내고 이동 스레드 종료함
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                    // 깨어난 뒤에도 실행 상태를 확인하여 종료 또는 로비 복귀 시 갱신 방지함
                    if (!running.getAsBoolean()) return;
                    if (!gameStarted) continue;
                    for (int i = 0; i < obstacles.size(); i++) {
                        Obstacle obs = obstacles.get(i);
                        obs.update();
                        broadcast.accept("OBSTACLE|" + i + "|" + obs.dx + "|" + obs.dy);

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
        log.accept("[충돌] " + logMsg);
        broadcast.accept("COLLISION|" + crashX + "|" + crashY);
        deathCount++;
        broadcast.accept("DEATH_COUNT|" + deathCount);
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
                log.accept("[열쇠 획득] " + stage + "단계 | 남은 열쇠 " + remainingKeys.size() + "개");
                broadcast.accept("KEY_COLLECTED|" + tile.x + "|" + tile.y);
            }

            if (GameMap.isGoal(stage, position)) {
                // 도착점에 있어도 현재 스테이지의 열쇠를 모두 모아야 통과 가능함
                if (!remainingKeys.isEmpty()) {
                    if (!GameMap.isGoal(stage, previous)) {
                        broadcast.accept("STATUS|열쇠를 모두 모아야 통과할 수 있습니다. 남은 열쇠 " + remainingKeys.size() + "개");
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
                    log.accept("[게임 클리어] " + stage + "/" + GameMap.LAST_STAGE
                            + " 완료 | 총 데스 " + deathCount + "회");
                    int rank = 0;
                    try {
                        rank = ranking.save(clearMillis, deathCount, gamePlayers);
                    } catch (IOException e) {
                        log.accept("[랭킹 저장 실패] " + e.getMessage());
                    }
                    broadcast.accept("GAME_CLEAR|" + deathCount + "|" + clearMillis + "|" + rank);
                    return;
                }
                stage++;
                remainingKeys = GameMap.createKeys(stage);
                obstacles = GameMap.createObstacles(stage);
                position = new CharacterPoint(GameMap.START_COLUMN, GameMap.START_ROW);
                log.accept("[스테이지 클리어] " + (stage - 1) + "/" + GameMap.LAST_STAGE
                        + " 완료 → " + stage + "스테이지 시작 | 누적 데스 " + deathCount + "회");
                broadcast.accept("STAGE|" + stage);
            }
            broadcastPosition();
        }
    }
}
