abstract class Obstacle {
    protected static final double HIT_THRESHOLD = 0.4;

    double dx = 0;
    double dy = 0;

    abstract void update();

    abstract int getPointCount();

    abstract double getPointX(int index);

    abstract double getPointY(int index);

    // 장애물의 각 점과 캐릭터의 가로·세로 거리가 모두 임계값 이내인지 검사함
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