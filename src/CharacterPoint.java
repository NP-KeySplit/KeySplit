// 캐릭터 이동 좌표 실수형태로 생성
final class CharacterPoint {
    final double x;
    final double y;

    CharacterPoint(double x, double y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CharacterPoint)) return false;
        CharacterPoint other = (CharacterPoint) obj;
        return Double.compare(other.x, x) == 0
                && Double.compare(other.y, y) == 0;
    }
}