import java.awt.Point;

final class GameMap {
    static final int START_COLUMN = 1;
    static final int START_ROW = 1;

    // #은 벽, .은 바닥, G는 도착점이다.
    private static final String[] TILES = {
            "###############",
            "#.....#.......#",
            "#.###.#.#####.#",
            "#...#...#...#.#",
            "###.#####.#.#.#",
            "#.........#..G#",
            "###############"
    };

    static final int ROWS = TILES.length;
    static final int COLUMNS = TILES[0].length();

    private GameMap() {
    }

    static char tileAt(int column, int row) {
        return TILES[row].charAt(column);
    }

    static Point move(Point position, char key) {
        int column = position.x;
        int row = position.y;
        switch (key) {
            case 'W':
                row--;
                break;
            case 'A':
                column--;
                break;
            case 'S':
                row++;
                break;
            case 'D':
                column++;
                break;
            default:
                return position;
        }

        if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS
                || tileAt(column, row) == '#') {
            return position;
        }
        return new Point(column, row);
    }
}
