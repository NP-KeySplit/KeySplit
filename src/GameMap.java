import java.awt.Point;

final class GameMap {
    static final int START_COLUMN = 2;
    static final int START_ROW = 2;
    static final int LAST_STAGE = 5;

    private static final double MARGIN = 0.15; //  캐릭터 히트박스 작게 조정
    // #은 벽, .은 바닥, G는 도착점이다.
    private static final String[] TILES = {
            "##############################",
            "##############################",
            "##..........##..............##",
            "##..........##..............##",
            "##..######..##..##########..##",
            "##..######..##..##########..##",
            "##......##......##......##..##",
            "##......##......##......##..##",
            "######..##########..##..##..##",
            "######..##########..##..##..##",
            "##..................##......##",
            "##..................##.....G##",
            "##############################",
            "##############################"
    };

    static final int ROWS = TILES.length;
    static final int COLUMNS = TILES[0].length();

    private GameMap() {
    }

    static char tileAt(int column, int row) {
        return TILES[row].charAt(column);
    }

    static boolean isGoal(CharacterPoint position) {
        int column = (int) (position.x + 0.5);
        int row = (int) (position.y + 0.5);
        return tileAt(column, row) == 'G';
    }

    static CharacterPoint move(CharacterPoint position, char key) {
        double nextX = position.x;
        double nextY = position.y;
        double step = 0.2;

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

        // 소수점 두번째까지 살리고 나머지 정리 (1.2000000000000002 -> 1.2)
        nextX = Math.round(nextX * 100.0) / 100.0;
        nextY = Math.round(nextY * 100.0) / 100.0;

        if (isBlocked(nextX, nextY)) {
            return new CharacterPoint(START_COLUMN, START_ROW); // 벽에 닿으면 시작 위치로 즉시 복귀
        }

        return new CharacterPoint(nextX, nextY);
    }

    private static boolean isBlocked(double x, double y) {
        double left = x + MARGIN;
        double right = x + 1.0 - MARGIN;
        double top = y + MARGIN;
        double bottom = y + 1.0 - MARGIN;

        if (left < 0 || right >= COLUMNS || top < 0 || bottom >= ROWS) {
            return true;
        }

        return tileAt((int) left, (int) top) == '#'
                || tileAt((int) right, (int) top) == '#'
                || tileAt((int) left, (int) bottom) == '#'
                || tileAt((int) right, (int) bottom) == '#';
    }
}
