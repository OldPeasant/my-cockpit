# Running the agents and the dashboard (this laptop)

How to keep the TFP agents and the dashboard running on the lead's Linux laptop (Fedora, Podman).
Teammates' laptops: see `TEAM.md`.

## What keeps running

| Process | How it runs | Survives closing Claude Code / the terminal | Survives logout | Survives reboot |
|---|---|---|---|---|
| Agents (`agents.py run agent-N`) | detached runners under the systemd user manager | yes | yes (lingering enabled) | no |
| Dashboard | systemd user service `cockpit-dashboard` | yes | yes | no |

- **Sleep pauses everything.** If the laptop sleeps for more than 20 minutes, the agents' task leases expire.
  Agents on other laptops then take those tasks over, which is safe.
- **Lingering** keeps user processes alive after logout. It was enabled once with `loginctl enable-linger $USER`.
  Check it with `loginctl show-user $USER -p Linger`.

## Dashboard

http://127.0.0.1:8765/ (localhost only; the page carries its own access token).

```sh
cd /home/eric/work/my-cockpit
systemd-run --user --unit=cockpit-dashboard --slice=cockpit-agents.slice -p KillMode=process --working-directory=$PWD \
  --setenv=ANDROID_HOME=$HOME/Android/Sdk --setenv=TESTCONTAINERS_RYUK_DISABLED=true \
  --setenv=DOCKER_HOST=$DOCKER_HOST --setenv=PATH="$PATH" python3 dashboard/server.py --no-browser
```

| Task | Command |
|---|---|
| Is it running? | `systemctl --user status cockpit-dashboard` |
| Log | `journalctl --user -u cockpit-dashboard` |
| Stop (agents keep running) | `systemctl --user stop cockpit-dashboard` |
| Restart | stop it, then run the `systemd-run` command again |

- `KillMode=process`: by default systemd stops every process in the unit when it stops. With this setting it
  stops only the dashboard, so agents started from it keep running.
- Agents started from the dashboard inherit its environment. That is why the command sets `ANDROID_HOME`,
  `DOCKER_HOST` (Podman socket) and `TESTCONTAINERS_RYUK_DISABLED`.
- `--slice=cockpit-agents.slice` puts the dashboard, and every agent started from it, under the memory limit.
- Don't start it with `nohup … &` from Claude Code's `!` prompt. That background job ends with the one-off shell,
  and `!` commands see a private `/tmp`.

## Agents

Start them from the dashboard, or on the command line from the repo root:

```sh
export ANDROID_HOME=$HOME/Android/Sdk TESTCONTAINERS_RYUK_DISABLED=true   # DOCKER_HOST is set in the profile
LIMITED="systemd-run --user --scope --slice=cockpit-agents.slice -q"
$LIMITED python3 agents.py start 2                 # agent-1 and agent-2
$LIMITED python3 agents.py start 2 --first 4       # adds agent-4 and agent-5 next to running ones
python3 agents.py status                  # alive? working on what?
python3 agents.py logs 1                  # follow agent-1
python3 agents.py stop --finish           # no new tasks, finish the current ones
python3 agents.py stop                    # stop now; their tasks resume from wip/<task> later
```

- `start N` numbers agents from 1, or from `--first`. Numbers that already run are skipped with
  `already running`, so add agents with `--first <next free number>`.
- `start` refuses with `unpushed commits` or `uncommitted changes`: agents clone from GitHub, so push first.
  Claude only commits; you push:
  `for i in 1 2 3; do git pull -q --rebase && git push && break; sleep 3; done`
- One subscription sustains about 2 agents. With more, they pause for usage limits more often; the dashboard
  shows them as "usage limit".
- Always start them through `$LIMITED` (or the dashboard). A plain `python3 agents.py start` runs without the
  memory limit.

## Memory limit

On 2026-12-16 two agents filled all 32 GB and the laptop froze (hard reset). The agents themselves are small;
their builds are not: each server test run starts up to 4 test JVMs with 2 GB heap each, an agent and its
test-writer/code-reviewer helpers can run Gradle at the same time, every concurrent build starts its own
Gradle and Kotlin daemons, and idle daemons stay alive for hours. The kernel OOM killer acted too late and
killed the wrong processes, so the system swapped until it froze.

Three measures prevent it:

1. **All agents share one memory budget**, the user slice `cockpit-agents.slice`. Set it up once (it persists
   across reboots):
   ```sh
   systemctl --user set-property cockpit-agents.slice MemoryHigh=16G MemoryMax=19G MemorySwapMax=2G
   systemctl --user show cockpit-agents.slice -p MemoryHigh -p MemoryMax   # check
   ```
   Above `MemoryHigh` the agents slow down (reclaim); at `MemoryMax` the kernel kills a process inside the
   slice, usually a test JVM. Then a build fails and the agent retries, but the desktop stays usable. Agents
   started with `--first` later join the same budget. Watch it with `systemd-cgtop --user` or
   `systemctl --user status cockpit-agents.slice`.
   Not covered: the Testcontainers containers (Postgres, ~4 GB at peak) run in the container daemon, outside the
   slice. 19 GB + containers + desktop fits into 32 GB; lower the limit if you run more next to the agents.
2. **Fewer parallel server test JVMs by default** (in the repo, `server/build.gradle.kts`): the smaller of
   cores / 4 and a quarter of physical RAM / 3 GB, so 1 on 16 GB and 2 on 32 GB. `COCKPIT_TEST_FORKS` is no
   longer needed; it (or `-PtestForks`) still overrides the default.
3. **Idle Gradle daemons stop after 15 minutes**: `org.gradle.daemon.idletimeout=900000` in the repo's
   `server/gradle.properties` and `android/gradle.properties`. The old machine-wide setting in
   `~/.gradle/gradle.properties` is no longer needed (you may remove it).

Measures 2 and 3 also apply on macOS/Windows and to teammates' laptops, where the slice does not exist.

Running more than 2 agents on this laptop needs a higher limit or fewer forks; watch `MemoryCurrent` first.

## After a reboot

1. `cd /home/eric/work/my-cockpit && git pull`
2. Start the dashboard (the `systemd-run` command above).
3. Start the agents from the dashboard, or with `python3 agents.py start <n>` as above. Tasks they held carry on
   from their `wip/` branches; tasks whose lease expired may already have been taken over by other laptops.

## Prerequisites the agents' check needs

These must be in place before agents start: Podman socket running (`systemctl --user is-active podman.socket`),
Android SDK in `~/Android/Sdk`, Node 24 (nvm), JDK 21. Everything else is in `docs/ARCHITECTURE.md` "Install".
