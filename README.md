# BioBuzz simulator

Runs FTC 8393's real robot code on your computer, on a simulated BIOBUZZ field with balls. You can run autos, drive teleop, pick up, shoot and score without a robot. The dashboard connects to it like it is the real robot.

## Set up once

You need git and a JDK, version 17 or newer. To use the dashboard on your laptop you also need Node.

Make an empty folder, open a terminal in it, and run these. **Keep the folder names exactly like this**, next to each other:

```
git clone -b deck-the-halls https://github.com/BrainStem-FIRST/8393-BIOBUZZ-V1.git 8393-BIOBUZZ-v0
git clone https://github.com/BrainStem-FIRST/biobuzz-dashboard.git
git clone https://github.com/BrainStem-FIRST/biobuzz-sim.git
```

If GitHub says "Repository not found", ask to be added to the BrainStem-FIRST repos.

## Run it

1. From the folder that holds all three:

   ```
   cd biobuzz-sim && ./gradlew run
   ```

   The first run needs internet and can take a few minutes.

2. Open the dashboard at http://localhost:8395/biobuzz/
3. Pick an OpMode, then press **Init** and **Start**. Double Tip Confirm is a good first one.
4. To drive, use http://localhost:8394

Press Ctrl+C in the terminal to stop it.

If you have the dashboard app, or run it with `npm run dev`, its **Start sim** button does step 1 and connects for you. To connect by hand, use the address `127.0.0.1:8395`.

## Drive

Pick A Teleop and drive from http://localhost:8394 with a gamepad (press Start + A) or the keyboard:

| Do this | Gamepad | Keyboard |
|---|---|---|
| Drive | Left stick | W A S D |
| Turn | Right stick | Left and right arrows |
| Intake | Right trigger | E |
| Spit balls out | Left trigger | Q |
| Shooting on or off | Right bumper | 2 |

## Test a code change

1. Change the code in `8393-BIOBUZZ-v0`. You do not need to commit it.
2. Start the simulator and run the OpMode.

It runs whatever branch that folder is on.

## Compare an auto with the real robot

1. Run the auto here, all the way through. It is saved to `BioBuzzLogs` in your home folder.
2. On the same laptop, connect the dashboard to the real robot and run the same auto.
3. The dashboard's **Auto** tab shows the simulated run as a see-through robot on top of the real one.

If you change the auto, run it here again first.

## What to trust

**Real:** our OpModes, autos, path following, aiming math, `@Config` values and logs.

**Estimated:** how the robot drives, shot speed and angle, roller speed, how much the flywheel slows per shot, how many balls tip a hive, turret stops and camera position.

**Do not tune the shooter here.** The shots were fitted to our own shooter table, so they cannot show whether that table is right.

## Match it to our robot

| File | What is in it |
|---|---|
| `robot.json` | Motors, servos, sensors, ports, robot size, camera position |
| `mechanisms.json` | Intake, turret, shooter and hive numbers |

When you measure something on the real robot, put the number here. Restart the simulator after a change.

## Known problems

- **Triple Tip Vision gets stuck.** The hive camera position in `robot.json` is a guess, so it misses tips. Set `webcam 1` to where the camera really is.
- **Triple Tip Auto gets stuck in a corner** after its second shooting stop. We do not know yet if that is the simulator or the auto.

## If something goes wrong

| You see | Do this |
|---|---|
| Address already in use | It is already running. Stop the other one first. |
| The page does not load | Wait 10 seconds and refresh. |
| An error in a `.java` file | The robot code does not compile. Fix it, then run again. |
| A folder was not found | Check the three folder names. |
| Anything after an update | Run `git pull` in all three folders. |

On Windows, run the commands in Git Bash.

## The old simulator

A simple fake robot, only for testing the dashboard. It has no field, balls or real autos. It can run at the same time as this one.

1. Open `8393-BIOBUZZ-v0` in Android Studio once and let it finish syncing.
2. From the folder that holds all three:

   ```
   cd 8393-BIOBUZZ-v0 && ROBOT_SIM_SECONDS=3600 ROBOT_SIM_RUNS=0 ./gradlew :TeamCode:testDebugUnitTest --rerun --tests '*RobotSimTest.serveSimulatedRobot'
   ```

3. Open http://localhost:8393/biobuzz/

It stops by itself after an hour. The robot repo has to be on a branch with the dashboard link, like `deck-the-halls`.

## Credit

Built on [FTCSim](https://github.com/WheatleyFromPortal2/FTCSim), which is downloaded on the first run and not copied here.
