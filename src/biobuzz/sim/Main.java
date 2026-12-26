package biobuzz.sim;

import com.acmerobotics.dashboard.DashboardCore;
import com.acmerobotics.dashboard.FtcDashboard;
import com.acmerobotics.dashboard.RobotStatus;
import com.acmerobotics.dashboard.config.Config;
import com.acmerobotics.dashboard.config.reflection.ReflectionConfig;
import com.acmerobotics.dashboard.telemetry.TelemetryPacket;
import com.acmerobotics.roadrunner.Pose2d;
import com.google.gson.Gson;
import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.hardware.limelightvision.BallLimelight;
import com.qualcomm.robotcore.eventloop.opmode.Disabled;
import com.qualcomm.robotcore.eventloop.opmode.SimOpModeRunner;

import org.firstinspires.ftc.robotcore.internal.opmode.OpModeMeta;
import org.firstinspires.ftc.teamcode.utils.misc.DashboardServer;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ftcsim.Simulator;
import ftcsim.bridge.DashboardBridge;
import ftcsim.physics.Pose2;
import ftcsim.physics.Units;
import ftcsim.runner.OpModeEntry;
import ftcsim.teamcode.TeamCode;
import ftcsim.web.WebServer;

public final class Main implements DashboardServer.Robot {
    private static final PrintStream OUT = System.out;

    private final Simulator sim;
    private final DashboardCore core;
    private final Game game;
    private final DashboardServer server;
    private Set<String> configNames = new HashSet<>();

    public static void main(String[] args) throws Exception {
        int port = Integer.getInteger("sim.port", 8395);
        new ServerSocket(port).close();
        android.content.res.Resources.setStringResolver(ftcsim.generated.ResourceNames::string);
        new Main(port, Integer.getInteger("sim.drivePort", 8394));
        Thread.currentThread().join();
    }

    private Main(int port, int drivePort) throws Exception {
        File home = new File(System.getProperty("ftcsim.home"));
        Simulator.Options options = new Simulator.Options();
        options.repo = new File(System.getProperty("ftcsim.repo"));
        options.config = new File(home, "robot.json");
        options.dataDir = new File(System.getProperty("sim.data", new File(home, "data").getPath()));
        options.port = drivePort;
        options.openBrowser = false;
        sim = new Simulator(options);
        sim.start();
        Mechanisms mechanisms = Mechanisms.load(new File(home, "mechanisms.json"));
        game = new Game(sim.world(), sim.hardware(), mechanisms, this::setHive);
        sim.hardware().hardwareMap.put("limelight", new BallLimelight("limelight", sim.world(), game, mechanisms.limelight));

        FtcDashboard.getInstance().setTelemetryTransmissionInterval(50);
        Field coreField = FtcDashboard.class.getDeclaredField("core");
        coreField.setAccessible(true);
        core = (DashboardCore) coreField.get(FtcDashboard.getInstance());
        server = new DashboardServer(port, new android.app.Activity(), core, this);
        TeamCode team = sim.teamCode();
        boolean linked = Files.readString(new File(options.repo, "TeamCode/build.gradle").toPath()).contains("biobuzz-dashboard");
        team.addListener(this::loaded);
        if (linked) {
            team.repo().sourceRoots.add(new File(System.getProperty("dashboard.java")));
            team.build();
        } else if (team.current() != null) loaded(team.current());
        sim.runner().addStateListener(this::changed);
        server.start();
        Thread sender = new Thread(this::sendGame, "game");
        sender.setDaemon(true);
        sender.start();
        String drive = "http://localhost:" + sim.web().port() + "/";
        OUT.println("The simulated robot is on port " + port + ". Drive it at " + drive);
        if (!"false".equals(System.getProperty("sim.open"))) open(drive);
    }

    private static void open(String page) {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        try {
            new ProcessBuilder(os.contains("mac") ? List.of("open", page) : os.contains("win") ? List.of("cmd", "/c", "start", page) : List.of("xdg-open", page)).start();
        } catch (IOException ignored) {
        }
    }

