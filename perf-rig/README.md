# perf-rig

A correctness and performance rig for experimenting with OTP: refactor aggressively, then prove
that every routing result is unchanged and measure what got faster. Not OTP-style code; not for
upstream.

A change is valid when all tests pass and it makes OTP faster, nothing else. The tests are the
OTP tests, every one of which must pass, and the cases of the rig: each case is a test whose
expected result is the result of the baseline build, also when run again and on 8 threads. The
cases are those of two datasets, `oslo` and `norway`: a change has passed every `oslo` case and
every OTP test and still given another result for a `norway` case.

## What it does

- **Tests (`check`)**: loads a real graph the way `OTPMain --load` does (same Dagger wiring,
  same config), runs a few hundred varied Transmodel `trip` queries (the cases) and writes three
  layers per query; a case passes when all three equal the result recorded with the baseline:
  - `api`: the full GraphQL JSON (every leg, estimated call, polyline, step, cost, page cursor)
  - `routing`: every field of every itinerary/leg of the `RoutingResponse`, exact doubles,
    geometries as hashes of all coordinates, walk steps with the hash of the edges they traverse
  - `raptor`: every Raptor call: the request with all access/egress (= the street search results),
    and every path returned, in Raptor's order
  - `--repeat` runs everything again in the same JVM (caches), `--threads N` runs it concurrently
    (thread safety); both must give the same results as the first run. The requests must leave
    the graph as it was: a temporary edge that stays is a difference.
  - The results of a case are written when the case is done. A check that is stopped (the machine
    ran out of memory, the session ended) keeps them, and `--resume` goes on with the cases that
    are left.
- **Coverage (`coverage`)**: a check says nothing about code that no case runs. `coverage` lists
  the methods changed since the baseline that no case executes, and how much of each package the
  cases execute.
- **Work done (`bench --ops`)**: an agent counts the bytecode instructions executed, per item and
  per method. The count does not depend on the machine, the operating system or the JIT compiler:
  the same build gives the same total within 0.01 % in another JVM run, so a 0.1 % change of the
  work shows, and the report says in which methods. It does not show memory, cache and JIT
  effects.
- **Allocated bytes (`bench --alloc`)**: the bytes the measured thread allocates for each item, as
  the JIT compiler leaves them: an allocation it removes does not count. A busy machine does not
  change them, and a fork allocates the same in every iteration. But the JIT compiler does not
  remove the same allocations in every fork of a build, see Notes, so B allocates less only if
  every one of its three forks is below every fork of A. The report says which methods allocate
  (sampled). Fewer bytes are not always less time.
- **Time (`bench`)**: replays the same queries in interleaved A/B forks (ABBA) with warmup and
  iterations: wall time and allocated bytes per item. A fork is one sample of a build: the
  confidence interval is the 99 % t-interval of the difference between the forks of A and of B.
  Two JVM runs of the same code differ by 1-2 %, so time confirms a gain of a few percent, not a
  small one, see Notes. A laptop that has just built or run the tests is hot and runs slower for
  a quarter of an hour: the benchmark first waits until a core is back at its usual speed.
- **CPU counters (`bench --counters`)**, with the time: the instructions, cycles, cache misses
  (last level) and branch mispredictions that the measured thread used while the items of a level
  were measured, with the same interval over the forks as the time, and a verdict for each
  (`B less`, `B more`). They are the counters of the
  processor at every context switch of the machine (Windows Performance Recorder, a part of
  Windows), so they leave out what other threads did on the core. For an idea about memory layout:
  fewer cache misses and cycles for the same instructions. For a call that the JIT compiler now
  inlines: fewer instructions, which the ops do not show. Recording needs administrator rights:
  Windows asks for them once in a benchmark, and only the recorder (`counters.py`) gets them.
- **Profile (`profile`)**: the methods of a build with the most time samples, allocated bytes and
  ops, per level: where to look for a gain.
- Both benchmarks and the profile measure these levels, and fingerprint every result, so a gain
  only counts when the results are identical in both builds and equal to the first, recorded run:
  `api`: the GraphQL call; `e2e`: `RoutingService.route`; `raptor`: the captured
  `RaptorService.route` calls replayed alone; `street`: direct, access and egress street searches
  alone (linking excluded); `link`: linking origin/destination alone.

