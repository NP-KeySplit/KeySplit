class MovingObstacle extends Obstacle {
    private final double baseX;
    private final double baseY;
    private final double rangeX;
    private final double rangeY;
    private final double speed;
    private double phase = 0;

    MovingObstacle(double baseX, double baseY, double rangeX, double rangeY, double speed) {
        this.baseX = baseX;
        this.baseY = baseY;
        this.rangeX = rangeX;
        this.rangeY = rangeY;
        this.speed = speed;
    }

    @Override
    void update() {
        phase += speed;
        double wave = Math.sin(phase);
        dx = wave * rangeX;
        dy = wave * rangeY;
    }

    @Override
    int getPointCount() {
        return 1;
    }

    @Override
    double getPointX(int index) {
        return baseX + dx;
    }

    @Override
    double getPointY(int index) {
        return baseY + dy;
    }
}