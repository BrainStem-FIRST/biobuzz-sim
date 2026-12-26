package biobuzz.sim;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

public class Mechanisms {
    public double intakeWidthIn, rollerInPerSec, gateOpenBelow, flowerRampDownAbove, sensorBallVolts, sensorEmptyVolts;
    public double turretDegPerSec, turretFriction, turretServoSign, turretEncoderSign, turretEncoderRatio, turretServoAtZero, turretDegPerServoUnit;
    public double[] turretStopsDeg;
    public double launchHeightIn, launchSpeedPerTick, launchSpreadPercent, flywheelKeepsPerShot;
    public TreeMap<Double, Double> launchAngleDeg;
    public double pollenToTip, nectarWeight;
    public Camera limelight;

    public static class Camera {
        public int ballPipeline;
        public double forwardIn, leftIn, heightIn, pitchDeg;
        public double[] halfFovDeg;
    }

    public static Mechanisms load(File file) throws IOException {
        try (FileReader reader = new FileReader(file)) {
            return new Gson().fromJson(reader, Mechanisms.class);
        }
    }

    double launchAngle(double hood) {
        Map.Entry<Double, Double> low = launchAngleDeg.floorEntry(hood), high = launchAngleDeg.ceilingEntry(hood);
        if (low == null) return high.getValue();
        if (high == null || high.getKey().equals(low.getKey())) return low.getValue();
        return low.getValue() + (high.getValue() - low.getValue()) * (hood - low.getKey()) / (high.getKey() - low.getKey());
    }
}