## The loop

Experiments are worked on in this worktree, on a branch off `perf-rig` (see "A series of
experiments"). All commands run from the repo root, one at a time (a second one stops, or waits
with `--wait`), and use the dataset `oslo` unless `--dataset norway` comes first.

**0. Baseline, once per base commit**, from a clean tree (25 min with Norway):

```bash
python perf-rig/rig.py build                    # full Maven compile + rig: build 'wt'
python perf-rig/rig.py freeze base --force      # freeze it as 'base'
python perf-rig/rig.py record base --build base --repeat --threads 8   # golden results
python perf-rig/rig.py --dataset norway record base --build base --repeat --threads 8
```

**1. Find where the work is** (4-6 min): `rig.py profile --quick --levels raptor` (or `street`,
`e2e`) lists the methods with the most time samples, allocated bytes and ops. A method with a far
larger share of the time than of the ops waits for memory; the other way round it is cheap code.

**2. Change the code, then one round** (5-8 min): `rig.py try --levels raptor` compiles the changed
files (`build --fast`), checks every 4th case against the baseline (`check --quick`) and compares
the work done with `base` (`bench --ops --quick`): are the results identical, how much less work,
in which methods. Repeat until the change does what was intended. For an idea about allocation,
`try --alloc` compares the allocated bytes too (8 min more, and as much for a new baseline).

**3. Accept, then commit** (27 min): `rig.py accept` does a full build (Dagger, changed
signatures), and runs all cases,
also repeated and on 8 threads, with all OTP tests (`check --repeat --threads 8 --tests all`): the
tests of the changed module alone would not notice what breaks in a module that uses it. Then it
checks every 4th case of each other dataset that has a baseline (`--dataset norway check
--quick`, 2 min): another graph has other timetables and longer searches. All cases of the other
dataset are a command of its own, for several accepted changes at once:
`rig.py --dataset norway check --build step<N> --tests none` (5 min). One idea per commit.

**4. Compound**: `rig.py freeze step1` after an accepted change. The next
`rig.py try --against step1` shows what the next change gains alone, `--against base` the total;
the results are always checked against the record of `base`. Each benchmark adds a line per level
to `bench/history.tsv`.

**5. The time check**: only when the machine does nothing else, which is when the skill runs, or
when it is asked for.

```bash
python perf-rig/rig.py bench --quick --levels raptor --forks 5 --counters \
  --baseline step8 --candidate step11   # the levels the steps changed; half an hour
```

Without `--baseline` and `--candidate` the benchmark compares `base` with the working tree; two
frozen builds leave the working tree free for the next change. Without `--quick` a fork takes
8 min, not 3. The benchmark starts when a core runs at 95 % of the best speed measured on the
machine, or after 25 min (`--cool-wait SECONDS`, 0: at once).

- `B faster`: the gain is confirmed.
- A warning about other processes, a machine that was still slow, or uneven forks: no result, run
  it again.
- `no significant difference` with the ops ratio inside the interval: time can not show a gain
  that small. More forks make the interval narrower.
- `B slower`, or an interval that lies above the ops ratio: a step may cost time that the ops do
  not show. One verdict can be noise: run the benchmark again, and only if it says so again,
  compare the steps one by one (`bench --quick --forks 5 --baseline step1 --candidate step2`).
- The counters say why: the instructions follow the ops, and the cycles the time. Cycles that
  change more than the instructions are waiting for memory (cache misses) or wrong guesses of
  branches.

The result is an entry in the journal, with the steps it covers. An idea marked `needs time` in
the journal is tried here too, with this benchmark against the last step in place of the ops
comparison of `try`: it needs `B faster`.

**Improving the cases** is work of its own, not a part of the loop: `rig.py coverage --quick`, then
`rig.py mutate FILE... --count 10` plants small bugs in the executed code of the files (1.5 min
per bug). A bug that is NOT FOUND shows what a mistake there gets away with; a case that finds it
goes in `<dataset>.extra.json` (rule 4).

**A series of experiments** (the skill `perf-loop` in `.claude/skills` runs the loop this way):

