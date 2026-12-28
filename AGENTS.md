# Wriggle Blast: start here

Landscape Android arcade duel: aim and shoot coloured blocks, flood or hit the rival's boat. Kotlin and Android Canvas, no game engine. This file is the entry point for any coding agent or developer. Nothing here depends on an earlier chat.

## Read in this order

1. [docs/STATUS.md](docs/STATUS.md): current state, known issues, decisions
2. [docs/BACKLOG.md](docs/BACKLOG.md): what to do next, with acceptance tests
3. [docs/GAMEPLAY-INVARIANTS.md](docs/GAMEPLAY-INVARIANTS.md): what must not change
4. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): code map, rendering, animation, threads
5. [docs/WORKFLOW.md](docs/WORKFLOW.md): commands, tests, CI, signing, release, troubleshooting
6. For art: [docs/ART-GUIDE.md](docs/ART-GUIDE.md). For sound: [docs/AUDIO-GUIDE.md](docs/AUDIO-GUIDE.md)

If documents disagree, this file and the ones above win. Everything else in `docs/` is history. `docs/PROJECT-HANDOVER.md` is a long log: search it, do not read it end to end.

## Rules

- Build 121 (`a763ca2`) gameplay is frozen. Propose gameplay changes in BACKLOG.md; the owner, Sara, decides.
- Never merge to `main`, push to `feat/v2-redesign`, publish a release, or change the version, app ID or signing without Sara's explicit approval. A push to `feat/v2-redesign` starts CI.
- Work on a new branch. Do not rewrite or delete existing branches, tags or worktrees.
- Do not finalise new captains, or replace any sound or music, before Sara approves them.
- All art and audio must be original or properly licensed. Do not copy Worms Blast characters or assets.
- Final character art must be professional illustration. Code-drawn concepts are for choosing a direction only.
- Do not edit existing regression assertions to make a change pass.
- An APK is a test APK only after CI's upgrade and runtime checks passed on that exact file. Never call a locally built or cut-off build validated.
- Changing `.github/workflows/` needs Sara's review first, and a GitHub login with the `workflow` scope.
- Report what you ran and what you did not. Label mock-ups as mock-ups, never as screenshots.
- This repository is public: no secrets, personal details or private links.

## Before you commit

```bash
bash tests/run-core-tests.sh          # must end with "137 tests passed" or more
python3 tools/validate-art.py         # needs Pillow
git diff --stat a763ca2 -- app/src/main/java/com/wriggleblast/game/{Engine,FlightPhysics,ArcadeMotion,TacticalBot,TouchRoles,DragShot,Lan,LanMotion,HarborDiscovery,StudioRules}.kt   # must print nothing
```
