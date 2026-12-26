# BioBuzz simulator

Runs our real robot code on a computer, on a simulated BIOBUZZ field with balls. The dashboard connects to it like a real robot.

## Set up

Put these three folders next to each other, with these exact names:

    git clone https://github.com/BrainStem-FIRST/8393-BIOBUZZ-V1.git 8393-BIOBUZZ-v0
    git clone https://github.com/scarlettychen/biobuzz-dashboard.git
    git clone https://github.com/scarlettychen/biobuzz-sim.git

You need git, a JDK (17 or newer) and internet the first time.

## Run

Press Start sim in the dashboard, or in this folder:

    ./gradlew run

The drive page is http://localhost:8394 (keyboard or gamepad). In the dashboard, use robot address `127.0.0.1:8395`. The real robot and the small test robot use 8393, so both simulators can run at once.

It simulates whichever branch the robot repo is on.

## What to trust

Real: our OpModes, autos, path following, aiming math, `@Config` values and logs.

Estimated, in `mechanisms.json` and `robot.json`: shot speed and angle, launch height, roller speed, flywheel dip, how many balls tip a hive, turret stops, camera position. The shot model was fitted to our own shooter table, so the simulator cannot prove that table is right. Do not tune the shooter here.

## Known problems

- The hive camera faces forward here, which is a guess, so Triple Tip Vision misses tips and gets stuck. Set `webcam 1` in `robot.json` to where it really is.
- Triple Tip Auto gets stuck in the corner after its second shooting stop. Not yet known if that is the simulator or the auto.

## Credit

Built on [FTCSim](https://github.com/WheatleyFromPortal2/FTCSim), downloaded on the first run and not copied here.