- `perf-rig/JOURNAL.md` on branch `perf-rig` has every idea that was tried on any branch, accepted
  or not, the ideas not tried yet, and the idea that is being tried: work can be interrupted at
  any time, and the next session goes on from the journal. Before working on a branch, get it:
  `git checkout perf-rig -- perf-rig/JOURNAL.md`, and read it before picking an idea. It also has
  the checks that are owed (the accepted steps that all `norway` cases, or the time, have not
  been checked for) and what waits for a decision of the user.
- The result of an idea is written there, also when the idea is rejected and its code is thrown
  away, and committed with `rig.py journal "<message>"`: on the branch worked on and, without a
  checkout, on `perf-rig`.
- A series is a branch `perf/<name>` off `perf-rig`, with one commit for each accepted idea. Stay
  on it: the gains add up, and the profile after a gain shows the next one.
- Most ideas are accepted on the work done (ops), which a busy machine does not change, and the
  time of several accepted steps is checked together (5). An idea that the ops do not show is
  accepted on what does show it: the allocated bytes, the instructions of the CPU (a call that is
  inlined now), or the time (memory layout).
- Start a new branch off `perf-rig` for another design of code the series already changed (the
  two are then compared with `base`), for a rewrite that later ideas should not build on yet, or
  when several ideas in a row gave nothing.
- An accepted idea is frozen as `step<N>`, N being its number in the journal. The frozen builds
  are in the data directory only; the journal has the commit of each, to build it again.
- To get a gain upstream, cherry-pick its commit to a branch off `dev-2.x`.

**Rules**

1. A difference is a regression until explained. An intended change of results gets a new
   baseline (step 0, with a note why), never a silent one.
2. A change is valid when all tests pass and it makes OTP faster, at the level the change is in
   (`raptor`, `street`, `link`): in the loop, less work (`bench --ops`, `B/A total` 0.999 or
   lower); a time `bench` with the verdict "B faster" confirms it on a quiet machine, and a
   verdict "B slower" takes the change out again. Less work is not always less time, and a gain
   from memory layout does not show in the ops at all: such a change needs "B faster". Nor does a
   call that the JIT compiler inlines after the change: it needs fewer instructions of the CPU
   (`bench --counters`, the verdict "B less" and 0.995 or lower).
3. A change of graph building or of the serialized graph: build a graph per build
   (`rig.py graph --build base`, `rig.py graph`) and compare them with `graph-fingerprint` and
   `graph-diff`, then `check` on the new graph: the fingerprint does not include the transfers.
4. After changing the rig: `rig.py unit` (unit tests of the rig, seconds) must pass. After
   changing the cases, or what is recorded of a result: a new baseline.

## Layout

- `perf-rig/rig.py`: the CLI (Python 3, stdlib only).
- `perf-rig/src`: the Java side, compiled by `rig.py` with `javac` against the OTP build under
  test (not part of the Maven build). It is compiled into every build from the current sources, so
  a frozen baseline and the candidate always run the same rig code. If an experiment changes OTP
  code the rig uses, the rig is changed with it; a frozen build then keeps the rig classes compiled
  for it earlier (with a warning). A few classes live in OTP packages to reach package-private
  code (`RigRaptorServiceFactory`, `RigStreetSearch`).
- `perf-rig/agent`: the agent of `bench --ops`, `coverage` and `profile`.
- `perf-rig/counters.py` and `counters.wprp`: the recorder and the reader of the CPU counters of
  `bench --counters`, and what is recorded.
- `perf-rig/cases/<dataset>.json`: the cases (Transmodel trip query variables), generated with a
  seed by `gen-cases`; `<dataset>.extra.json`: hand-written cases, kept when the cases are
  generated again.
