package biobuzz.sim;

public final class Ball {
    public enum Type {
        POLLEN("yellow_pollen", 1.4), RED("red_nectar", 1.81), BLUE("blue_nectar", 1.81);

        public final String name;
        public final double radius;

        Type(String name, double radius) {
            this.name = name;
            this.radius = radius;
        }
    }

    public enum Place { FLOOR, AIR, ROBOT, RED_HIVE, BLUE_HIVE, FLOWER, WITH_DRIVERS, OUT }

    public final Type type;
    Place place;
    double x, y, z, vx, vy, vz;
    double along;
    int flower;

    Ball(Type type, Place place, double x, double y) {
        this.type = type;
        this.place = place;
        this.x = x;
        this.y = y;
        z = type.radius;
    }

    public double x() { return x; }
    public double y() { return y; }
    public Place place() { return place; }
}
