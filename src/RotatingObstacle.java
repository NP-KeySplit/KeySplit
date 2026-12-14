class RotatingObstacle extends Obstacle {
    private final double centerX;
    private final double centerY;
    private final double radius;
    private final double angularSpeed;
    private double angle = 0;

    RotatingObstacle(double centerX, double centerY, double radius, double angularSpeed) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.radius = radius;
        this.angularSpeed = angularSpeed;
    }

    @Override
    void update() {
        angle += angularSpeed;
        dx = Math.cos(angle) * radius;
        dy = Math.sin(angle) * radius;
    }

    // 클라이언트는 서버에서 받은 변위로 각도를 복원하여 같은 회전 위치 표시함
    private double currentAngle() {
        if (dx != 0.0 || dy != 0.0) {
            return Math.atan2(dy, dx);
        }
        return angle;
    }

    @Override
    int getPointCount() {
        return 4;
    }

    @Override
    double getPointX(int index) {
        // 중심 주위에 장애물 네 개를 90도 간격으로 배치함
        double ballAngle = currentAngle() + index * (Math.PI / 2.0);
        return centerX + Math.cos(ballAngle) * radius;
    }

    @Override
    double getPointY(int index) {
        // 중심 주위에 장애물 네 개를 90도 간격으로 배치함
        double ballAngle = currentAngle() + index * (Math.PI / 2.0);
        return centerY + Math.sin(ballAngle) * radius;
    }
}