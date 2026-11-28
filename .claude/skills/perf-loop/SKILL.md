---
name: perf-loop
description: Work continuously on finding OTP performance gains with the perf-rig - profile, pick an idea, try it, accept or reject it, commit, write the journal, and go on with the next idea until the user interrupts. It runs only when the user gives the laptop away (a night): it closes programs, and measures time and the CPU counters. Use when asked to find or continue finding performance improvements in OTP with the rig, to run the perf loop, or to speed up a level (raptor, street, link, e2e).
---

# perf-loop

Find performance gains in OTP, one proven idea at a time, and keep going until the user interrupts
or the session ends. There is no budget, and nothing to ask the user after the first minute.

The loop runs only on a laptop that is given away: starting it is the user's word that nobody uses
the laptop and that anything on it may be closed. Time and the CPU counters are measured, which a
laptop in use does not allow, and the checks need its memory.

The argument: the level to work on, `raptor` (default), `street`, `link` or `e2e`. Stay on that
level for the whole session.

An idea is valid when all tests pass and it makes OTP faster, and nothing else decides it: the
tests are every OTP test and every case of the rig (`TESTS PASSED`), and faster is what the rule
of its kind says, see "The kinds of ideas". It is written in the journal whether it worked or not.

Read first, every session:

- `perf-rig/README.md`, "The loop" and "Rules": the commands, what each proves, and the rules for
  branches and the journal ("A series of experiments").
- `perf-rig/JOURNAL.md`: what was tried, what was accepted, the idea being tried, the ideas not
  tried yet, the checks that are owed and what waits for the user.

## The first minute

The user leaves when the loop has started. What the night needs from the laptop and only the user
can give is checked before anything else, and said in the first message:

1. **Make it quiet**: measure for a few seconds which processes use the CPU and the memory, and
   stop the programs that do (browsers, chat, music, an IDE, `wsl --shutdown`). Never stop the
   processes this session runs in (the parents of your shell), the security software, or Windows
   itself.
2. `python perf-rig/rig.py preflight`: administrator rights, mains power, memory for each
   dataset, disk, and the speed of a core. For each `NOT OK`, tell the user at once what to do,
   and what the night loses without it:
   - no administrator rights: no CPU counters (`--counters` is left out), so no idea about
     inlining can be accepted;
   - no memory for `norway`: `accept` stops at the norway cases, so nothing can be accepted;
   - on the battery, or a core far below its best speed (a power-saving mode): the times mean
     nothing, and on the battery the laptop shuts down.

Then go on with what works. Do not wait for an answer.

## Start

Work in this worktree only, from the repo root, one rig command at a time. A command takes from a
minute to half an hour (`accept`, a time `bench`): start it in the background, so no tool
timeout cuts it off. Do not edit any source file while a rig command runs: it stops when the
sources no longer match the build (the skill files count as sources, `perf-rig/` does not).

The wait is not idle time, except during a time benchmark (see "A time benchmark"): read code,
think about the next ideas, and write them so that another agent can go on from them if this
session ends:

- an idea goes into the list in the journal at once, with where it is, what to change, and why
  the results stay identical; commit the journal (`rig.py journal`, which runs while another
  command runs);
- a drafted change goes into `../perf-rig-data/drafts/<the idea>.md` (the files, the code, what is
  left to do), which the idea in the list names. The scratchpad of a session is gone with it.

Apply a draft only when the command has ended.

1. The branch:
   - on `perf/<name>`: continue that series, unless the README rules say a new branch;
   - on `perf-rig`: start a series with `git switch -c perf/<level>-<n>`, n being the first number
     that no `perf/<level>-` branch has.

   Then get the whole journal: if `perf-rig/JOURNAL.md` has changes that are not committed (an
   earlier session wrote them), commit them first (`rig.py journal "perf-rig: journal: notes"`),
   then `git checkout perf-rig -- perf-rig/JOURNAL.md`. Read the drafts the list names.
2. What an interrupted session left. The journal has the idea that was being tried, if any, under
   "Being tried":
   - `git status` is not clean and an idea is being tried: the changes are that idea's. Go on with
     it at "Try", or undo them (`git restore`) and try the idea from the start.
   - `git status` is clean, an idea is being tried and its code is the last commit: it was
     accepted but not finished. Do the rest of "Accepted", starting with `accept` again.
   - `git status` is not clean and no idea is being tried: stop and say what is there. It may be
     someone's work.
