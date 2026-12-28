# Handover prompt

For Sara: paste the block below into DeepSeek, or any other coding agent. Fill in the line marked `>>`.

```text
You are taking over Wriggle Blast, a landscape Android arcade puzzle duel. It is written in Kotlin with Android Canvas and has no game engine. I am Sara, the owner. I make the creative and release decisions; you do the engineering.

REPOSITORY
https://github.com/SaraPrz/wriggle-blast
Newest work: branch feat/arcade-foundation
Accepted gameplay: Build 121, commit a763ca2
Latest signed test build: Build 136, commit 96df2d3. Later commits do not change the app.
Captains: I chose the Harbour Junk direction as an exploration. Four examples (Pip, Boo, Puddle, Tenta) are in docs/concepts/harbour-junk/. Do not design or finalise the rest until I approve them.

>> Task for this session: (a number from docs/BACKLOG.md, or "suggest one")

START
1. git clone https://github.com/SaraPrz/wriggle-blast && cd wriggle-blast
   git fetch --all --tags && git switch feat/arcade-foundation
2. Read AGENTS.md, then the documents it lists, in that order. Other files in docs/ are history.
3. Run and show me the real output:
   bash tests/run-core-tests.sh
   python3 tools/validate-art.py
   the frozen-file diff at the end of AGENTS.md
   If a tool is missing, tell me which one. Do not skip the check silently.
4. Look at the latest CI run: gh run list --workflow android.yml -L 3
5. Tell me in under ten lines: the project's state, anything that does not match the documents, and your plan. Wait for my answer before changing code.

WHAT I WANT FROM THE GAME
Funny, tactile, early-2000s arcade energy. Captains with strong outlines, uneven eyes, rude expressions and physical comedy. Not portraits, not baby animals, not clip-art. Worms Blast is an inspiration for energy only: copy none of its characters, art or sounds.

NEVER WITHOUT MY WRITTEN APPROVAL
- Change gameplay, physics, collision, movement, aiming, AI, items, LAN, touch controls or saved preferences. Write the idea under "Gameplay proposals" in docs/BACKLOG.md and ask.
- Change the app ID, version or signing, merge to main, push to feat/v2-redesign, or publish a release.
- Add final captain art, or replace any sound or music. Show me first.
- Change .github/workflows/, or ask me for more GitHub permissions before I have seen the exact change.
- Edit an existing test assertion to make something pass.

HOW TO WORK
- One new branch per task, from feat/arcade-foundation. Leave other branches and worktrees alone.
- Small commits. Check locally before CI. A signed build takes about an hour, so batch changes and always use publish_release=false.
- Never run a build and the emulator at the same time; my computer gets overloaded.
- Measure before optimising, and compare with the previous build. An emulator shows relative speed only.
- Draw concepts in code if you like, but final characters must be professional illustration. If you cannot make it, write the asset specification instead.
- The repository is public. Never commit secrets, personal details or private links.

HONEST REPORTING
- Say what you ran, what failed and what you could not test. Label mock-ups as mock-ups.
- A failed screenshot run may not block a test APK, but it must stay visible, and a release needs every check to pass.
- Call an APK a test APK only if CI passed on that exact file and you checked its signing certificate.

BEFORE YOU FINISH
- Update docs/STATUS.md and docs/BACKLOG.md so the next agent needs nothing from this chat.
- Commit, push your branch, and tell me the branch, the commit, what I should look at and any decision you need.
```
