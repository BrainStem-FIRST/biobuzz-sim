# BioBuzz simulator

Runs our real robot code on a computer, on a simulated BIOBUZZ field with balls. The dashboard connects to it like a real robot.

## Set up once

1. Install git, Node, a JDK (17 or newer) and Android Studio.
2. Make an empty folder, open a terminal in it, and run these. Do not rename the folders.

       git clone -b deck-the-halls https://github.com/BrainStem-FIRST/8393-BIOBUZZ-V1.git 8393-BIOBUZZ-v0
       git clone https://github.com/scarlettychen/biobuzz-dashboard.git
       git clone https://github.com/scarlettychen/biobuzz-sim.git

3. Only for the old sim: open `8393-BIOBUZZ-v0` in Android Studio once and let it finish syncing.

## Run the new sim

This is the full one: field, balls and real autos.

1. From your main folder:

       cd biobuzz-sim && ./gradlew run

2. Open http://localhost:8395/biobuzz/
3. Pick an OpMode, then press Init and Start.
4. To drive, use http://localhost:8394 with a keyboard or gamepad.

Every run is saved to `BioBuzzLogs` in your home folder, so it shows up in the dashboard's Recordings. The Auto tab uses saved sim autos to compare with the real robot.

Start sim in the dashboard app does step 1 for you. To connect the app by hand, use robot address `127.0.0.1:8395`.

## Run the old sim

This is a simple fake robot for testing the dashboard. It stops by itself after an hour.

1. In a second terminal, from your main folder:

       cd 8393-BIOBUZZ-v0 && ROBOT_SIM_SECONDS=3600 ROBOT_SIM_RUNS=0 ./gradlew :TeamCode:testDebugUnitTest --rerun --tests '*RobotSimTest.serveSimulatedRobot'

2. Open http://localhost:8393/biobuzz/

Both can run at the same time.

## Good to know

- The first run needs internet and can take a few minutes.
- Press Ctrl+C in a terminal to stop that sim.
- "Address already in use" means that sim is already running somewhere.
- On Windows, run these commands in Git Bash.
- Run `git pull` in all three folders to get updates.
- Both sims use whichever branch the robot repo is on. It has to have the dashboard link, like `deck-the-halls`.

## What to trust

Real: our OpModes, autos, path following, aiming math, `@Config` values and logs.

Estimated, in `mechanisms.json` and `robot.json`: shot speed and angle, launch height, roller speed, flywheel dip, how many balls tip a hive, turret stops, camera position. The shot model was fitted to our own shooter table, so the simulator cannot prove that table is right. Do not tune the shooter here.

## Known problems

- The hive camera faces forward here, which is a guess, so Triple Tip Vision misses tips and gets stuck. Set `webcam 1` in `robot.json` to where it really is.
- Triple Tip Auto gets stuck in the corner after its second shooting stop. Not yet known if that is the simulator or the auto.

## Credit

Built on [FTCSim](https://github.com/WheatleyFromPortal2/FTCSim), downloaded on the first run and not copied here.
