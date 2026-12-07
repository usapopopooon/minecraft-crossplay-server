# Native upgrade probe

This is an **isolated test plugin**, not a production dependency. It is not
copied by the server Dockerfile. It refuses to enable unless the JVM has
`-Dusapo.upgrade-probe=true`, and its command is console-only. Never install it
on a live server or supply player data from production.

Build with Java 25 and Maven:

```sh
mvn --batch-mode --no-transfer-progress --file deployment/native-probe/pom.xml clean package
```

The artifact is `deployment/native-probe/target/upgrade-probe.jar`. It compiles
against Paper 26.2 build 135 so the same artifact can run on the baseline and
candidate. Application plugin classes are resolved from their actual runtime
classloaders; no copies of those classes are bundled into the probe.

## Fixture and execution

Create a fresh Paper 26.2 build 135 test server with no published ports, the
application's actual plugins, and six synthetic Multiverse worlds:

| World name | Environment | Inventory group |
| --- | --- | --- |
| `world` | Normal | `world_1_inventory` |
| `world_nether` | Nether | `world_1_inventory` |
| `world_the_end` | End | `world_1_inventory` |
| `resource` | Normal | `world_2_inventory` |
| `world_2_nether` | Nether | `world_2_inventory` |
| `world_2_the_end` | End | `world_2_inventory` |

Use the established MVI policies: both groups share `inventory`, byte
serialization is enabled, permission bypass and gamemode inventory sharing
are disabled. Configure each overworld's Nether and End links in both
directions. Configure local Geyser with Floodgate and builtin NetherNet, the
cyan mapping and pack. Use an owned endpoint in the local signaling fixture;
do not expose the fixture's ports or copy private keys/player files.

Run from the baseline console:

```text
upgrade-probe setup
upgrade-probe baseline
upgrade-probe runtime
```

`setup` uses the actual MVP API to register `to_world_2` in `world` and
`to_world_1` in `resource`. It writes small synthetic platforms/frames at
`(8,96,8)` through `(8,100,11)`, with real-air portal selections from
`(8,97,9)` to `(8,99,10)`, and configures `p:to_world_1:e` and
`p:to_world_2:w`. It refuses to replace existing gates. Do not run it twice.

`baseline` saves synthetic native bytes, YAML, actual MVI profile JSON, and
market/quest escrow/mailbox fixtures under `plugins/UpgradeProbe`. It refuses
to overwrite the baseline oracle. `profiles` is only an additive migration
command for an earlier version of this test fixture that lacks MVI JSON; it
requires Paper 26.2 and refuses to overwrite existing profile oracles.

Stop the baseline cleanly. Preserve it, copy its data into a separate candidate
directory, and start that copy with the proposed server/plugin versions. Run:

```text
upgrade-probe verify
upgrade-probe runtime
```

Require `PROBE_PASS` for each phase and inspect the logs for exceptions and
`PROBE_FAIL`. The RCON command itself returns normally even when an assertion
fails, so an RCON process exit code is **not** a test result. Candidate `verify`
reads the baseline oracle, writes separate roundtrip files, and validates those
files again. Never copy the candidate's data back over the baseline.

## Coverage and limits

The probe uses real Paper ItemStacks, including custom names, lore, persistent
data, enchantments, durability, enchanted books and nested shulker contents.
Both inventory groups retain distinct items in hotbar, ordinary inventory,
armor, offhand and ender-chest slots, with empty slots checked too. It invokes
the installed MVI profile serializer and the application's actual market and
quest repositories to check saved data after loading and after reserialization.

Runtime checks cover six real world keys/environments, exact economy and
confirmation group boundaries, Core legacy names and the `world_1`/`world_2`
aliases (including destination resolution), configured inventory shares and eight native
Nether/End link directions. They resolve real portal-to-portal destinations,
exit directions and geometric gate detection, and invoke the registered
dimension-travel guard. Mode restoration invokes the actual registered mode
listener using a synthetic Player proxy. Geyser checks cover initialized
Floodgate authentication/cipher, native world manager, active builtin
NetherNet signaling and both registered cyan block states.

The Player proxy does not log in, walk into gates, exchange packets, render a
resource pack or execute Paper's physical portal search. Mode listener calls
are direct calls using native event objects, not a full client session. The
test therefore does not establish authenticated Java/Bedrock connectivity,
real client gate animation/dialog interaction or physical dimension routing.
Check those separately where a client is available; report any missing check.
Never equate this probe's assertion count with a previous probe's count.
