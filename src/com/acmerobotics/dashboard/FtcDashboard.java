package com.acmerobotics.dashboard;

import android.content.Context;

import com.acmerobotics.dashboard.config.ValueProvider;
import com.acmerobotics.dashboard.telemetry.TelemetryPacket;

import org.firstinspires.ftc.robotcore.external.Func;
import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.stream.CameraStreamSource;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public class FtcDashboard {
    private static final FtcDashboard INSTANCE = new FtcDashboard();

    private final DashboardCore core = new DashboardCore();
    private final Telemetry telemetry = (Telemetry) Proxy.newProxyInstance(FtcDashboard.class.getClassLoader(), new Class<?>[]{Telemetry.class}, new PacketTelemetry());

    private FtcDashboard() { core.enabled = true; }

    public static FtcDashboard getInstance() { return INSTANCE; }
    public static void start(Context context) {}
    public static void stop(Context context) {}
    public static void suppressOpMode() {}

    public boolean isEnabled() { return core.enabled; }
    public void sendTelemetryPacket(TelemetryPacket packet) { core.sendTelemetryPacket(packet); }
    public void clearTelemetry() { core.clearTelemetry(); }
    public Telemetry getTelemetry() { return telemetry; }
    public int getTelemetryTransmissionInterval() { return core.getTelemetryTransmissionInterval(); }
    public void setTelemetryTransmissionInterval(int ms) { core.setTelemetryTransmissionInterval(ms); }
    public void updateConfig() { core.updateConfig(); }
    public void withConfigRoot(CustomVariableConsumer consumer) { core.withConfigRoot(consumer); }
    public <T> void addConfigVariable(String category, String name, ValueProvider<T> provider) { core.addConfigVariable(category, name, provider); }
    public <T> void addConfigVariable(String category, String name, ValueProvider<T> provider, boolean autoRemove) { core.addConfigVariable(category, name, provider); }
    public void removeConfigVariable(String category, String name) { core.removeConfigVariable(category, name); }
    public void startCameraStream(CameraStreamSource source, double maxFps) {}
    public void stopCameraStream() {}
    public int getImageQuality() { return 50; }
    public void setImageQuality(int quality) {}

    private class PacketTelemetry implements InvocationHandler {
        private TelemetryPacket packet = new TelemetryPacket();

        private Object value(Object[] args) {
            Object last = args[args.length - 1];
            if (last instanceof Func) last = ((Func<?>) last).value();
            if (args.length < 3) return last;
            return String.format((String) args[1], last instanceof Object[] ? (Object[]) last : new Object[]{last});
        }

        @Override public synchronized Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "addData": packet.put((String) args[0], value(args)); break;
                case "addLine": if (args != null) packet.addLine((String) args[0]); break;
                case "clear": case "clearAll": packet = new TelemetryPacket(); break;
                case "update": sendTelemetryPacket(packet); packet = new TelemetryPacket(); return true;
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return "FtcDashboard telemetry";
            }
            Class<?> type = method.getReturnType();
            if (type == boolean.class) return false;
            if (type == int.class) return getTelemetryTransmissionInterval();
            if (type == String.class) return "";
            return type.isInterface() && type.getEnclosingClass() == Telemetry.class ? Proxy.newProxyInstance(FtcDashboard.class.getClassLoader(), new Class<?>[]{type}, this) : null;
        }
    }
}