    private void setHive(String key, String value) {
        try {
            Method message = Simulator.class.getDeclaredMethod("onMessage", WebServer.Client.class, String.class);
            message.setAccessible(true);
            message.invoke(sim, null, new Gson().toJson(Map.of("type", "sim.field", "key", key, "value", value)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This version of FTCSim is not supported", e);
        }
    }

    private void loaded(TeamCode.Build build) {
        if (build.compileResult != null && !build.compileResult.success) return;
        core.withConfigRoot(root -> {
            for (String name : configNames) root.removeVariable(name);
            configNames = new HashSet<>();
            for (Class<?> type : build.allClasses) {
                Config config = type.getAnnotation(Config.class);
                if (config == null || type.isAnnotationPresent(Disabled.class)) continue;
                String name = config.value().isEmpty() ? type.getSimpleName() : config.value();
                root.putVariable(name, ReflectionConfig.createVariableFromClass(type));
                configNames.add(name);
            }
        });
        core.updateConfig();
        game.continuousTurret(usesContinuousTurret());
    }

    private boolean usesContinuousTurret() {
        for (File file : sim.teamCode().sourceFiles()) if (file.getName().equals("ShootingSystem.java")) try {
            return Files.readString(file.toPath()).contains("new CrServoTurret(");
        } catch (IOException ignored) {
        }
        return false;
    }

    private OpModeEntry find(String name) {
        for (OpModeEntry entry : sim.teamCode().current().opModes) if (entry.name.equals(name)) return entry;
        return null;
    }

    @Override public List<OpModeMeta> opModes() {
        List<OpModeMeta> out = new ArrayList<>();
        try {
            while (sim.teamCode().current() == null || sim.teamCode().isBuilding()) Thread.sleep(100);
        } catch (InterruptedException e) {
            return out;
        }
        for (OpModeEntry entry : sim.teamCode().current().opModes)
            if (!entry.disabled) out.add(new OpModeMeta.Builder().setName(entry.name).setGroup(entry.group).setFlavor(entry.flavor == OpModeEntry.Flavor.AUTONOMOUS ? OpModeMeta.Flavor.AUTONOMOUS : OpModeMeta.Flavor.TELEOP).build());
        return out;
    }

    @Override public RobotStatus status() {
        SimOpModeRunner.State state = sim.runner().state();
        boolean on = state == SimOpModeRunner.State.INIT || state == SimOpModeRunner.State.RUNNING;
        String error = sim.runner().error();
        return new RobotStatus(core.enabled, true, on ? sim.runner().entry().name : "$Stop$Robot$",
                on ? state == SimOpModeRunner.State.INIT ? RobotStatus.OpModeStatus.INIT : RobotStatus.OpModeStatus.RUNNING : RobotStatus.OpModeStatus.STOPPED,
                "", error == null ? "" : error, sim.world().battery.volts());
    }

    @Override public void init(String name) {
        OpModeEntry entry = find(name);
        if (entry != null) new Thread(() -> sim.runner().init(entry)).start();
    }

    @Override public void start() { sim.runner().start(); }

    @Override public void stop() { new Thread(sim.runner()::stop).start(); }

    private static Pose2 onField(Pose2d code) {
        return new Pose2(Units.inToM(code.position.y), Units.inToM(-code.position.x), code.heading.toDouble() - Math.PI / 2);
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (NoSuchFieldException ignored) {
        }
        return null;
    }

    private void placeRobot() {
        SimOpModeRunner runner = sim.runner();
        boolean starting = runner.state() == SimOpModeRunner.State.INIT || runner.state() == SimOpModeRunner.State.RUNNING && runner.secondsInState() < 0.5;
        if (!starting || runner.activeOpMode() == null) return;
        try {
            Object robot = field(runner.activeOpMode(), "robot"), drive = robot == null ? null : field(robot, "drive");
            if (drive == null) return;
            Pose2 now = sim.world().chassis.pose(), wanted = onField((Pose2d) drive.getClass().getMethod("getPose").invoke(drive));
            if (Math.hypot(now.x - wanted.x, now.y - wanted.y) > 0.02 || Math.abs(Pose2.normalize(now.heading - wanted.heading)) > 0.03) moveRobot(wanted);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private void moveRobot(Pose2 pose) {
        if (!(sim.hardware().devices().get("pinpoint") instanceof GoBildaPinpointDriver pinpoint)) {
            sim.world().chassis.setPose(pose);
            return;
        }
        synchronized (pinpoint) {
            double heading = pinpoint.getHeading(AngleUnit.RADIANS);
            sim.world().chassis.setPose(pose);
            pinpoint.setHeading(heading, AngleUnit.RADIANS);
        }
    }

    private volatile OpModeEntry lastEntry;

    private void changed(SimOpModeRunner.State state) {
        if (state == SimOpModeRunner.State.INIT) lastEntry = sim.runner().entry();
        if (state == SimOpModeRunner.State.INIT && sim.runner().entry().flavor == OpModeEntry.Flavor.AUTONOMOUS) game.reset();
        if (state == SimOpModeRunner.State.IDLE) markLogs();
        new Thread(server::sendStatus).start();
    }

    private void markLogs() {
        File[] logs = new File(android.os.Environment.getExternalStorageDirectory(), "FIRST/logs").listFiles((dir, name) -> name.endsWith(".csv"));
        if (logs != null) for (File log : logs) try {
            String text = Files.readString(log.toPath(), StandardCharsets.UTF_8);
            int at = text.indexOf(" opmode=");
            if (at < 0 || at > 300 || text.startsWith("SIM ", at + 8)) continue;
            int end = text.indexOf(" file=", at);
            String name = lastEntry != null && lastEntry.flavor == OpModeEntry.Flavor.AUTONOMOUS && end > 0 ? lastEntry.name : text.substring(at + 8, Math.max(end, at + 8));
            Files.writeString(log.toPath(), text.substring(0, at + 8) + "SIM " + name + text.substring(Math.max(end, at + 8)));
            keep(log);
        } catch (IOException ignored) {
        }
    }

    private static void keep(File log) throws IOException {
        if (System.getProperty("sim.data") != null) return;
        File folder = new File(System.getenv().getOrDefault("LOGS_DIR", System.getProperty("user.home") + "/BioBuzzLogs"));
        Files.createDirectories(folder.toPath());
        Files.copy(log.toPath(), new File(folder, log.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private void sendGame() {
        while (true) try {
            Thread.sleep(50);
            placeRobot();
            StringBuilder text = new StringBuilder();
            List<Map<String, Object>> drawing = new ArrayList<>();
            for (Ball ball : game.visible()) {
                text.append(ball.type.name().charAt(0)).append(String.format(Locale.US, "%.1f,%.1f ", -ball.y(), ball.x()));
                drawing.add(Map.of("op", "fill", "c", ball.type == Ball.Type.POLLEN ? "#f5c400" : ball.type == Ball.Type.RED ? "#dc2828" : "#285adc"));
                drawing.add(Map.of("op", "circle", "x", ball.x(), "y", ball.y(), "r", ball.type.radius, "stroke", false));
            }
            DashboardBridge.dashboardDrawing(drawing);
            if (core.clientCount() == 0) continue;
            TelemetryPacket packet = new TelemetryPacket(false);
            packet.put("sim balls", text.toString().trim());
            packet.put("sim balls in robot", game.count(Ball.Place.ROBOT));
            packet.put("sim shots", game.shots());
            packet.put("sim scored", game.scored());
            packet.put("sim red tips", game.tips(true));
            packet.put("sim blue tips", game.tips(false));
            core.sendTelemetryPacket(packet);
        } catch (InterruptedException e) {
            return;
        }
    }
}
