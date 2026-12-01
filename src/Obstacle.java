abstract class Obstacle {
    protected static final double HIT_THRESHOLD = 0.55;

    double dx = 0;
    double dy = 0;

    abstract void update();

    abstract int getPointCount();

    abstract double getPointX(int index);

    abstract double getPointY(int index);

    boolean isHit(CharacterPoint player) {
        int count = getPointCount();
        for (int i = 0; i < count; i++) {
            if (Math.abs(player.x - getPointX(i)) < HIT_THRESHOLD
                    && Math.abs(player.y - getPointY(i)) < HIT_THRESHOLD) {
                return true;
            }
        }
        return false;
    }
}