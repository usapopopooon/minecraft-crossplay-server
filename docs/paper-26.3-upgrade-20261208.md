# Paper 26.3 stable upgrade — 2026-12-08

Status: **production upgrade authorized; isolated native validation passed**.
The live server was confirmed running Paper 26.2 build 135 before this work.
Do not infer production success from a built image or passing unit tests.

## Selected scope

| Component | Previous live version | Candidate |
| --- | --- | --- |
| Paper | 26.2 build 135 | 26.3 build 273, STABLE |
| Geyser | 2.12.1 build 1286 | 2.12.1 build 1321 |
| ViaVersion / ViaBackwards | 5.12.2 | 5.12.3 |
| Multiverse-Core | 5.8.1 | 5.8.2 |
| Floodgate | 2.2.5 build 141 | Unchanged |
| Multiverse-Portals | 5.3.0 | Unchanged |
| Multiverse-NetherPortals | 5.1.0 | Unchanged |
| Multiverse-Inventories | 5.3.6 isolated NBT package | Unchanged |
| Container / Java | itzg 2026.8.0 digest pin / Java 25 | Unchanged |

Paper's official API reports 26.2 build 135 as that series' latest build.
Paper 26.3 build 273 is STABLE; 26.4-rc-1 build 45 is ALPHA and is excluded.
Paper 26.3 requires Java 25, already provided by the pinned image.

Official artifact SHA-256 values:

```text
Paper 26.3-273  2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364
Geyser 1321    9d8ac8dee2bbf20b4d49a0d469df590f8bad1c9e36e1c0bc29c2c01dd4bb8fe9
ViaVersion    8dec6b62c7ec4f355e59175fc8eaeb825719ae8d308723617097dcaab7073531
ViaBackwards  81a1ef49567f76ba4ad43f7489080bc580e3fcf3d9601b7e852820ed4b6cecc7
Core 5.8.2    792252b6bbcf17c94ab8385e595281c830d7a40c946aea1832d8a010702bb630
```

The Via Modrinth IDs are the Paper-compatible artifacts `MBRBVfoZ` and
`Z5xofDU6`, not the separate Fabric distributions. The Via SHA-256 values above
are for those actual Modrinth files; their SHA-512 and SHA-1 also matched the
official version API. GitHub release files have different hashes and are not
the artifacts selected by this deployment.

