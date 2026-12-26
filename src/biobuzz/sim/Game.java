package biobuzz.sim;

import ftcsim.hardware.SimAnalogInput;
import ftcsim.hardware.SimHardware;
import ftcsim.physics.MotorState;
import ftcsim.physics.Pose2;
import ftcsim.physics.ServoState;
import ftcsim.physics.Units;
import ftcsim.physics.Vec2;
import ftcsim.physics.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.DoubleConsumer;

public final class Game implements DoubleConsumer {
    private static final double TICK = 0.005, GRAVITY = 386.1, WALL = 70.5, WALL_HEIGHT = 11.5;
    private static final double PIVOT_Z = 43.95, HIVE_Y = 12.75, CELL_FRONT = 21.46, CELL_BACK = 9.42, CELL_BOTTOM = -1.36, CELL_SHOULDER = 6.25, CELL_TOP = 12.64;
    private static final double COS = Math.cos(Math.toRadians(30)), SIN = 0.5;
    private static final double[][] FLOWERS = {{-69.7, -24}, {-24, 69.7}, {69.7, 24}, {24, -69.7}};
    private static final double[][] BLOCKS = {{-19.475, -24.73, 19.475, -23.27}, {-19.475, 23.27, 19.475, 24.73}, {-72, -26.95, -67.2, -21.05}, {-26.95, 67.2, -21.05, 72}, {67.2, 21.05, 72, 26.95}, {21.05, -72, 26.95, -67.2}};
    private static final double SPACING = 2.9, GATE = 9, SHOOTER = 11, MAX_HELD = 4;

    private final World world;
    private final Mechanisms m;
    private final BiConsumer<String, String> setHive;
    private final MotorState top, bottom, intake, transfer, turretEncoder;
    private final ServoState turretServo, hood, gate, ramp;
    private final Random random = new Random();
    private final List<Ball> balls = new ArrayList<>();
    private double elapsed, turretDeg, turretRate, flowerWait;
    private final double[] tipWait = new double[2];
    private int shots, scored;
    private final int[] tips = new int[2];

    public Game(World world, SimHardware hardware, Mechanisms mechanisms, BiConsumer<String, String> setHive) {
        this.world = world;
        this.m = mechanisms;
        this.setHive = setHive;
        top = hardware.motorState("top shooter");
        bottom = hardware.motorState("bottom shooter");
        intake = hardware.motorState("intake");
        transfer = hardware.motorState("transfer");
        turretEncoder = hardware.motorState("turret");
        turretServo = hardware.servoState("turretServo");
        hood = hardware.servoState("rightHood");
        gate = hardware.servoState("gate servo");
        ramp = hardware.servoState("rightFlowerRamp");
        ((SimAnalogInput) hardware.devices().get("intakeEntranceSensor")).setDerivedSource(() -> volts(-1, 1), "ball at the intake");
        ((SimAnalogInput) hardware.devices().get("intakeExitSensor")).setDerivedSource(() -> volts(GATE - 1, GATE + 1), "ball at the gate");
        reset();
        world.addStepListener(this);
    }

    public synchronized void reset() {
        balls.clear();
        for (int i = 0; i < 4; i++) {
            add(Ball.Type.POLLEN, Ball.Place.FLOOR, 70.4, -70.4 + 2.85 * i);
            add(Ball.Type.POLLEN, Ball.Place.FLOOR, -70.4, 70.4 - 2.85 * i);
            add(Ball.Type.POLLEN, Ball.Place.ROBOT, 0, 0).along = GATE - SPACING * i;
            for (int f = 0; f < 4; f++) add(Ball.Type.POLLEN, Ball.Place.FLOWER, FLOWERS[f][0], FLOWERS[f][1]).flower = f;
        }
        for (int i = 0; i < 8; i++) {
            add(Ball.Type.RED, i < 3 ? Ball.Place.RED_HIVE : Ball.Place.WITH_DRIVERS, 0, 0);
            add(Ball.Type.BLUE, i < 3 ? Ball.Place.BLUE_HIVE : Ball.Place.WITH_DRIVERS, 0, 0);
        }
        shots = scored = tips[0] = tips[1] = 0;
        tipWait[0] = tipWait[1] = turretDeg = turretRate = 0;
        setHive.accept("redHive", "audience");
        setHive.accept("blueHive", "scoring");
    }

