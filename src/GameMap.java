import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

final class GameMap {
    static final int START_COLUMN = 0;
    static final int START_ROW = 2;
    static final int LAST_STAGE = 5;

    static final double MARGIN = 0.25; //  캐릭터 히트박스 작게 조정
    // #은 벽, .은 바닥, G는 도착점, K는 열쇠 위치를 나타냄
    private static final String[][] STAGES = {
            // Stage 1
            {
                    "##############################",
                    "##############################",
                    "............##..............##",
                    "............##..............##",
                    "##..######..##..##########..##",
                    "##..######..##..##########..##",
                    "##......##......##......##..##",
                    "##......##......##......##..##",
                    "######..##########..##..##..##",
                    "######..##########..##..##..##",
                    "##K.................##.......G",
                    "##..................##.......G",
                    "##############################",
                    "##############################"
            },
            // Stage 2
            {
                    "##############################",
                    "#.....#......................#",
                    "......#......................#",
                    "......#..##################..#",
                    "####..#..#................#..#",
                    "#.....#..#................#..#",
                    "#..####..#..############..#..#",
                    "#........#..#..........#..#..#",
                    "#........#..#..######..#..#..#",
                    "#######..#..#..#..........#..#",
                    "#........#..#..#.K........#..G",
                    "#.K.........#..############..G",
                    "#...........#................#",
                    "##############################"
            },
            // Stage 3
            {
                    "##############################",
                    "#........#...............#...#",
                    ".........#...............#.K.#",
                    ".........#..##.......##..#...#",
                    "#####....#..##.......##..#...#",
                    "#............................#",
                    "#.....##......#####......##..#",
                    "#.....##......#####......##..#",
                    "#............................#",
                    "#........#..##.......##..#####",
                    "#........#..##.......##......G",
                    "#..K.....#...................G",
                    "#........#...................#",
                    "##############################"
            },
            // Stage 4
            {
                    "##############################",
                    ".....##......................#",
                    ".....##.....................K#",
                    "#....##....##....##....##....#",
                    "#....##....##....##....##....#",
                    "#..........##....##.K........#",
                    "#..........##....##..........#",
                    "#############..####....#######",
                    "#########......####..........#",
                    "#..............####..........#",
                    "#............######....##....G",
                    "#............##..............G",
                    "#.K..........##.K............#",
                    "##############################"
            },
            // Stage 5
            {
                    "##############################",
                    "......#.K................#.K.#",
                    "......#..................#...#",
                    "####..#..###....###......#.###",
                    "#.....#......................#",
                    "#.#####..##.K####..##........#",
                    "#.....#......................#",
                    "####..#..##..####K.##........#",
                    "#.....#......................#",
                    "#..####..###....###......#####",
                    "#.....#..................#...G",
                    "#K.#.....................#...G",
                    "#..#..........##.............#",
                    "##############################"
            }

    };

    static final int ROWS = STAGES[0].length;
    static final int COLUMNS = STAGES[0][0].length();

    private GameMap() {
    }

    static char tileAt(int stage, int column, int row) {
        return STAGES[stage - 1][row].charAt(column);
    }

    static boolean isGoal(int stage, CharacterPoint position) {
        int column = (int) (position.x + 0.5);
        int row = (int) (position.y + 0.5);
        return tileAt(stage, column, row) == 'G';
    }

    // 맵의 K 위치를 새 목록으로 만들어 시작 및 사망 시 열쇠 상태 초기화함
    static List<Point> createKeys(int stage) {
        List<Point> keys = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                if (tileAt(stage, column, row) == 'K') {
                    keys.add(new Point(column, row));
                }
            }
        }
        return keys;
    }

    static CharacterPoint move(int stage, CharacterPoint position, char key) {
        double nextX = position.x;
        double nextY = position.y;
        double step = 0.01;

        switch (key) {
            case 'W':
                nextY -= step;
                break;
            case 'A':
                nextX -= step;
                break;
            case 'S':
                nextY += step;
                break;
            case 'D':
                nextX += step;
                break;
            default:
                return position;
        }


        if (isBlocked(stage, nextX, nextY)) {
            return new CharacterPoint(START_COLUMN, START_ROW);
        }

        return new CharacterPoint(nextX, nextY);
    }

    // 여백을 적용한 충돌 영역의 네 모서리로 벽과 맵 경계 검사함
    private static boolean isBlocked(int stage, double x, double y) {
        double left = x + MARGIN;
        double right = x + 1.0 - MARGIN;
        double top = y + MARGIN;
        double bottom = y + 1.0 - MARGIN;

        if (left < 0 || right >= COLUMNS || top < 0 || bottom >= ROWS) {
            return true;
        }

        return tileAt(stage, (int) left, (int) top) == '#'
                || tileAt(stage, (int) right, (int) top) == '#'
                || tileAt(stage, (int) left, (int) bottom) == '#'
                || tileAt(stage, (int) right, (int) bottom) == '#';
    }
    static List<Obstacle> createObstacles(int stage) {
        List<Obstacle> list = new ArrayList<>();
        switch (stage) {
            case 1:
                break;
            case 2:
                list.add(new RotatingObstacle(9, 2, 2, 0.005));
                list.add(new RotatingObstacle(27, 2, 2, 0.01));

                list.add(new RotatingObstacle(3, 6, 3, 0.005));
                list.add(new RotatingObstacle(14, 6, 2, 0.005));


                list.add(new MovingObstacle(18, 2, 4.0, 0.0, 0.02));
                break;
            case 3:
                list.add(new RotatingObstacle(6.5, 6, 2, 0.008));
                list.add(new RotatingObstacle(21.5, 6.5, 1.5, 0.008));


                list.add(new MovingObstacle(14, 5, 3, 0.0, 0.02));
                list.add(new MovingObstacle(28, 11, 0.0, 1, 0.01));
                break;
            case 4:
                list.add(new MovingObstacle(26, 4.5, 2.0, 0.0, 0.008));
                list.add(new MovingObstacle(20, 3.7, 2.7, 0.0, 0.03));
                list.add(new MovingObstacle(20, 5.7, 2.7, 2.7, 0.008));
                list.add(new MovingObstacle(20, 5.7, -2.7, -2.7, 0.008));
                list.add(new MovingObstacle(27, 10, 1.5, 1.5, 0.008));
                list.add(new MovingObstacle(13.5, 4, 0.0, 2, 0.007));

                list.add(new RotatingObstacle(6.5, 6, 5, 0.004));
                list.add(new RotatingObstacle(6.5, 6, 3, 0.004));
                break;
            case 5:
                list.add(new MovingObstacle(4, 6, 0.0, 5.5, 0.004));

                list.add(new RotatingObstacle(15, 6, 5, 0.004));
                list.add(new RotatingObstacle(15, 6, 3, 0.004));
                list.add(new RotatingObstacle(21.5, 10, 2, 0.004));
                list.add(new RotatingObstacle(26.4, 6, 3, 0.004));
                break;
        }
        return list;
    }
}
