Closes # <!-- the issue, if there is one -->

**What changed and why**


**How it was checked**

Leave a check unticked while it's still running, and tick it when it passes.

- [ ] Docs updated where the change affects them (README, `docs/`)
- [ ] CI jobs that run are green (a docs-only PR has none)

App or build changes only (skip these for a docs-only change):
- [ ] `./gradlew testDebugUnitTest assembleDebug lintDebug` passes, lint has 0 errors
- [ ] Instrumented tests pass: CI's emulator job, and `scripts/emulator.sh test` locally where WORKFLOW.md § 2 asks for it (in place of the job when CI skips it)
- [ ] New behaviour a user would notice has an instrumented test (a bug fix's regression test can stand in)
- [ ] A bug fix has a regression test that fails without the fix, or the body says why none can
- [ ] Checked on a real device (which one?), or not needed
- [ ] A UI change names the [Do and don't](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/blob/main/docs/DESIGN.md#do-and-dont) rules it touches, keeps them, and lists any known gap it closes (or not a UI change)