    private Ball add(Ball.Type type, Ball.Place place, double x, double y) {
        Ball ball = new Ball(type, place, x, y);
        balls.add(ball);
        return ball;
    }

    public synchronized List<Ball> visible() {
        List<Ball> out = new ArrayList<>();
        for (Ball b : balls) if (b.place == Ball.Place.FLOOR || b.place == Ball.Place.AIR) out.add(b);
        return out;
    }

    private List<Ball> in(Ball.Place place) {
        List<Ball> out = new ArrayList<>();
        for (Ball b : balls) if (b.place == place) out.add(b);
        return out;
    }

    public synchronized int count(Ball.Place place) { return in(place).size(); }
    public int shots() { return shots; }
    public int scored() { return scored; }
    public int tips(boolean red) { return tips[red ? 0 : 1]; }

    private synchronized double volts(double from, double to) {
        for (Ball b : balls) if (b.place == Ball.Place.ROBOT && b.along > from && b.along < to) return m.sensorBallVolts;
        return m.sensorEmptyVolts;
    }

    @Override public void accept(double dt) {
        turret(dt);
        elapsed += dt;
        if (elapsed < TICK) return;
        elapsed = 0;
        synchronized (this) {
            Robot robot = new Robot();
            carry(robot);
            for (Ball b : balls) {
                if (b.place == Ball.Place.AIR) fly(b);
                else if (b.place == Ball.Place.FLOOR) roll(b, robot);
            }
            separate();
            hives();
        }
    }

    private void turret(double dt) {
        double power = m.turretServoSign * turretServo.omega() / (turretServo.maxRevPerSec * 2 * Math.PI);
        double speed = Math.signum(power) * Math.max(0, Math.abs(power) - m.turretFriction) / (1 - m.turretFriction) * m.turretDegPerSec;
        turretRate += (speed - turretRate) * Math.min(1, dt / 0.04);
        turretDeg += turretRate * dt;
        if (!turretServo.continuous) turretDeg = (turretServo.position() - m.turretServoAtZero) * m.turretDegPerServoUnit;
        else if (turretDeg < m.turretStopsDeg[0] || turretDeg > m.turretStopsDeg[1]) {
            turretDeg = Math.max(m.turretStopsDeg[0], Math.min(m.turretStopsDeg[1], turretDeg));
            turretRate = 0;
        }
        turretEncoder.setPhysicalAngle(m.turretEncoderSign * Math.toRadians(turretDeg) * m.turretEncoderRatio);
        turretEncoder.setPhysicalOmega(0);
    }

    private final class Robot {
        final double x, y, heading, cos, sin, vx, vy, half, side;

        Robot() {
            Pose2 pose = world.chassis.pose();
            Vec2 velocity = world.chassis.velocityField();
            x = Units.mToIn(pose.x);
            y = Units.mToIn(pose.y);
            heading = pose.heading;
            cos = Math.cos(heading);
            sin = Math.sin(heading);
            vx = Units.mToIn(velocity.x);
            vy = Units.mToIn(velocity.y);
            half = Units.mToIn(world.chassis.length) / 2;
            side = Units.mToIn(world.chassis.width) / 2;
        }

        double forward(double px, double py) { return (px - x) * cos + (py - y) * sin; }
        double left(double px, double py) { return (py - y) * cos - (px - x) * sin; }
    }

    private static double spin(MotorState motor) { return motor.physicalOmega() / motor.type.freeSpeedRadPerSec(); }

