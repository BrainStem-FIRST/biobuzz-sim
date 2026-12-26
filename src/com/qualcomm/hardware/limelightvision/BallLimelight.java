package com.qualcomm.hardware.limelightvision;

import biobuzz.sim.Ball;
import biobuzz.sim.Game;
import biobuzz.sim.Mechanisms;
import ftcsim.physics.Pose2;
import ftcsim.physics.Units;
import ftcsim.physics.World;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Random;

public class BallLimelight extends Limelight3A {
    private static final long FRAME_NANOS = 33_000_000L;

    private final World world;
    private final Game game;
    private final Mechanisms.Camera camera;
    private final Random random = new Random();
    private int pipeline;
    private long lastFrame;
    private LLResult latest;

    public BallLimelight(String name, World world, Game game, Mechanisms.Camera camera) {
        super(name, world.chassis, () -> world.field, () -> 0);
        this.world = world;
        this.game = game;
        this.camera = camera;
        configureMount(camera.forwardIn, camera.leftIn, camera.heightIn, 0, -camera.pitchDeg);
    }

    @Override public boolean pipelineSwitch(int index) {
        if (!super.pipelineSwitch(index)) return false;
        pipeline = index;
        return true;
    }

    @Override public synchronized LLResult getLatestResult() {
        if (pipeline != camera.ballPipeline) return super.getLatestResult();
        long now = System.nanoTime();
        if (!isRunning() || now - lastFrame < FRAME_NANOS) return latest;
        lastFrame = now;
        try {
            latest = LLResult.parse(frame());
            latest.setControlHubTimeStamp(System.currentTimeMillis());
        } catch (JSONException e) {
            latest = null;
        }
        return latest;
    }

    private JSONObject frame() throws JSONException {
        Pose2 pose = world.chassis.pose();
        double x = Units.mToIn(pose.x), y = Units.mToIn(pose.y), cos = Math.cos(pose.heading), sin = Math.sin(pose.heading);
        double down = Math.toRadians(camera.pitchDeg), cosP = Math.cos(down), sinP = Math.sin(down);
        JSONArray seen = new JSONArray();
        for (Ball ball : game.visible()) {
            if (ball.place() != Ball.Place.FLOOR) continue;
            double dx = ball.x() - x, dy = ball.y() - y;
            double forward = dx * cos + dy * sin - camera.forwardIn, left = dy * cos - dx * sin - camera.leftIn, up = ball.type.radius - camera.heightIn;
            double depth = cosP * forward - sinP * up, height = sinP * forward + cosP * up;
            if (depth < 1) continue;
            double tx = Math.toDegrees(Math.atan2(-left, depth)) + random.nextGaussian() * 0.2, ty = Math.toDegrees(Math.atan2(height, depth)) + random.nextGaussian() * 0.2;
            if (Math.abs(tx) > camera.halfFovDeg[0] || Math.abs(ty) > camera.halfFovDeg[1]) continue;
            double size = Math.toDegrees(Math.atan2(ball.type.radius, depth));
            double area = 100 * Math.PI * size * size / (4 * camera.halfFovDeg[0] * camera.halfFovDeg[1]);
            seen.put(new JSONObject().put("class", ball.type.name).put("classID", ball.type.ordinal()).put("conf", 0.9).put("ta", area)
                    .put("tx", tx).put("ty", ty).put("tx_nocross", tx).put("ty_nocross", ty).put("txp", 0).put("typ", 0).put("pts", new JSONArray()));
        }
        JSONArray none = new JSONArray();
        return new JSONObject().put("v", seen.length() > 0 ? 1 : 0).put("pID", pipeline).put("pipelineType", "pipe_neuraldetector").put("ts", System.nanoTime() / 1e6)
                .put("tl", 5).put("cl", 5).put("tx", 0).put("ty", 0).put("txnc", 0).put("tync", 0).put("ta", 0)
                .put("Detector", seen).put("Fiducial", none).put("Retro", none).put("Classifier", none).put("Barcode", none);
    }
}
