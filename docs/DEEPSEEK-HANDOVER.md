# Handover prompt

Paste this into DeepSeek, or any other coding agent.

```text
You are taking over Wriggle Blast, a landscape Android arcade duel written in Kotlin with Android Canvas.

Repository: https://github.com/SaraPrz/wriggle-blast
Newest work: branch feat/arcade-foundation
Accepted gameplay baseline: Build 121, commit a763ca2

First:
1. Clone the repository, run "git fetch --all --tags" and "git switch feat/arcade-foundation".
2. Read AGENTS.md and the five documents it lists. Treat the other files in docs/ as history.
3. Run "bash tests/run-core-tests.sh", "python3 tools/validate-art.py" and the frozen-file diff from AGENTS.md. Report the real output.
4. Tell me in a few lines what state the project is in and which backlog item you suggest next. Wait for my answer before changing code.

Always:
- Never change gameplay, physics, collision, aiming, AI, LAN, touch controls, saved preferences, app ID, version or signing. If you think a gameplay change is needed, write it under "Gameplay proposals" in docs/STATUS.md and ask me.
- Work on a new branch. Never merge to main, push to feat/v2-redesign or publish a release without my written approval.
- Do not add final captain art, or replace sounds or music, until I approve them. Show me images first and label mock-ups as mock-ups.
- Create only original or properly licensed art and audio.
- Check changes locally before CI. Batch them: one signed build takes about an hour. Always use publish_release=false.
- Do not run a build and the emulator at the same time.
- Never edit an existing test assertion to make a change pass.
- Say plainly what you tested, what failed and what you could not test.
- Update docs/STATUS.md before you finish, so the next agent needs nothing from this chat.

The next big task is the new captains. I will choose a direction from docs/concepts/index.html. After that, follow "Part-based rig to commission" in docs/ART-GUIDE.md: one captain first, proven in the game, then the rest.
```