3. `python perf-rig/rig.py builds`: build `base` must be of the commit the journal names. If it is
   missing or of another commit, make the baseline again from that commit, see "When a test
   fails".
4. After a switch to another commit, or if a command says that classes are gone, run a full
   `python perf-rig/rig.py build`. If a command says the sources changed after the build:
   `python perf-rig/rig.py build --fast`.
5. The build to compare with is the last accepted step in the journal (`step<N>`), or `base` if the
   series has none, or if `rig.py builds` does not list that step.
6. What the journal has under "Owed": do "The checks that are owed" before the first round.

## The kinds of ideas

What an idea removes decides how it is tried and what accepts it. The list in the journal says
the kind of each idea.

- **Less work** (most ideas): shows in the ops, which no machine changes.
  Try: `python perf-rig/rig.py try --levels <level> --against <step or base>`.
  Accept when the tests pass and `B/A total` of the ops is 0.999 or lower at the level.
- **Fewer allocations**: does not show in the ops.
  Try: the same command with `--alloc`.
  Accept when the verdict of the allocated bytes is `B allocates less` and the ops are not more
  (`B/A total` at most 1.001). `no verdict: the forks of A and B overlap` is no gain: the JIT
  compiler removes that allocation in some runs already.
- **A call the JIT compiler does not inline**: a piece of code that several comparators or
  implementations share is called, not inlined, where one of its own would be. It does not show
  in the ops, and time shows it only when it is large; the instructions of the CPU show it. How
  to find one: "Keep going".
  Try: a full `python perf-rig/rig.py build`, `python perf-rig/rig.py check --quick`, then a time
  benchmark with the counters against the last step (see "A time benchmark").
  Accept when the instructions have the verdict `B less` and are 0.995 or lower, and neither the
  cycles have `B more` nor the time `B slower`.
- **Memory layout** (the same objects, closer together; marked `needs time`): shows only in the
  time and in the cache misses. Try it only if the reads it removes can be counted beforehand: a
  guess about memory has given nothing so far.
  Try: as for inlining.
  Accept on the verdict `B faster`; the counters say why (fewer cache misses and cycles for the
  same instructions). `no significant difference` does not reject it: write the interval in the
  list, and keep it for a benchmark with more forks (`--forks 15`) when the list has nothing
  larger.

**A stack.** An idea that is too small to show alone can never be accepted alone. Several of them
that are each identical by construction are tried together: all in the working tree, tried with
the rule of their kind as if they were one idea. An accepted stack is one step: one `accept`, one
frozen build, one journal entry that names each idea, and a commit for each idea where their
changes are in different files, else one commit. A stack that is rejected is undone as a whole,
and each idea goes back to the list with what the stack showed.

## One round

1. **Pick an idea**: the first of the list "Ideas not tried yet" in the journal that is not
   `blocked`. The list is kept in the order of what each idea promises: an idea found later goes
   above the ones it promises more than, and an idea whose promise changed moves. Only when
   nothing in it is worth trying, run `python perf-rig/rig.py profile --quick --levels <level>`,
   read the code of the top methods, add the ideas you see to the list, and write there which
   build the profile is of. An accepted idea changes the shares of the list a little, not which
   ideas there are: it is no reason to profile again. Then take the idea that promises most, move
   it to "Being tried", and commit the journal
   (`rig.py journal "perf-rig: journal: trying <the idea>"`). Never pick an idea listed under
   "Tried", unless what made it fail has changed; then say what.
2. **Change the code.** Only what the idea needs: no clean-up, no renames. The results must stay
   identical; an idea that changes a result, a default or a config value is not a performance idea.
3. **Try**, as its kind says. Read:
   - the tests: `TESTS PASSED`, else the idea is wrong;
   - the ops table: `B/A total` and `mismatch` 0, and the methods whose work changed: is it the
     work you meant to remove?
   - for the other kinds, the verdict their rule names, and the methods or counters that changed.
   A test that fails: see "When a test fails". Adjust and try again, at most three rounds for one
   idea.
4. **Decide**, by the rule of its kind. Anything else is rejected. A rejected idea is as useful in
   the journal as an accepted one.