Sources: [Paper build](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/273),
[Paper Java requirement](https://fill.papermc.io/v3/projects/paper/versions/26.3),
[Geyser build](https://download.geysermc.org/v2/projects/geyser/versions/2.12.1/builds/1321),
[ViaVersion release](https://github.com/ViaVersion/ViaVersion/releases/tag/5.12.3),
[ViaBackwards release](https://github.com/ViaVersion/ViaBackwards/releases/tag/5.12.3),
[ViaVersion artifact](https://api.modrinth.com/v2/version/MBRBVfoZ),
[ViaBackwards artifact](https://api.modrinth.com/v2/version/Z5xofDU6),
[Core release](https://github.com/Multiverse/Multiverse-Core/releases/tag/5.8.2).

## Preserve existing behavior

Only the active NetherNet overlay and its equivalent single-file deployment
select the new runtime. The standalone legacy base remains 26.2/135 with its
older transport dependencies. This avoids producing an invalid base combination
of Paper 26.3 and the known-incompatible Geyser 1245. The bridge still compiles
against its existing 26.2 API baseline; no new game API or gameplay code is
introduced. Runtime compatibility must be tested, not inferred from compilation.

Preserve all six dimensions and aliases, seed identities, gamerules, borders,
two inventory groups, shared XP, remembered world_2 mode, operator-only mvtp,
dedicated Nether/End links, cyan gates, confirmation prompts, economy
restrictions, whitelist, authentication and maximum 20 players. Preserve the
isolated MVI package; do not install the unisolated upstream JAR alongside it.

Keep the current four port bindings, shared control network, both Bedrock
transports, built-in signaling, fixed advertised endpoint, disabled STUN and
existing NetherNet identity. No DNS, relay, firewall or proxy change is part of
this upgrade. Core 5.8.2 changes legacy-world-name lookup behavior, so verify
actual loaded worlds, aliases, inventory membership and portal destinations.
Geyser 1321 retains the same configuration schema and supports Bedrock
26.60–26.66, but its updated networking/custom-block code requires runtime tests.

## Test preservation

The deployment validator now admits only the explicitly selected new pins.
The old "26.3 is drift" assertion was intentionally changed to reject 26.2,
26.4-rc-1, the old build and `latest` for the new candidate. Authentication
rejections remain. The overlay-difference test permits only the additionally
authorized VERSION/PAPER_BUILD changes; the independent equality assertion
continues to protect unrelated settings. Dependency tests explicitly preserve
Floodgate/Portals/NetherPortals while checking the new Core/Geyser/Via versions.
A new positive test covers both deployment entry points and the untouched
legacy base; it failed against the previous pins before implementation.

The test-only `deployment/native-probe` plugin is never copied into a
distribution image. It requires an explicit isolated-test JVM property and a
console-only command. Its 26.2-saved byte/YAML/market/quest fixtures provide the
cross-version oracle. Do not substitute a newly generated 26.3 fixture, weaken
an existing assertion, or claim synthetic players are authenticated clients.

The previous temporary 448-check fixture had been deleted outside this work.
Its stopped containers were not restarted. New native tests are recorded by
their actual coverage and results, not described as a rerun of those old tests.

## Backup and release gates

The user explicitly requires using the existing Minecraft server, not another
server, and authorized deleting old Minecraft backup archives to make space.
Two September full archives were removed only after exact path/type/size checks;
the November full backup and all live data were preserved. The private
operations record contains paths and sizes. Do not delete further files by
inference or publish private deployment data here.

Before release:

1. Complete CI-equivalent checks, native 26.2-save→26.3-read tests and artifact
   hash verification. Keep all test servers isolated with no published ports.
2. Recheck exact repository, branch, deployment target, current source and
   active queue. Temporarily preserve/control auto-deploy before pushing only
   the exact reviewed files. Observe GitHub CI for that full SHA; this can run
   alongside the backup while deployment remains disabled.
3. Announce maintenance, hold new admissions, save and stop cleanly. Create a
   new full local stopped-server backup; verify gzip, content comparison and
   checksum before exposing any live data to 26.3. Keep disk headroom.
4. Rehearse against an isolated full copy on the same host if capacity allows.
   Do not force-upgrade all terrain chunks. Validate configuration, world
   identities, inventory/escrow data, plugin readiness and both client paths.
5. After the backup and rehearsal gates pass, queue that exact application/commit
   once and inspect its returned deployment UUID to terminal status. Never queue
   a commit whose GitHub CI or required local checks failed.
6. Keep admission held while checking the actual source SHA, startup, plugins,
   saved data and policies, internal bot connection, and public status paths.
   Restore auto-deploy to its previous state after acceptance. Announce reopening.

Rollback must use matching pre-upgrade binaries and the fresh stopped backup,
preserving failed-upgrade data first. Never run 26.2 on data already saved by
26.3. If players have resumed and created progress, do not overwrite it with an
old backup without explicit recovery direction.

## Evidence so far

- Java 25 bridge tests: 350 passed; unchanged gameplay implementation.
- Portal tests: 20 passed; all four generated artifacts byte-identical.
- Deployment tests: 21 passed with zero skips, including the real pinned
  configuration helper's two migration tests.
- Isolated MVI: official SHA, 47 relocated classes, 1,131 references,
  16 preserved resources and unchanged plugin metadata verified.
- Base Compose, patch validation and whitespace checks passed.
- Candidate image built from pinned cached layers. Embedded bridge JAR has all
  180 entries identical to the newly tested artifact (ZIP metadata differs).
- Fresh Paper 26.2 native serialization baseline: 598 checks passed.
- Additional real MVI profile serialization baseline: 340 checks passed.
- Final unchanged 26.2 oracle read/resave on 26.3: 833 checks passed.
- Runtime verification: 160 checks passed on both 26.2 and 26.3, including
  18 direct Core legacy-name/alias lookup and alias-destination checks.
- The same final probe JAR ran on both versions. All 17 baseline oracle files
  retained their original SHA-256 in both independent directories. Both test
  containers stopped cleanly after validation.
- Final CI-equivalent checks passed again, including compilation of the final
  native probe. The probe is absent from the production image.

Remaining: production backup/rehearsal, exact-SHA CI/deployment and acceptance.
Authenticated client login, controller
input and final visual rendering require real clients; status pings do not
prove those behaviors. Existing item translations remain the 26.2 catalog.