- Production changes, each its own commit:
  - `ConstructApplicationFactory` exposes five more bindings, so the rig can build
    `DefaultRoutingService` like `RequestScopedModule` does.
  - Determinism: OTP gave different results for the same request, in another JVM run or even in
    the same one, where it iterated sets in identity-hash or `Set.of` order. In the linking
    (`LinkingContextFactory`, `VertexLinker`, `HashGridSpatialIndex.query`,
    `StreetNearbyStopFinder`) the order of the origin vertices and zero-distance accesses changed
    the tie-breaking in A* and Raptor, and for a station-to-station query even the page cursor. In
    the transfer optimization the order of the path tails decided which of two transfers with the
    same cost was returned. These sets are insertion ordered now. So are the routing errors of a
    request (`RoutingResult`): two errors, for an origin and a destination outside the graph, came
    in one order or the other from one JVM run to the next (found 2026-11-28: one norway case).
  - Reproducible graph builds: `VertexLabel.VertexWithEntityLabel` hashed an enum by identity, so
    the vertices of the graph were iterated in another order in each build, stops were linked in
    another order, split points moved by ~1 mm, and 10 % of the results changed. Two builds now
    give identical graphs (`graph-fingerprint`/`graph-diff`), so a change of graph building can be
    checked by building a graph for each build (`rig.py graph --build NAME`).
- Data outside the repo, in `../perf-rig-data` (or `$PERF_RIG_DATA`): `datasets/` (config + inputs),
  `graphs/`, `builds/` (frozen class copies), `records/`, `bench/`, `profile/`, `coverage/`, `logs/`.

## Commands

- `--quick` (record/check/bench/coverage/profile): every 4th case of each category. A baseline of
  all cases can be checked with any selection. `--only REGEX` selects by case id or category.
- A record knows the cases it was made with by their hash, which does not depend on line
  endings: the generator writes the cases with CRLF on Windows, and a checkout writes the same
  files with LF (found 2026-11-28, when a switch to a branch without the rig and back made every
  check say that the cases had changed).
- `rig.py build [--fast]`: every command that runs build `wt` stops if the OTP sources changed
  after it was compiled.
- `rig.py bench --ops`: one fork per build, 1 warmup and 2 iterations; the report has the totals
  per level, the items with more or less work, the methods with the most work and the methods
  whose work changed. `noise` is the difference between the iterations of one build.
- `rig.py bench --alloc`: 3 forks per build, 2 warmups and 2 iterations, on any cores at normal
  priority. The forks of a frozen build are kept and used again, like its ops. `try --alloc` adds
  it to a round, for an idea that is about allocation.
- `rig.py bench` (time): 3 forks per build, on the fastest cores only (`--cpus fast`, the P-cores
  of a hybrid CPU; `--cpus all`, or a list like `2-9`), at high priority and with `-Xbatch`. A
  fork during which other processes used more than half a core is run again, but not more forks
  than a build has: a machine that stays in use is not waited for. The report gives the time of
  each fork, and warns if a fork was uneven or other processes used the CPU. Both kinds of
  benchmark write `summary.json` next to the report.
- The speed of the machine: before its first fork a time benchmark measures how fast a core runs
  a small loop, and waits until that is 95 % of the best it has measured on the machine
  (`speed.json` in the data directory), 25 min at most. The report has the speed before and after
  the benchmark, and a warning if it started slow.
- Memory: a JVM is not started if its heap and 4 GB more are not free (`Not enough memory`): 1 GB
  that the JVM uses besides the heap, and 3 GB that stay free, since other processes grow while
  a command runs. A process that fills the memory of the machine is stopped from outside, with
  the work it had done. A benchmark and a profile have a heap of a fixed size (`-Xms`), so it
  does not grow while time is measured; the other commands take what they use, at most the heap.
  `--heap 9g` before the command gives another heap than that of the dataset.
- `rig.py check --resume` (and `record --resume`) goes on with a record of the same name that was
  stopped, if it is of the same build, graph, cases and rig: the cases it had done are not run
  again. `rig.py diff base <a stopped record>` compares the cases it had done.
- `rig.py preflight`: what a night of work needs from the machine and only its user can give:
  administrator rights (the CPU counters), mains power, free memory for the heap of each dataset
  with a baseline, and disk. Exit code 1 if something is missing. It also measures the speed of a
  core, before anything was built: the speed the time benchmarks of the night wait for. A machine
  below 80 % of its best speed is in a power-saving mode, or something else is wrong.
- Windows does not go to sleep while a rig command runs (but it does when the lid is closed).
- `rig.py mutate FILE... [--count N]`: needs `coverage [--quick]` first, and checks each bug with
  the same cases. "found: the run fails" is a bug that makes a request fail.