5. **Accepted**: `python perf-rig/rig.py accept` must pass: a full build, all OTP tests, every
   `oslo` case also repeated and on 8 threads, and every 4th `norway` case. If a test fails, see
   "When a test fails". Nothing else is checked: whether the cases run enough of the code
   (`coverage`, `mutate`, new cases) is work of its own, not a part of the loop. Commit the code
   alone. `python perf-rig/rig.py freeze step<N>`, N being the number of the journal entry. Then
   write the entry, take the idea out of "Being tried", add the step to both lists under "Owed",
   and commit the journal (below). In the entry, the ratio against `base` is the product of the
   ratios of the steps, not a measurement.
   **Rejected**: undo the change (`git restore` the files of the idea), write the entry with the
   reason, take the idea out of "Being tried", and commit the journal.

Then the next round.

## The checks that are owed

An accepted step has passed every `oslo` case and every 4th `norway` case, and no time was
measured for an idea that was accepted on the ops or the allocation. Two checks are owed for it,
and the journal lists the steps that wait for each under "Owed". Do both after every third
accepted step, when the list of ideas needs thought, and before the report at the end:

1. **All norway cases**, for the last step, which has every step before it:
   `python perf-rig/rig.py --dataset norway check --build step<N> --tests none`. `TESTS PASSED`
   clears the list. If a case differs, find the first step that has the difference
   (`--dataset norway check --build step<K> --only '^<case>$' --tests none`), `git revert` its
   commit, write why as a journal entry, and `accept` and freeze what is left as a new step.
2. **The time**, of the steps since the last time check together: a time benchmark with
   `--baseline step<the last one checked> --candidate step<N>`. Write the result as a journal
   entry (`rig.py journal "perf-rig: journal: <N> time check"`) with the steps it covers. An idea
   that was accepted on the ops stays accepted if the time shows no difference. If the verdict is
   `B slower`, run the benchmark again: one verdict can be noise. Only when the second also says
   `B slower`, compare the steps one by one (each `B slower` confirmed by a second benchmark as
   well), `git revert` the one that is slower, and write why.

### A time benchmark

`python perf-rig/rig.py bench --quick --levels <level> --forks 5 --counters --baseline <build>
--candidate <build>`; the README, step 5, says how to read it.

- **Between frozen builds**, never the working tree: the tree may hold the next idea. An idea
  that is tried with a time benchmark is frozen first (`rig.py freeze try<N> --force`).
- **The laptop must be quiet and cool.** Make it quiet as in "The first minute" before every time
  benchmark. A build or `accept` leaves the laptop hot, and it runs slower for a quarter of an
  hour: the benchmark waits by itself until it is back at its usual speed, and says so.
- **Do nothing while it runs**, the wait included: start it in the background, end your turn and
  wait for the notification. Output in the terminal and other commands disturb it.
- The counters need a session that was started as administrator; if the benchmark says the
  rights were not given, leave `--counters` out.
- A fork that was disturbed is run again by the rig. A report that still has a WARNING (other
  processes, a slow start) or says UNEVEN is no result: run it again. If the WARNING about other
  processes stays, the laptop is in use after all: leave the check under "Owed", go on with the
  rounds, and try again after the next accepted idea.

Windows does not go to sleep while a rig command runs, but it does if the lid is closed.

## Keep going

Ideas do not run out, and the level does not change: when the ones a profile shows at once are
tried, think harder about the same level. There is no limit to how long you may think about it.

- Read the whole path of a search, not only the methods at the top of the profile, and ask what
  work the result does not need. Work that is not done gains more than work done faster.
- Profile with more methods (`--top 60`), and compare the three lists: a method with far more of
  the time than of the ops waits for memory, or is called where it could be inlined.
- Ask the JIT compiler what it does not inline: one fork of a time benchmark with
  `RIG_JAVA_OPTS="-XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining"`, then search the log of the
  fork (`bench/<dir>/B-0.log`) for `failed to inline` and `hot method too big` at the methods of
  the profile. The ops show less than half of what the first series gained; calls that were not
  inlined and memory were the rest.
- Look at which cases cost most in the report of `bench --ops`, and why those.
- Profile the other dataset (`--dataset norway`): long searches spend their work elsewhere.
- Read why an idea was rejected: another form of it may work.

When every idea that is left is `blocked`, too small to show, or a large rewrite, the list has
not run out. In this order:

1. stack the small ones, see "A stack";
2. start the rewrite that promises most on a new branch, as the README says, with its design in
   a draft first;
3. profile `norway` and the cases that cost most, and read the path of a search again.