    private void carry(Robot robot) {
        double intakeSpeed = spin(intake) * m.rollerInPerSec, transferSpeed = spin(transfer) * m.rollerInPerSec;
        List<Ball> held = in(Ball.Place.ROBOT);
        held.sort(Comparator.comparingDouble((Ball b) -> -b.along));
        double limit = gate.position() < m.gateOpenBelow ? Double.MAX_VALUE : GATE;
        for (Ball b : held) {
            double before = b.along;
            b.along = Math.min(before + (before < SPACING ? intakeSpeed : transferSpeed) * TICK, Math.max(limit, before));
            limit = b.along - SPACING;
            if (b.along > SHOOTER) shoot(b, robot);
            else if (b.along < -1) {
                double out = robot.half + b.type.radius + 1;
                release(b, robot.x + robot.cos * out, robot.y + robot.sin * out, robot.vx + robot.cos * 25, robot.vy + robot.sin * 25);
            }
        }
        double last = held.isEmpty() ? Double.MAX_VALUE : held.get(held.size() - 1).along;
        if (held.size() >= MAX_HELD || last < SPACING || intakeSpeed < 2) return;
        for (Ball b : balls) {
            if (b.place != Ball.Place.FLOOR) continue;
            double forward = robot.forward(b.x, b.y), left = robot.left(b.x, b.y);
            if (forward < robot.half - 3 || forward > robot.half + b.type.radius + 0.5 || Math.abs(left) > m.intakeWidthIn / 2) continue;
            take(b);
            return;
        }
        flowerWait -= TICK;
        if (ramp.position() < m.flowerRampDownAbove || flowerWait > 0) return;
        for (Ball b : in(Ball.Place.FLOWER)) {
            double[] f = FLOWERS[b.flower];
            if (Math.abs(robot.forward(f[0], f[1])) > robot.half + 5 || Math.abs(robot.left(f[0], f[1])) > robot.side + 5) continue;
            take(b);
            flowerWait = 0.3;
            return;
        }
    }

    private static void take(Ball b) {
        b.place = Ball.Place.ROBOT;
        b.along = 0;
        b.vx = b.vy = b.vz = 0;
    }

    private static void release(Ball b, double x, double y, double vx, double vy) {
        b.place = Ball.Place.FLOOR;
        b.x = x;
        b.y = y;
        b.z = b.type.radius;
        b.vx = vx;
        b.vy = vy;
        b.vz = 0;
    }

    private void shoot(Ball b, Robot robot) {
        double ticks = (Math.abs(top.physicalOmega()) + Math.abs(bottom.physicalOmega())) / 2 / (2 * Math.PI) * top.type.ticksPerRev;
        double speed = ticks * m.launchSpeedPerTick * (1 + random.nextGaussian() * m.launchSpreadPercent / 100);
        double up = Math.toRadians(m.launchAngle(hood.position())), aim = robot.heading + Math.toRadians(turretDeg + random.nextGaussian() * m.launchSpreadPercent);
        b.place = Ball.Place.AIR;
        b.x = robot.x;
        b.y = robot.y;
        b.z = m.launchHeightIn;
        b.vx = robot.vx + speed * Math.cos(up) * Math.cos(aim);
        b.vy = robot.vy + speed * Math.cos(up) * Math.sin(aim);
        b.vz = speed * Math.sin(up);
        top.setPhysicalOmega(top.physicalOmega() * m.flywheelKeepsPerShot);
        bottom.setPhysicalOmega(bottom.physicalOmega() * m.flywheelKeepsPerShot);
        shots++;
    }

    private int upSide(int hive) { return "audience".equals(world.field.option(hive == 0 ? "redHive" : "blueHive")) ? 1 : -1; }

    private void fly(Ball b) {
        double lastX = b.x, lastZ = b.z;
        b.vz -= GRAVITY * TICK;
        b.x += b.vx * TICK;
        b.y += b.vy * TICK;
        b.z += b.vz * TICK;
        for (int hive = 0; hive < 2; hive++) {
            int side = upSide(hive);
            double along = side * b.x * COS + (b.z - PIVOT_Z) * SIN, above = -side * b.x * SIN + (b.z - PIVOT_Z) * COS;
            double across = Math.abs(b.y - (hive == 0 ? -HIVE_Y : HIVE_Y)), wide = above < CELL_SHOULDER ? 10 : 10 * (CELL_TOP - above) / (CELL_TOP - CELL_SHOULDER);
            if (along > CELL_FRONT || along < CELL_BACK || above < CELL_BOTTOM || above > CELL_TOP || across > wide) continue;
            boolean throughMouth = side * lastX * COS + (lastZ - PIVOT_Z) * SIN >= CELL_FRONT && across < wide - b.type.radius && above > CELL_BOTTOM + b.type.radius;
            if (throughMouth) {
                b.place = hive == 0 ? Ball.Place.RED_HIVE : Ball.Place.BLUE_HIVE;
                scored++;
                return;
            }
            b.vx *= -0.3;
            b.vy *= 0.5;
            b.x = lastX;
        }
        if (b.z < WALL_HEIGHT) walls(b);
        else if (Math.abs(b.x) > 73 || Math.abs(b.y) > 73) b.place = Ball.Place.OUT;
        if (b.z > b.type.radius) return;
        b.z = b.type.radius;
        b.vx *= 0.6;
        b.vy *= 0.6;
        b.vz *= -0.45;
        if (b.vz < 25) release(b, b.x, b.y, b.vx, b.vy);
    }