- `rig.py test [--scope changed|all]` runs the OTP tests (`changed`: the modules changed since the
  commit of build `base`, with their dependencies) and writes `tests/<name>.json`: every test must
  pass. A test that fails is run again twice, and fails the run only if it fails every time. `check --tests none|changed|all` chooses the OTP tests of a check.
- `rig.py journal MESSAGE` commits `perf-rig/JOURNAL.md` on the current branch and on `perf-rig`,
  also while another command runs.
  It stops if the file lacks an entry that `perf-rig` has, so an entry of another branch is not
  lost.
- `rig.py selftest [--fast] [--quick]` applies each patch in `perf-rig/mutations`, builds, checks
  and reverts: every planted bug (`*.differs.patch`) must be found, a change that keeps all results
  (`*.same.patch`) must not be. Run it after changing the rig or the cases. A mutation that gives
  identical results may be equivalent (it cannot change any result), not a gap: an inclusive
  `isBefore` in Raptor only touches the standard (heuristic) search, where equal times change
  nothing, and a 60 s overestimate of the remaining cost never decided a destination pruning.
- `rig.py graph-fingerprint --build B` + `rig.py graph-diff A B`: the content of two graphs
  (every public getter of every vertex and edge, stops, patterns, timetables), for changes of graph
  building or of the street model.
- `rig.py diff A B` compares two records; reports go to `records/<dataset>/<B>/diff-vs-<A>.txt`.
- `rig.py report <bench dir>` prints a benchmark report again.
- `rig.py graph [--build NAME]` builds the dataset graph. A change of the graph format or of graph
  building needs a graph per build: `rig.py graph --build base` and `rig.py graph` (for `wt`); each
  build loads `graphs/<dataset>/<build>/graph.obj` if it exists, else `graphs/<dataset>/default`.

## Datasets

A dataset is a directory in `../perf-rig-data/datasets` with its inputs, the three OTP configs
(timeouts raised, no updaters, an absolute service period so a rebuilt graph has the same trips)
and optionally `rig.json`: `heap`, `graphHeap`, `graphInTwoSteps`, `raptorChunk`, `busyStops`. The
inputs are hard links to the `otp-data` files. A new dataset: `rig.py --dataset NAME graph`,
`gen-cases`, `record`. The cases use dates in the second week of the service period.

- `oslo`: Ruter NeTEx of 2026-11-09 and the Oslo/Akershus OSM extract, service period 2026-11-23
  to 2026-12-20. Bicycle transfers are added for coverage; car transfers are left out (no car
  ferries, and an empty transfer type fails the startup). 488 generated cases and 2 hand-written
  ones.
- `norway`: the national NeTEx of 2026-11-19 and the Norway OSM extract, same period, with car and
  bicycle transfers; 104 000 stops, 26 000 patterns. The graph is built in two steps with a 14 GB
  heap (10 min), and runs with 12 GB. 488 generated cases, a third of them across the country, and
  the 51 cases of the OTP speed test (`test/performance/norway`) that need no rental data. Most
  stops of a national graph have a few departures a day, so every second stop of a case is picked
  by its number of patterns (`busyStops`); a third of the results are still empty.

## Notes

- A full Maven compile of `application` takes 4-10 min on this laptop. `build --fast` compiles only
  changed files; use it while iterating, and a full `build` before trusting a result (Dagger and
  changed signatures need the full compile).
- Timeouts are raised in the dataset router-config, so results never depend on machine speed.
- The ParallelRouting feature is not supported (the Raptor capture is per thread).
- `bench --ops` counts OTP, `java.util`, `java.time`, JTS, HPPC, Guava and graphql-java, not
  `java.lang`. Methods the JIT compiler replaces with its own code are not counted, and code it
  removes (an assert, a trivial getter) counts as if it ran. The instrumented code runs 1.7 times
  slower; its timings mean nothing.