Stop by yourself only for a problem outside the repository that you can not repair: a full disk,
a dependency missing from the offline Maven repository, a dataset or graph that is gone. Then
report: the steps accepted with their numbers, the ideas rejected and why in a line each, the
ideas left, what is owed, and what waits for the user.

## When a test fails

A failing test, an OTP test or a case of the rig, never stops the loop: repair it, or reject the
idea, and go on. First find out whose failure it is: run the same test, or the same cases
(`check --build base --only <case>`), on the `base` build.

- **It fails with the idea only**: the idea causes it. Repair the idea's code until the tests pass.
  A test of an API the idea changed (a constructor, a signature) may be adapted to it, but what a
  test asserts about the behaviour stays, and so do the recorded results of the cases. If the
  tests pass only when an assertion or a result changes, the idea changes routing: reject it,
  write why, and take the next idea.
- **It fails without the idea too**: the baseline has the problem, for example a test that depends
  on Windows, the time or the environment, an order that depends on hash codes, state shared
  between requests that the repeated or concurrent runs show, or a bug of the rig. Fix it in OTP
  or in the rig, as a commit of its own on `perf-rig` and on the branch, then make it part of the
  baseline: a full `rig.py build`, `rig.py freeze base --force`,
  `rig.py record base --build base --repeat --threads 8` for oslo and for norway, then the last
  accepted step built again from its commit (`git checkout`, `rig.py build`,
  `rig.py freeze step<N> --force`, back to the branch), so the next comparison has the fix on both
  sides. Write it as a journal entry of its own (`### <N>. baseline: <what was fixed>`), with the
  new commit of `base`, and go on with the idea.
- **It fails with the idea only, and OTP is wrong all the same**: the idea changes the order in
  which OTP does something, and a bug of OTP makes a result depend on that order (an overflow, a
  comparison that is not transitive). `base` gives the recorded result, so the rule above rejects
  the idea, and it stays rejected. But the bug is proven, not guessed:
  1. write a unit test of the bug that fails on the code as it is, without the idea;
  2. set the idea aside (`git diff > ../perf-rig-data/drafts/<the idea>.patch`, `git restore`),
     fix the bug alone, `rig.py build`, and record the fix under a name of its own for both
     datasets: `rig.py record fix-<name>`, `rig.py --dataset norway record fix-<name>`.
     `rig.py diff base fix-<name>` lists the cases whose results the fix changes;
  3. apply the idea again, `rig.py build`, and `rig.py check --baseline fix-<name> --tests none`
     for both datasets. Identical results prove that the bug made the difference.

  A fix that changes results is the user's decision, not the loop's: `git switch -c fix/<name>`,
  commit the fix with its test there, switch back to the series and `rig.py build --fast`. Write
  the entry of the idea with the proof, and under "For the user" in the journal the bug, the
  branch of the fix, the cases it changes, and the ideas that wait for it; mark those `blocked` in
  the list. Then go on with the others. `base` is not recorded again for this.

## When a command is stopped

A command that the session stops because the laptop is low on memory, or that stops by itself with
`Not enough memory`, is started again without asking: that is the user's standing answer. First
find what uses the memory and stop it, as in "The first minute", and run `rig.py preflight`. A
`check` or a `record` goes on where it stopped with `--resume`: the cases it had done are kept. If
it is stopped a second time, write the check under "Owed" in the journal, go on with what does not
need it, and say it in the report.

## What is written down

A cause or an extent that goes into the journal or into a report is measured, or it is marked as a
guess with the command that would measure it. "Probably", "a handful" and "should" are guesses. A
guess that a search of the recorded results or one run can settle is settled before it is
written.

## Never

- Never make a baseline again to make a difference of the idea go away, never record `base` with
  another build than `base`, never change a case, the rig or `perf-rig/mutations` to make a test of
  the idea pass: a difference that the `base` build does not have means the idea is wrong.
- Never push, and never change anything outside this worktree and `../perf-rig-data`. Stopping
  programs is the one exception.
- Never skip an OTP test, and never change what it asserts, to get through `accept`.

## Commits

One line each, no body and no trailer. The code of an idea is one commit with nothing else in it,
worded so it could go upstream as it is.

The journal is never committed with `git commit`, but with
`python perf-rig/rig.py journal "perf-rig: journal: <N> <accepted|rejected>"`, which commits it on
this branch and on `perf-rig`: `perf-rig` has the whole journal, whatever branch the idea was
tried on. If it says the file lacks entries, another branch added them: get the journal again as
in "Start" and write your entry once more.