    private static void walls(Ball b) {
        double limit = WALL + 1.4 - b.type.radius;
        if (Math.abs(b.x) > limit) {
            b.x = Math.copySign(limit, b.x);
            b.vx *= -0.3;
        }
        if (Math.abs(b.y) > limit) {
            b.y = Math.copySign(limit, b.y);
            b.vy *= -0.3;
        }
    }

    private void roll(Ball b, Robot robot) {
        double speed = Math.hypot(b.vx, b.vy), keep = speed < 0.2 ? 0 : Math.max(0, 1 - 18 * TICK / speed);
        b.vx *= keep;
        b.vy *= keep;
        b.x += b.vx * TICK;
        b.y += b.vy * TICK;
        double r = b.type.radius;
        for (double[] block : BLOCKS) {
            double px = Math.max(block[0], Math.min(block[2], b.x)), py = Math.max(block[1], Math.min(block[3], b.y)), dx = b.x - px, dy = b.y - py, gap = Math.hypot(dx, dy);
            if (gap >= r) continue;
            if (gap < 1e-6) { b.y += b.y > (block[1] + block[3]) / 2 ? r : -r; continue; }
            b.x = px + dx / gap * r;
            b.y = py + dy / gap * r;
            b.vx *= -0.3;
            b.vy *= -0.3;
        }
        double forward = robot.forward(b.x, b.y), left = robot.left(b.x, b.y), deepX = robot.half + r - Math.abs(forward), deepY = robot.side + r - Math.abs(left);
        if (deepX > 0 && deepY > 0) {
            if (deepX < deepY) forward += Math.copySign(deepX, forward);
            else left += Math.copySign(deepY, left);
            b.x = robot.x + forward * robot.cos - left * robot.sin;
            b.y = robot.y + forward * robot.sin + left * robot.cos;
            b.vx = robot.vx;
            b.vy = robot.vy;
        }
        walls(b);
    }

    private void separate() {
        List<Ball> floor = in(Ball.Place.FLOOR);
        for (int i = 0; i < floor.size(); i++) for (int j = i + 1; j < floor.size(); j++) {
            Ball a = floor.get(i), b = floor.get(j);
            double dx = b.x - a.x, dy = b.y - a.y, gap = Math.hypot(dx, dy), need = a.type.radius + b.type.radius;
            if (gap >= need) continue;
            if (gap < 1e-6) { dx = 1; dy = 0; gap = 1; }
            double push = (need - Math.hypot(b.x - a.x, b.y - a.y)) / 2 / gap;
            a.x -= dx * push;
            a.y -= dy * push;
            b.x += dx * push;
            b.y += dy * push;
            walls(a);
            walls(b);
        }
    }

    private void hives() {
        for (int hive = 0; hive < 2; hive++) {
            Ball.Place place = hive == 0 ? Ball.Place.RED_HIVE : Ball.Place.BLUE_HIVE;
            List<Ball> inside = in(place);
            double weight = 0;
            for (Ball b : inside) weight += b.type == Ball.Type.POLLEN ? 1 : m.nectarWeight;
            tipWait[hive] = weight >= m.pollenToTip ? tipWait[hive] + TICK : 0;
            if (tipWait[hive] < 0.4) continue;
            tipWait[hive] = 0;
            int side = upSide(hive);
            for (Ball b : inside) {
                b.place = Ball.Place.AIR;
                b.x = side * 22;
                b.y = (hive == 0 ? -HIVE_Y : HIVE_Y) + (random.nextDouble() - 0.5) * 16;
                b.z = 30;
                b.vx = side * (10 + random.nextDouble() * 30);
                b.vy = (random.nextDouble() - 0.5) * 30;
                b.vz = 0;
            }
            tips[hive]++;
            setHive.accept(hive == 0 ? "redHive" : "blueHive", side > 0 ? "scoring" : "audience");
            for (Ball b : in(Ball.Place.WITH_DRIVERS)) {
                if (b.type != (hive == 0 ? Ball.Type.RED : Ball.Type.BLUE)) continue;
                release(b, hive == 0 ? -36 : 36, hive == 0 ? -66 : 66, 0, 0);
                break;
            }
        }
    }

    public void continuousTurret(boolean continuous) { turretServo.continuous = continuous; }
}