- Time on this laptop (2 fast and 10 slow cores), measured with the same code as A and B:
  - On all cores, one fork of four ran its street searches 60 % slower than the others.
  - On the fast cores the forks still differed by 2 % (standard deviation of 10 forks), whatever
    the number of iterations: the JIT compiler does not compile the same way in each run. With
    `-Xbatch` it does more so: Raptor 0.8 %, street searches 1-2.5 %.
  - With a 95 % interval, 3 forks of each gave "B faster 2.6 %" for the street searches. An
    experiment series makes many comparisons, so the interval is 99 %.
  - So 3 forks of each build show a Raptor difference from about 3 %, 5 forks from 2 %, and the
    street searches need two to three times that. The allocated bytes usually differ by 1 % or
    less (once 7 % for the street searches).
- Allocated bytes, measured 2026-11-27 with the Raptor searches of every 4th case: the forks of one
  build allocated 5.138 GB or 5.172 GB (0.7 % more), about as often, and the street searches once
  14 % more: the JIT compiler removes an allocation in one fork and not in another. So a difference
  below a percent does not show. With `RIG_JAVA_OPTS=-XX:-DoEscapeAnalysis` it removes none, and
  four forks agreed to 0.001 %, but on 6.757 GB: a quarter of the bytes Raptor allocates as it is
  written (`ParetoSet.tailIterator`, lambdas) are never allocated in a normal run, and an idea that
  removes those gains nothing.
- `bench --counters`, measured 2026-11-27 with the Raptor searches of every 4th case, 3 forks of
  each build, on this laptop while it was in use (the benchmark warned). Between the forks of a
  build the instructions differed by 0.1-0.2 % (standard deviation) and the branch mispredictions
  by 0.2-0.6 %, but the cycles by 1.5-3 %, like the time, and the cache misses by 4-5 %: other
  processes share the cache and the two threads of a core. So the instructions show a difference
  of 0.6 % on a busy machine, the cycles one of 9 % and the cache misses one of 17 %. With the
  other programs closed, the forks that ran while other processes used less than half a core
  differed by 0.3 % in cycles and in time and by 0.7 % in cache misses, so four such forks of
  each build show 1 % in cycles and 2 % in cache misses. But three of eight forks were disturbed
  all the same (0.5-1.0 cores, the benchmark warns) and up to 4 % off: the machine must be quiet
  for the whole benchmark. A trace of 10 s of this laptop is 28 MB
  (209 000 context switches) and is read in 1.5 s; the trace of a fork is deleted when it is read.
- The ops against the CPU, same benchmark: steps 1 and 2 of `perf/raptor-1` have 4.8 % fewer ops
  and 2.9 % fewer instructions (2.4 to 3.5), and no difference in cycles or time that the
  benchmark could show. The cycles for an instruction went from 0.339 to 0.349: the instructions
  that were removed were cheap ones.
- Heat, measured 2026-11-28: a time benchmark that started right after `accept` ran its first
  forks at 3.6 to 3.8 GHz and its last at 4.0 to 4.2 GHz (cycles for a second of the measured
  thread), a quarter of an hour apart, and was UNEVEN. The same benchmark ten minutes later gave
  a result. So a time benchmark waits for the speed of a core, see Commands.
- Memory, measured 2026-11-28: a check of all `norway` cases (heap 12 GB, on a laptop with 32 GB)
  was stopped by the session after 500 of 539 cases, because the machine was low on memory, and
  nothing of it was written. The check of every 4th
  case had passed five minutes earlier with the same heap. Twelve hours later the same check was
  stopped again, at 323 cases: it had started with 15 GB free, 2 GB more than the heap and the JVM
  need, and a system process of Windows (`lsass`) held 5.9 GB. The cases it had done were kept
  this time, and were identical.
- Thread CPU time on Windows has 15.6 ms ticks, so the reports use wall time.
- `mutate` with 40 bugs in 16 core files (Raptor, A*, street edges, linking, transfer optimization,
  itinerary mapping), 2026-11-27: `check --quick` found 26. Of the others, 6 can not change a
  result, 4 are in features the data does not have (frequency-based trips, taxi, rental zones, a
  transfer without edges), and 3 led to the check of the edges of the graph, the `area` cases and
  the bicycle triangle cases.
- Under concurrency, OTP may order equal-cost results differently (other requests link temporary
  edges to the same vertices); the concurrent check ignores only the order of access/egress.
