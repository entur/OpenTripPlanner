# Journal of the performance experiments

Every idea that was tried, accepted or not, and the ideas not tried yet, so no session tries the
same thing twice. How it is used: "A series of experiments" in the README.

Baseline: build `base` is `perf-rig` 361eefe0df (on dev-2.x 9dcae85fe9), datasets `oslo` and
`norway` as in the README. Until entry 22 it was `perf-rig` 479537253a, which is kept as the builds
`base-before-fix` and `step20-before-fix` and the records `base-before-fix`.

An entry, numbered in the order the ideas were tried, on any branch:

```
### 7. accepted: the idea in a few words
- where: raptor, `ParetoSet.add`
- result: ops raptor 0.9712 against step5 (0.9431 against base), results identical
- commit: 1a2b3c4d5e on perf/raptor-1, build step7
- note: what the next session should know, if anything
```

A rejected idea has `why:` instead of `commit:`. A time check is an entry too (`### 8. time check`),
with the verdict of the benchmark for each level.

The idea a session works on is under "Being tried" from before it changes the code until its entry
is written: a session that was interrupted leaves changes behind, and the next one must know whose
they are.

"Owed" has the accepted steps that all `norway` cases, or the time, are not checked for yet, and
"For the user" what waits for a decision that is the user's.

## Ideas not tried yet

State of the series `perf/raptor-1` on 2026-11-28: the steps 1, 2, 6, 8, 9, 10, 11, 13, 16, 17,
18, 20, 25, 26, 27, 33, 34, 35, 38, 40, 41, 47 and 49 are accepted (30 and 44 were, and are reverted); step13 against base is 25.8 % faster for a search and 36 %
in total time (entry 15), and step20 against base is 30.1 % faster for a search and 39.5 % in
total time (entry 21), both measured before the baselines of the entries 22 and 23. The last
build is `step49` (4cb9c56110); the branch has step30 and its revert before step33, and step44
and its revert (e01580fa16) after step41. Step27 against step20 is 5.2 % less total time (entry
28), step35 against step27 is 8.1 % faster for a search and 9.9 % less total time (entry 36),
and step44 against step35 is 6.0 % faster for a search and 9.5 % less total time (entry 45),
all of which is of the steps 38, 40 and 41: step44 alone gives no time (entries 45 and 46).
The three together are 22.7 % less total time than step20, and with entry 21 the total time of
the 134 searches is 0.47 of that of base (the product of four benchmarks). Step47 against
step41 is 2.1 % fewer instructions and 1.9 % fewer cycles; its time, 3.3 % less in total, is
inside the interval of the benchmark (entry 47). Step49 against step47 is 5.2 % faster for a
search and 3.0 % less total time (entry 49); it is the short searches that gain.

The numbers below are from the raptor profile of build `step13` (oslo, `profile --quick --levels
raptor --top 60`, `profile/20261128-024922-wt`); the steps 16 to 20 came after it, so profile
again before trusting a share. A percentage is the share of the time samples, unless it says ops.
In that profile: the pareto sets of the stop arrivals 17 % (`compareC1Relaxed` 10.0 %,
`StopArrivalParetoSet.add` 4.8 %), the alighting of the two standard (heuristic) searches 12.7 %,
the destination pruning 11.5 % (`ParetoSet.qualify` 6.9 %, `HeuristicsProvider.get` 3.3 %, now in
entry 16), the alighting of the multi-criteria search 6.7 %, the first reads of a route 6.0 %
(`IntIterators.intIncIterator`, partly entry 17), `boardWithRegularTransfer` 5.8 %, the transfers
7.1 %, the trip search 4.9 %, `ArrivalView.arrivedBy` 2.2 %. A pass over the cases visits 2.9 M
routes and 110 M stop positions, makes 62 M candidates for stop arrivals and accepts 6.3 M.

What was learnt about choosing: the ops show less than half of the gains (the series is 0.76 in
ops and 0.605 in total time). The two things the ops do not show are calls that the JIT compiler
does not inline because several uses share one piece of code (entries 8 and 10, found with
`RIG_JAVA_OPTS="-XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining"` and one fork of `bench`:
look for "failed to inline" in the fork log), and memory (entries 9, 13, 17). A guess about
memory is worth a benchmark only if the reads it removes can be counted beforehand (entries 14
and 19 could not, and gave nothing). An idea that passes every oslo case and every OTP test can
still change a norway result (entry 12): `accept` checks every 4th norway case since entry 22.
A check of all norway cases can only be trusted since entry 23.

What the silent rides taught (entries 43 to 46, 2026-11-29): instructions that are saved are not
all worth the same. The candidates that step44 no longer made were the cheap ones (a tight
loop, each rejected by four comparisons that the processor predicts), and what it added was
dear for its number of instructions: a lookup for every ride with a branch on what it finds,
which the processor can not predict. 4.3 % fewer instructions gave no time. The count of the
cache misses did not say where the cost was: it was 6 to 11 % more in every form that was
tried, whatever was done to the memory (smaller, kept together, read less often, hardly
allocated), so it does not come from the reads of that memory; a guess, not measured, is that
loads on a mispredicted path are counted too. Before an idea adds a lookup or a branch for
every ride, boarding or candidate, estimate the cycles and not the instructions, and try the
time before the tests are written.

Where the work is after step49 (entries 50 and 51, 2026-11-29): the first iteration of a search
is 16 % of the time of the rounds (129 of 13 612 iterations), round 1 of the later iterations
10 %, and their rounds 2 to 4 are 63 % (the route scan 47 %, the transfers 11 %, the commit 5 %).
Only 42 % of the later iterations have a second round. A visit of a route in those rounds has
26 to 27 stop positions, 4 to 9 trip searches and 2 rides: a third of its positions are before the
first stop that was reached, but leaving them out gives no time (entry 51). The positions that
do nothing are cheap, as the candidates of the silent rides were: what is saved must be
compared in cycles with what finds it, and a test for each pair of a stop and a route (about
20 M in a pass) costs as much as 20 M stop positions that the processor predicts. The profile of step49
(`profile/20261129-082444-step49`, 2 356 raptor samples, 12.6 % of them in the heuristic
search; by compiled method, of the 2 054 samples of the multi-criteria search): the route loop
17.2 %, `transitToStop` 15.0 %, `StopArrivalParetoSet.positionOf` 9.4 %, the private
`boardWithRegularTransfer` with the trip search 9.1 %, `transferToStop` 7.2 %, `board` 5.3 %,
`lambda$routeTransit$0` 4.4 %, `isPruned` 3.9 %, `addTransferArrival` 3.8 %,
`lambda$applyTransfers$0` 3.7 %, `addStopArrival` 3.5 %, `PatternRideParetoSet.positionOf`
2.6 %. Nothing is a tenth of the time by itself any more. The allocated bytes:
`TripPatternForDates.getTripSchedule` 15.5 %, the pattern rides 14.4 %, the arrivals by
transfer 11.9 %, `TripScheduleSearchFactory.create` 10.7 %, the arrivals by transit 7.6 %,
`StopArrivalParetoSet.<init>` 6.7 %, the access arrivals 6.0 %, `Arrays.copyOf` 5.3 %,
`RaptorTransfers.getTransfers` 5.0 %.

How to read a profile, found 2026-11-28 in the second session: the method and line that the
report gives for a time sample is the debug information nearest to the instruction, and that can
be in a method that was not running. In the profile of step13, 365 samples of the multi-criteria
search have `MinTravelDurationRoutingStrategy.alight...` as their top frame, a method that search
never calls: they are in the compiled code of `DefaultRangeRaptorWorker.boardAndAlightRoute`,
which has the code of both searches. What is exact is the compiled method a sample is in (the
first frame that is not `Inlined`) and its callers. `python ../perf-rig-data/drafts/tools/jfrphys.py
<profile dir>/time.jfr --inlined` lists the samples by compiled method, and `--only heuristic` or
`--only mc` those of one search (by the callers `HeuristicSearchTask.run` and
`createAndRunDynamicRRWorker`); `jitlog.py <fork log> <Class::method>` prints what the JIT
compiler inlined in the last compilation of a method, from a fork log with `-XX:+PrintInlining`.
The rig builds without the formatter of the project: `sh
../perf-rig-data/drafts/tools/prettier-check.sh` checks the Java files that differ from HEAD with
the prettier that spotless installed (`--write` formats them), in seconds and without Maven. Run
it before `accept`.

The profile of step13 by compiled method (3 064 raptor samples): the route loop
`boardAndAlightRoute` 19.7 %, `StopArrivalParetoSet.add` 13.4 %, `HeuristicsProvider.qualify`
(the destination pruning) 10.3 %, `lambda$routeTransit$0` 8.1 % (180 of its 247 samples at the
first read of a route), `MultiCriteriaRoutingStrategy.alightOnlyRegularTransferExist` 8.0 %,
`TripScheduleBoardSearch.search` 7.1 %, `MultiCriteriaRoutingStrategy.boardWithRegularTransfer`
6.7 %, `StopArrivalCandidates.commit` 5.7 %, `transferToStop` 4.9 %, `lambda$applyTransfers$0`
3.8 %, the comparator of the pattern rides (a method of its own: called, not inlined) 1.7 %,
`MinTravelDurationRoutingStrategy.alight` 1.6 %. The heuristic search is 8.5 % of the raptor
samples (261), not a fifth: the 12.7 % above are samples of the route loop of both searches. It
visits a seventh of the stop positions the multi-criteria search visits (the ops of the two
stop position iterators, 98 M against 687 M). The counters say the same about memory: step20
runs at 3.3 instructions for a cycle (entry 21: cycles 0.5907 and instructions 0.6708 of base,
which had 0.339 cycles for an instruction), so what is left is mostly the number of
instructions, not waiting for memory.

The profile of step25 by compiled method (`profile/20261128-185933-step25`, 3 053 raptor
samples, 9.0 % of them in the heuristic search): the route loop `boardAndAlightRoute` 17.9 %,
`StopArrivalParetoSet.positionOf` 14.3 %, `McStopArrivals.addStopArrival` with the destination
pruning inlined 9.8 %, `MultiCriteriaRoutingStrategy.boardWithRegularTransfer` 8.3 %,
`TripScheduleBoardSearch.search` 7.3 % and `TripScheduleExactMatchSearch.search` 1.9 %,
`alightOnlyRegularTransferExist` 7.3 %, `transferToStop` 5.5 %, `lambda$routeTransit$0` 4.1 %
(the first read of a route is 39 samples now, 1.3 %; entries 17 and 20), `lambda$applyTransfers$0`
3.8 %, `StopArrivalCandidates.commit` 3.1 %, `MinTravelDurationRoutingStrategy.alight` 1.9 %,
the comparator of the pattern rides 1.5 %. In a pass (the ops of that profile): 60 M calls of
`positionOf`, 56 M tests of `goodElement`, 48 M turns of the loop over the elements, 15 M
candidates that reach the destination pruning. The counters of a fork of step20 (entry 21, for
three passes: `bench/20261128-085845-base-vs-step20/B-0.json`): 6.9e10 instructions, 2.0e10
cycles, 128 M branch mispredictions and 103 M cache misses in a pass. A pass allocates 2.4 GB,
which is 38 M cache lines: the steps that allocated less (9, 18) had fewer cache misses by
about half as much. The binary search of the trip search has a branch that can not be
predicted in each of its 8 or 9 steps, 15.4 M times in a pass.

The profile of step35 by compiled method (`profile/20261128-232259-step35`, 2 724 raptor
samples, 10.8 % of them in the heuristic search; the shares are of the 2 420 samples of the
multi-criteria search): the route loop `boardAndAlightRoute` 27.4 % (the loops over the rides
and over the arrivals to board from are inlined in it now, the calls in them are not),
`StopArrivalParetoSet.positionOf` 9.9 %, `McRangeRaptorWorkerState.transitToStop` 9.9 %,
`StopArrivalCandidates.addTransferArrival` 7.7 %, `HeuristicsProvider.qualify` 6.7 %,
`TripScheduleBoardSearch.search` 5.8 % and `TripScheduleExactMatchSearch.search` 1.2 %,
`lambda$routeTransit$0` 4.6 %, `MultiCriteriaRoutingStrategy.board` 4.5 %,
`lambda$applyTransfers$0` 3.3 %, `transferToStop` 2.9 %, `McStopArrivals.addStopArrival` 2.9 %,
`StopArrivalParetoSet.addAt` 1.6 %, `PatternRideParetoSet.positionOf` 1.5 %. The candidates for
stop arrivals (found, pruned, committed) are 42 % of it. The allocated bytes of the same
profile: `TripPatternForDates.getTripSchedule` 14.2 %, the pattern rides 14.0 %, the arrivals by
transfer 13.1 %, `TripScheduleSearchFactory.create` 12.4 %, `RaptorTransfers.getTransfers`
6.0 %, `Arrays.copyOf` 6.0 % (three quarters from `StopArrivalCandidates.nextIndex`), the access
arrivals 6.0 %, the arrivals by transit 5.9 %, `StopArrivalParetoSet.<init>` 4.6 %.
The size of the compiled code of step35 (one fork with `RIG_JAVA_OPTS="-XX:+UnlockDiagnosticVMOptions
-XX:+LogCompilation -XX:LogFile=..."`, `logs/logcompilation-step35.xml`, read with
`drafts/tools/nmethods.py LOG --c2 'Class method'`; the last C2 compilation of each):
`transitToStop` 5 616 bytes, `addTransferArrival` 5 088, `board` 6 392,
`HeuristicsProvider.qualify` 3 760, `StopArrivalParetoSet.positionOf` 4 872,
`PatternRideParetoSet.positionOf` 3 424, `McStopArrivals.addStopArrival` 7 432,
`TripScheduleBoardSearch.search` 2 176, `boardAndAlightRoute` 15 128. HotSpot does not inline a
method that is compiled to more than 2 500 bytes (`InlineSmallCode`: "already compiled into a
big method" in the JIT log, `bench/20261128-232714-step34-vs-step35/B-0.log`), so each of these
is a call: in a pass 34 M of `transitToStop`, 29 M of `addTransferArrival`, 15.4 M each of
`search`, `board` and `PatternRideParetoSet.positionOf`, and by the count of entry 32 some 21 M
of `qualify` and 13 M of `addStopArrival` with `positionOf`. A pass is 5.5e10 instructions and
1.7e10 cycles (entry 36, a third of the three passes of a fork).

The kind of an idea ("The kinds of ideas" in the skill) comes after the level: `work` (less work,
the ops), `alloc` (fewer allocations), `inline` (a call that is not inlined: the instructions of
the CPU), `memory` (memory layout, `needs time`). `small`: too small to show alone, for a stack.

- raptor, inline, a stack, `needs time`, after the JIT log of step47
  (`logs/logcompilation-step47.xml`, read with `drafts/tools/inltree.py LOG 'Class method'`, which
  prints the inline tree of the last C2 compilation): what is still a call for each boarding
  (15.4 M in a pass) or each candidate that passes the expected arrival (18.8 M).
  (1) `MultiCriteriaRoutingStrategy.board` (10 432 bytes) is called from the private
  `boardWithRegularTransfer` (5 984 bytes, the trip search inlined), which is called from the
  route loop: two calls for a boarding. And `PatternRideParetoSet.positionOf` (271 bytecodes,
  3 408 bytes) is called from `board`: "already compiled into a big method".
  (2) `board` calls `prevArrival.c2()` as a virtual call, twice (through `rideC2` and in
  `createPatternRide`): the arrivals with a c2 are of three classes, which all have the final
  `AbstractStopArrivalC2.c2()`, and the arrivals without are of three more.
  (3) `addTransitArrival` (5 544 bytes) and `addTransferArrival` (6 200 bytes) are calls from
  the loops of step47, for the candidates that pass the expected arrival; `goodElement`, the
  destination pruning, the new set of a stop and the growth of the arrays are in them.
  Each is a few tenths of a percent to 1 % of the instructions, and five forks tell 3 % apart at
  best in time and 1.6 % in instructions (the interval of entry 47): try them as one stack.
- raptor, work, small, counted in entry 50: the routes without boarding are all forgotten when
  one access arrival of an iteration is not that of the iteration before
  (`TimeBasedBoardingSupport`). After step49 a pass still makes 134 598 visits of round 1 that
  find no trip (729 406 are left out): 38 396 in the 651 iterations with fewer access arrivals
  than the iteration before, 85 625 in the 1 093 with more, 9 171 in the 51 with other ones.
  An access arrival that is no longer there takes nothing away from what is known (the
  searches of a route are then fewer, and the smallest margin of more searches is still
  right), if no two accepted access arrivals were at one stop (none are, in the cases; the
  arrival that is gone may have dominated one that now stays). For an access arrival that is
  new, only the routes through its stop need to be forgotten: the boarding support does not
  know the routes of a stop (`RaptorTransitDataProvider.routeIndexIterator` does). All of it
  would be 0.16 of what step49 left out, so a little under 1 % for a search; the first part
  alone a third of that. And the first iteration, which has no exact trip search, remembers
  nothing: every route is visited once in the second iteration (9 220 visits in a pass).
- raptor, work, small, counted in entry 39: a second expected arrival for a stop would catch
  3.4 to 3.6 M of the 18.8 M candidates that pass the first, 1.0 M of which are kept now, for
  four more comparisons for each of the 18.8 M.
- raptor, work, small: ask the destination pruning for a found candidate only where it pays.
  Step33 asks it for every candidate that passes the test of step27. For a search with many
  destination arrivals and few candidates that they reject, that is more work: `transit-033`
  has 11 % more ops than in step27 (3.6 % more time in three forks), the four `paging-001`
  searches 7 to 8 % more ops (the same time). The test goes over all destination arrivals
  when none of them rejects the candidate. Two forms: only for a candidate whose stop has no
  set yet, which is the candidate the set can not reject (4.7 M of the 8.5 M that the pruning
  would reject, entry 32; the list must then know which candidates were asked), or switch it
  off for a round when it rejected less than an eighth of the candidates of the round before.
- raptor, inline: in `compareC1Relaxed`, `RelaxFunction.relax` is a virtual call, for the
  comparisons where the c2 of the left arrival dominates (seen in the JIT log of step27,
  `bench/20261128-201707-step20-vs-step27/B-0.log`). The other calls in the path of a found
  candidate that were listed here are step47 (entry 47) and the stack above.
- raptor, inline: the stop arrival sets. Since step25 `positionOf` (199 bytecodes) is a compiled
  method of its own with 14.3 % of the samples, called from `McStopArrivals.addStopArrival` for
  each of 60 M candidates; two of three are rejected by its first test, `goodElement`. A small
  method with only that test, calling the rest, would be inlined. No ops change. If "a
  candidate that its stop is known to reject is not kept" is accepted, that test is done when
  the candidate is found, and what is left for this idea is a third of the calls: look at a JIT
  log and a profile again first.
- raptor, memory: the sets of the stops are an object and two arrays for each stop, somewhere in
  the heap; every candidate that reaches a set reads it. One `int[]` for all stops with a fixed
  block for each (the size, the criteria of `goodElement` and of the first elements), and the
  objects only for what does not fit, would make it one cache line for a stop. A rewrite of
  `StopArrivalParetoSet` and `McStopArrivals`; not designed. The oslo arrays would be 1 MB for a
  search, the norway ones 7 MB.
- raptor, inline: the destination pruning. The comparator of the destination arrivals is one of
  18 lambdas (`DestinationArrivalParetoSetComparators`), a class of its own for each
  configuration. A JVM that serves several configurations (depart after and arrive by, with and
  without transit group priority) has several of them at the call sites of `ParetoSet.qualify`,
  and the JIT compiler inlines none if no one has 90 % of the calls. One comparator class with
  the configuration in fields has no such limit; it is a rewrite of the 18 lambdas into one
  method, to be checked with `DestinationArrivalParetoSetComparatorsTest`. The cases of the rig
  are 96 % one configuration, so the rig shows no gain of it; it is for production.
- raptor, not designed, small: the heuristic search is 8.5 % of the raptor samples of step13 (261
  samples, by the callers), in no one place: the route loop 28 % of it, the first read of a
  route 17 %, `MinTravelDurationRoutingStrategy.alight` 18 %, the transfers 14 %, the alight
  search 5 %. One reverse search runs for a request, not two.
- raptor, memory, small: `StdTransferEarlyPruning.updateArrival`: `IntIntHashMap.getOrDefault`
  for every improved arrival of the heuristic search. The 1.8 % of the report are the line of
  the nearest debug information: all of the compiled `alight` with what is inlined in it is
  1.6 % of the raptor samples. A `BitSet` of the egress stops answers "not an egress stop"
  first. More ops (`BitSet.get` is 28 bytecodes with its assertions).
- raptor, alloc, small: `RaptorRoutingRequestTransitData.routeIndexIterator` allocates a `BitSet`
  of all patterns in every round (61 of the 126 samples of `lambda$routeTransit$0` in step25
  are in it and in `BitSet.set`). The object may be shared between threads: look at that first.
- raptor, alloc, small: what is allocated for every visit of a route besides the iterator, in
  the profile of step25: the trip search (`TripScheduleSearchFactory.create`, 8.2 % of the
  bytes) and a `TripScheduleWithOffset` for each trip that is found (`getTripSchedule`, 10 %).
  And `StopArrivalCandidates.nextIndex` (`Arrays.copyOf`, 7.3 % of the bytes): a search starts
  with room for 256 candidates and doubles it, so it allocates twice what it ends with.
- raptor, memory: arrival and departure times of a trip interleaved in one array of
  `TripPatternForDates`, so the departure the trip search finds is in the cache line of the
  arrivals the ride reads next. At most one cache line for a boarding.
- raptor, not tried: `StopArrivalCandidates.clear` fills the object arrays with `null`
  (`Arrays.fill`, 1.0 %). Without it the list would keep rides and arrivals of the round before
  reachable until the next round overwrites them, and until the end of the search at most.

## Being tried

Nothing.

## Owed

The accepted steps that a check is owed for ("The checks that are owed" in the skill).

- all `norway` cases: none. Build `step49` (4cb9c56110) gives the record for all 539 cases
  (entry 52, record `check-step49`), and so did the steps 41, 44, 35, 33, 27 and 25.
- the time: none. Step49 against step47 is in entry 49 (measured before the tests were
  written), and step47 against step41 is entry 47 (an idea of the kind `inline` is accepted by
  a time benchmark). Step44 against step35 and step44 against step41 are entry 45: the first is
  6.0 % faster and the second no difference, so the steps 38, 40 and 41 are what is faster
  (a benchmark of step41 against step35 itself is entry 42, with a warning: 0.935). Step35
  against step27 is entry 36, step27 against step20 entry 28, the steps 25 and 27 alone entry
  29, step30 against step27 entry 31, and step20 against base entry 21. The fixes of the
  entries 22 and 23 came after entry 21; what the first costs is in its entry.

## For the user

What waits for a decision of the user.

- To consider later (the user, 2026-11-28): the changes for determinism as `fix:` commits on
  `backup/raptor-perf-and-fixes`. They are not on the branch now. There are four:
  - the fix of entry 23: the order of `routingErrors` in the responses of both GraphQL APIs is
    another one in each JVM run when a request has two errors or more. It would be a commit with
    `RoutingResult.java` alone (624603e6b9 has the README of the rig too) and a unit test, which
    is not written;
  - 3902816655, the linking sets in insertion order (`StreetNearbyStopFinder`,
    `LinkingContextFactory`, `HashGridSpatialIndex`, `VertexLinker`);
  - 28bfea69a8, the path tails of the transfer optimization in insertion order;
  - acc1d3352a, `VertexLabel` hashed by the enum ordinal, so graph builds are reproducible.
  What each one changed is in the README, under "Production changes".
- To know, nothing to decide: on 2026-11-29 at 01:44 Windows started `efsui.exe /efs /pdeconvert
  maintenance` (the conversion of files to Personal Data Encryption, a child of `svchost`),
  which used 0.8 of a core for the 26 minutes it was looked at, and still ran at 02:10. It is a
  part of Windows and was not stopped. While it ran a time benchmark had the warning "other
  processes used more than 0.5 cores" (entry 42). It was gone at 03:09, and the time was
  checked after that (entry 45). The data directory of the rig is under `Desktop`, which this conversion
  covers: a guess, not looked into, is that the files the rig writes give it work.
- Seen and not looked into: OTP logs "Cost mismatch" when the cost of a path that the mapper
  calculates is not the cost of the search (`DestinationArrivalPaths`). The logs of the baseline
  have it 45 times for the oslo cases and 85 times for norway, and in the oslo log the difference
  is 600 or 675 cost-seconds every time. The warning is written once a second at most, so there
  are more. It is in `base`, not in the steps of the series.

## Tried

### 1. accepted: ask if the stop is reached before asking if boarding is possible
- where: raptor, `DefaultRangeRaptorWorker.boardAndAlightRoute`
- result: ops raptor 0.9721 against base, results identical
- commit: cf2efa9c3a on perf/raptor-1, build step1
- note: `BitSet.get` with its helpers went from 6.7 % to 4.6 % of the ops of base; the rest is
  mostly the alighting check. `mutate` of the file: 5 places, 4 found. Not found: `&&` to `||` in the
  choice between `alightConstrainedTransferExist` and `alightOnlyRegularTransferExist`, which do
  the same in the multi-criteria search.

### 2. accepted: no alighting before the first attempt to board the pattern
- where: raptor, `DefaultRangeRaptorWorker.boardAndAlightRoute`
- result: ops raptor 0.9792 against step1 (0.9519 against base, the product of the two steps),
  results identical
- commit: f04139771a on perf/raptor-1, build step2
- note: `BitSet.get` with its helpers is 3.6 % of the ops of base now.

### 3. time check: stopped early, not conclusive
- where: raptor, step2 (f04139771a) against base, `bench --levels raptor --forks 5`
- result: raptor: no significant difference, time B/A 0.989 (99 % interval 0.608 to 1.611),
  allocated bytes 0.997, results identical, from 2+2 of the 5+5 forks
- note: stopped after 38 min: a fork took 8.5 min, so the 10 forks take 85 min, not 20. The laptop
  was in use: other processes used 1.9 to 2.8 cores during each fork, and the benchmark warns that
  the timings are not reliable. A time check on a quiet machine is still owed for steps 1 and 2.

### 4. time check: fewer instructions confirmed, time not conclusive
- where: raptor, step2 (f04139771a) against base, `bench --quick --levels raptor --counters`, 3+3
  forks
- result: time B/A 0.996 (99 % interval 0.930 to 1.066): no significant difference. Of the CPU:
  instructions 0.9709 (0.9654 to 0.9764), cycles 0.9987 (0.909 to 1.097), cache misses 1.034
  (0.879 to 1.216), branch mispredictions 1.006 (0.989 to 1.024). Results identical.
- note: the laptop was in use, and the benchmark warns that the timings are not reliable. The two
  steps remove 2.9 % of the instructions the CPU executes, against 4.8 % of the ops, and the
  cycles for an instruction went from 0.339 to 0.349: what was removed was cheap. Whether any time
  is gained is open: a time check on a quiet machine, with more forks, is still owed for steps 1
  and 2.

### 5. time check: laptop with the other programs closed, still no time gain shown
- where: raptor, step2 (f04139771a) against base, `bench --quick --levels raptor --forks 4
  --counters`
- result: time B/A 0.979 (99 % interval 0.947 to 1.011): no significant difference. Of the CPU:
  instructions 0.9751 (0.9646 to 0.9858), cycles 0.9866 (0.9549 to 1.0192), cache misses 1.001
  (0.939 to 1.068), branch mispredictions 1.003 (0.992 to 1.014). Allocated bytes 1.000. Results
  identical.
- note: other processes still used 0.5 to 1.0 cores during three of the four forks of base (the
  benchmark warns), and those forks are up to 4 % off in cycles. The four forks of step2 were not
  disturbed and agree to 0.3 % in time and cycles. The one fork of base that was not disturbed is
  as fast as the forks of step2: steps 1 and 2 gain a percent or two of time at most, and it is
  not shown.

### 6. accepted: an arrival that arrives before every destination arrival qualifies without the loop
- where: raptor, `DestinationArrivalPaths.qualify` (the destination pruning of McRaptor)
- result: ops raptor 0.8799 against step2 (geomean 0.9566; 0.8376 against base, the product of the
  steps), results identical; `accept`: 550 results identical, also repeated and on 8 threads, and
  all 9671 OTP tests pass
- commit: a148179598 on perf/raptor-1, build step6
- note: the set keeps the best arrival time of every arrival it accepted. When the arrival time is
  a criterion of the destination comparator (timetable, or arrival time forward, or departure
  time in reverse), a probe with a better arrival time than that is dominated by no element and
  by no stale `goodElement`, so the loop over the set returns true anyway. The work removed is
  the loop of `ParetoSet.qualify` with the comparator, `ParetoDominance.of` and the probe set-up.
  `DestinationArrivalPathsTest` got the new constructor argument only. For the case work apart
  from the loop: `mutate` found 8 of 9 bugs in `DestinationArrivalPaths` and
  `DestinationArrivalConfig` (the one not found only decides whether a cost-mismatch warning is
  logged), and 4 of 10 in `DestinationArrivalParetoSetComparators`: not found were `||` to `&&`
  in the comparators of lines 88, 94, 95, 103 and 106 (reverse and departure-time configurations)
  and `<` to `<=` in `lowC1RelaxedIfC2IsOptimal`. No case runs
  `DestinationArrivalConfig.createDestArrivalPathsStdSearch` (the standard search with paths).

### 7. time check: steps 1, 2 and 6 on a quiet laptop: fewer cycles, the time gain is not shown
- where: raptor, step6 (a148179598) against base, `bench --quick --levels raptor --forks 5
  --counters`, in the idle mode, started as administrator
- result: time B/A 0.997 (99 % interval 0.961 to 1.033): no significant difference. Of the CPU:
  instructions 0.9255 (0.9160 to 0.9352), cycles 0.9667 (0.9511 to 0.9826), cache misses 1.000
  (0.966 to 1.036), branch mispredictions 0.9947 (0.9849 to 1.0046). Allocated bytes 1.000.
  Results identical.
- note: no warning: other processes used 0.14 to 0.23 cores during a fork, once 0.42. The three
  steps have 16 % fewer ops, 7.4 % fewer instructions and 3.3 % fewer cycles (0.322 to 0.338
  cycles for an instruction). The verdict is of the geometric mean of the items, where a short
  search counts as much as a long one, and the gain of step 6 is in the long searches: the total
  time of a fork is 0.963 (0.922 to 1.005, the same interval over the forks, computed by hand),
  and of the third of the items that take longest (47 to 621 ms, 85 % of the time) 0.951. The
  forks of a build differed by up to 2.4 % from their mean in time. Steps 1, 2 and 6 have their
  time check now: nothing is slower, and the cycles confirm a gain of 3 %.

### 8. accepted: the pareto set of the stop arrivals keeps the criteria of its elements in an int array
- where: raptor, `McStopArrivals` with the new `StopArrivalParetoSet`, and
  `ArrivalParetoSetComparatorFactory`
- result: time raptor `B faster (12.6%)` against step6: B/A 0.874 (99 % interval 0.833 to 0.917),
  B/A of the total time 0.803 (0.762 to 0.847, computed by hand). Of the CPU: instructions 0.8087
  (0.8027 to 0.8148), cycles 0.7909 (0.7390 to 0.8464), cache misses 0.8554 (0.8004 to 0.9141),
  branch mispredictions 0.9945 (0.9863 to 1.0027). Allocated bytes 1.011. Ops raptor 1.0313
  against step6 (0.8638 against base, the product of the steps): more ops, see the note. Results
  identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9677 OTP
  tests pass
- commit: b27fe977ee on perf/raptor-1, build step8
- note: tried as a `needs time` idea in the idle mode: `bench --quick --levels raptor --forks 5
  --counters --baseline step6`, no warning (other processes used 0.13 to 0.41 cores during a
  fork). The set does what `ParetoSet.add` does, in the same order and with the same events, but
  compares a new arrival with a copy of the arrival time, round, c1 and c2 of each element in one
  `int[]`, and with a copy of the criteria of `goodElement` in fields; the arrived-on-board
  criterion of the egress and via stops still asks the element. `StopArrivalParetoSetTest` adds
  random arrivals to the new set and to a `ParetoSet` with the comparator of the factory, and
  compares the elements, the marker and the events after each.
  The ops count 3 % more work, and the processor executes 19 % fewer instructions: the gain is
  not only the memory (14 % fewer cache misses). `ParetoSet.add` calls its comparator from one
  place for every kind of set (stop arrivals, pattern rides, destination arrivals, paths), so the
  JIT compiler sees many comparators there and inlines none; the set of the stop arrivals has
  call sites of its own now, with one or two comparators. The ops do not show a call that is not
  inlined. What follows for the next ideas: the instructions of `--counters` show a difference of
  1 % (the time one of 4 %), and hot code that is shared between uses with different lambdas or
  implementations is worth a look even where the ops are few.
  The initial capacity of the set is 8 elements (16 in `ParetoSet`): the criteria take 16 bytes
  for an element, and the allocated bytes are 1.1 % more.
  The report of the benchmark first said UNEVEN: the rig compared the forks of both builds with
  each other, so a gain above 15 % looked like a disturbed fork. Fixed in the rig (ff788f6095 on
  this branch, ed2a433518 on perf-rig): a fork is compared with the forks of its own build.

### 9. accepted: a stop arrival is created when its stop accepts it, not for every candidate
- where: raptor, `McRangeRaptorWorkerState` with the new `StopArrivalCandidates`,
  `StopArrivalParetoSet.add`, `McStopArrivals`, `HeuristicsProvider`
- result: ops raptor 0.9730 against step8 (0.8405 against base, the product of the steps), and
  `B allocates less (43.3%)` (5.229 GB to 2.965 GB). Results identical; `accept`: 550 results
  identical, also repeated and on 8 threads, and all 9687 OTP tests pass
- commit: c637f400a1 on perf/raptor-1, build step9
- note: measured with the ops of the profile of step8: 62 M arrivals were created (34 M by
  transit, 29 M by transfer), the heuristic check rejected 23 M, the set of the stop got 39 M and
  accepted 6.3 M. Now `transitToStop` and `transferToStop` add a candidate to a
  `StopArrivalCandidates`: what the arrival is created from (the ride, or the arrival and the
  transfer) and its stop, arrival time, round, c1 and c2 in an `int[]`. `commit()` runs the same
  two checks in the same order on the values, and the set calls a supplier for the arrival when
  it accepts it, or when it rejects it and has a listener (the via stops need the rejected
  arrival), as the heuristic check does when the stop is debugged. The arrivals of a segment
  before (via searches) are kept in the same list, so the order is as it was. The c2 of an
  arrival by transit is asked of the stop arrival factory (`transitStopArrivalC2`): with c1 only
  the arrival has `NOT_SET` where the ride has 0.
  Three forms were tried. The first (two object slots and five values for every candidate, the
  loop in the worker state calling a method for one candidate): `B allocates less (43.0%)` but
  ops 1.0256, and in a time benchmark against step8 (5 forks, `--counters`, no warning) time B/A
  0.987 (0.959 to 1.016), no significant difference, instructions 1.0275 (1.0138 to 1.0415),
  cycles 0.9652 (0.9571 to 0.9734), cache misses 0.8330 (0.7897 to 0.8787). `-XX:+PrintInlining`
  (`RIG_JAVA_OPTS`, one fork of each build, the fork logs have it) showed why: the method for one
  candidate was "already compiled into a big method" and not inlined in the loop, a call with six
  arguments for every candidate. The second form (one object slot for an arrival by transit, the
  check written in the loop): ops 1.0080. The third, accepted, has the loop in
  `StopArrivalCandidates`, reading its arrays without a call: ops 0.9730.
  What that benchmark also showed: the cycles of the forks of a build agree to 0.5 %, the time
  does not, because the frequency of the cores differs between forks (3.43 to 3.71 GHz, cycles
  for a nanosecond). A difference of 3 % in time is below what 5 forks show, in cycles it is far
  above.
- time check, first try, no result: `bench --quick --levels raptor --forks 5 --counters
  --baseline step8 --candidate step9` (22:07 to 22:30) is UNEVEN, and fork A3 was run again
  (0.51 cores of other processes). Time B/A 0.982 (0.865 to 1.115), instructions 1.0023 (0.9767
  to 1.0287), cycles 0.9550 (0.9101 to 1.0021), cache misses 0.8430 (0.8054 to 0.8823), branch
  mispredictions 1.0316 (0.9925 to 1.0723), allocated bytes 0.571. The cores ran at 3.5 to
  3.8 GHz in the first seven forks and at 4.0 to 4.1 GHz in the last three (A3, A4, B4), which
  were 9 % faster in time for it. The benchmark started right after `accept`: the laptop was
  hot and ran slower until it had cooled, see the time check of entry 10. Fork B0 executed 4 % more
  instructions than the other four forks of step9 (2.397e11 against 2.305e11 to 2.317e11): the
  JIT compiler does not compile the same in every fork. Among the forks at the same frequency
  step9 has 5 % fewer cycles and 4 % less time than step8, but that is not a verdict.
- time check: `B faster (5.3%)` against step8, the same benchmark again (22:31 to 22:52), no
  warning (fork A1 was run again, 0.64 cores of other processes): time B/A 0.947 (99 % interval
  0.925 to 0.970), B/A of the total time 0.929 (0.907 to 0.951, computed by hand). Of the CPU:
  instructions 0.9922 (0.9751 to 1.0096), cycles 0.9246 (0.9011 to 0.9486), cache misses 0.7762
  (0.7480 to 0.8055), branch mispredictions 1.0204 (1.0026 to 1.0386). Allocated bytes 0.567.
  The cores ran at 4.1 to 4.25 GHz in all ten forks. The gain is memory: the same instructions,
  22 % fewer cache misses, 0.349 to 0.326 cycles for an instruction.

### 10. accepted: ParetoSet asks its comparator directly for the dominance in each direction
- where: raptor, `ParetoSet.add`, `qualify` and `removeDominatedElementsFromRestOfSetAndAddNewElement`
- result: ops raptor 0.9833 against step9 (0.8264 against base, the product of the steps), results
  identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9687 OTP
  tests pass
- commit: a87b62705b on perf/raptor-1, build step10
- note: `add` and `qualify` called `ParetoComparator.compare`, which calls the comparator twice,
  makes a `ParetoDominance` of the two answers and is followed by a switch on it; and they tested
  `goodElement` through three private helper methods. Now they call `leftDominanceExist` twice
  and branch on the two booleans: the same comparisons in the same order. The ops that are gone
  are those of `compare` (1.0 %), `ParetoDominance.of` (0.5 %) and the helpers (0.9 %).
  The reason to try it was the JIT log of step9 (`-XX:+PrintInlining` with `RIG_JAVA_OPTS`, the
  fork log `bench/20261127-211203-step8-vs-wt/B-0.log`): `ParetoSet.qualify` is inlined in the
  destination pruning with its loop, but the two calls of the test of `goodElement` were "failed
  to inline: virtual call", because the helper methods were shared by `add` (the pattern rides)
  and `qualify` (the destination arrivals) and saw the comparators of both. 44 M probes of a
  pass take that path. `qualify` is only used for the destination arrivals, so its own call sites
  see their comparator alone. What the time and the instructions say is in the time check below.
  `ParetoComparator.compare` and `ParetoDominance` are still used by `RaptorViaLocation` and by
  tests.
- time check: no significant difference in time, fewer instructions and cycles. `bench --quick
  --levels raptor --forks 5 --counters --baseline step9 --candidate step10` (23:29 to 23:50), no
  warning (fork B3 was run again, 0.54 cores of other processes): time B/A 0.982 (99 % interval
  0.913 to 1.055). Of the CPU: instructions 0.9418 (0.9181 to 0.9661), cycles 0.9598 (0.9349 to
  0.9855), cache misses 0.981 (0.937 to 1.027), branch mispredictions 0.997 (0.971 to 1.024).
  Allocated bytes 1.000. The ops said 1.7 % less work, the processor executes 5.8 % fewer
  instructions: the calls that are inlined now.
  The time interval is wide because the cores ran at 3.7 to 3.8 GHz in the first seven forks and
  at 4.0 GHz in the last three, as in the first time check of entry 9. Both benchmarks started
  right after `accept`, which loads all cores for twenty minutes (the build and the OTP tests);
  the benchmark of entry 9 that started after another benchmark ran at 4.1 to 4.25 GHz from the
  first fork. So the laptop is hot after `accept` and runs slower until it has cooled, about a
  quarter of an hour: a time benchmark should not start right after `accept` or a full build.
  (The "Modern Standby" events in the system log are at about the same times, 23:41 to 23:43
  here, but there was one in the benchmark at 4.1 to 4.25 GHz too, without any change.)

### 11. accepted: the trip to board is found with a binary search where the times are in trip order
- where: raptor (the code is in `application`), `TripScheduleBoardSearch`,
  `TripScheduleAlightSearch`, `TripPatternForDates`, `TripSearchTimetable`
- result: ops raptor 0.9578 against step10 (0.7916 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9689
  OTP tests pass
- commit: a9999e6d92 on perf/raptor-1, build step11
- note: the unbounded search did a binary search until 50 trips were left and then stepped
  through them (15 steps on average, 13 M searches in a pass). `TripPatternForDates` now notes,
  while it fills its arrays, whether the arrivals and the departures at every stop are in the
  order of the trips (`TripSearchTimetable.arrivalsInTripOrder()`, `departuresInTripOrder()`).
  Where they are, the trips that depart late enough are the last ones, the stepping ends at the
  first of them, and a binary search over all trips finds the same trip. Where trips overtake
  each other the search is as before (a test in each of the two search tests has such trips),
  and so is the search with a trip index bound (the standard search that is already on a trip:
  one or two steps). The alight search of the reverse searches is the mirror image.
  The flags cost two comparisons for each stop time when the transit data of a request is
  made, which is not in the raptor level; `e2e` has not been measured.
  A binary search has a branch that is hard to predict in every step, where the stepping had
  one for a search; the time check shows no more branch mispredictions for it.
- time check: `B faster (3.7%)` against step10, `bench --quick --levels raptor --forks 5
  --counters --baseline step10 --candidate step11` (00:45 to 01:07), no warning (forks B0 and B1
  were run again, 0.53 and 0.84 cores of other processes): time B/A 0.963 (99 % interval 0.932
  to 0.996), B/A of the total time 0.971. Of the CPU: instructions 0.9726 (0.9469 to 0.9991),
  cycles 0.9720 (0.9308 to 1.0150), cache misses 0.942 (0.869 to 1.021), branch mispredictions
  1.0095 (0.9814 to 1.0385). Allocated bytes 1.010. The benchmark started a quarter of an hour
  after `accept` had ended, and the cores ran at 4.0 to 4.3 GHz in all ten forks.

### 12. rejected: ask the pareto set of the stop before the destination pruning
- where: raptor, `McStopArrivals.addStopArrival`, `StopArrivalParetoSet`, `StopArrivalCandidates`
- result: ops raptor 0.9422 against step11, oslo results identical; `accept` passed (550 oslo
  results identical, also repeated and on 8 threads, all 9695 OTP tests). But
  `--dataset norway check --quick`: 1 of 161 raptor results differs, the api and routing results
  are identical
- why: it changes a recorded result. Norway case `transit-069` (Harstad to south of Oslo, 17 to
  25 hours) returns 21 raptor paths, not 22: the path with 7 transfers and c1 4049768 of
  iteration 52080 is gone. Build step11 gives the recorded result for the case, so it is this
  idea.
- note: the idea was to ask the set of the stop first (`positionOf`, cheap, rejects most) and the
  destination pruning only for a candidate the set would accept, except at stops with a listener.
  A candidate is accepted iff both pass, in either order; what differs is which candidates
  update `goodElement`, the hint of the two sets. With a transitive dominance a hint changes no
  result, and the dominance of the stop arrivals and of the destination arrivals is transitive
  if the relax function is monotone and never lowers a cost (worked out in the draft). The unit
  test `addsAnArrivalAtItsPositionOrNotAtAll` of the patch found no difference on random
  arrivals either.
  Most likely cause, NOT verified by a run: `GeneralizedCostRelaxFunction.relax` computes
  `(value * normalizedRatio) / 0x100 + slack` in `int`. With the 1.10x of this request
  (`relaxC1: f(x) = 1.10 * x + 720.0`, ratio 282/256) the product overflows for a c1 above
  7 615 000 (21 hours of generalized cost) and the relaxed cost becomes negative: an arrival that
  expensive is then never beaten on cost by one with a better c2, the dominance is no longer
  transitive, and the result depends on the order and the hints. The paths of this case cost
  3.7 to 6.1 million, with walks of 2 million each, so worse arrivals above 7.6 million during
  the search are likely. With a ratio of 4.0, the largest allowed, the limit is 5.8 hours.
  This is a bug in OTP whatever the idea: with such costs the result of today is arbitrary too.
  Fixing it (the product in `long`) changes results, so it is not done here: it needs a decision
  and a new baseline. After that fix this idea should give identical results; the code is kept
  as `../perf-rig-data/drafts/stop-set-before-destination-pruning.patch` (against step11), the
  design in `stop-set-before-destination-pruning.md`.
  Two things for the loop. `accept` checks the oslo cases only; an idea that is identical by an
  argument and not by construction needs the norway cases too, and they found this. And the
  norway graph needs a 12 GB heap: `--dataset norway check --quick` ran (2 minutes), but the
  full check of step11 (`check --build step11`, all 539 cases) was stopped by Claude Code after
  some minutes because the laptop (32 GB) was critically low on memory. It was not started
  again. So for the accepted steps 8 to 11: every 4th norway case is identical (145 of them
  with this idea on top of step11, and `transit-069` with step11 itself); the other norway
  cases are not checked.

### 13. accepted: the times of a pattern are kept by trip, then stop
- where: raptor (the code is in `application`), `TripPatternForDates`
- result: time raptor `B faster (7.8%)` against step11: B/A 0.922 (99 % interval 0.892 to 0.952),
  B/A of the total time 0.898. Of the CPU: instructions 0.998 (0.975 to 1.021), cycles 0.8863
  (0.8590 to 0.9145), cache misses 0.6385 (0.5860 to 0.6958), branch mispredictions 1.008 (0.987
  to 1.030). Allocated bytes 1.000. The ops are the same (a memory layout). Results identical;
  `accept`: 550 results identical, also repeated and on 8 threads, and all 9689 OTP tests pass
- commit: a2b8ada106 on perf/raptor-1, build step13
- note: tried as a `needs time` idea: full build, `check --quick`, then `bench --quick --levels
  raptor --forks 5 --counters --baseline step11` (02:06 to 02:28), no warning, started a quarter
  of an hour after the build; the cores ran at 3.9 to 4.2 GHz in all ten forks.
  `arrivalTimes` and `departureTimes` were `[stopPos * nTrips + tripIndex]`, the trips at a stop
  next to each other, which suited the stepping of the trip search. A ride reads the arrival of
  its trip at every stop it passes: `nTrips` ints apart, a cache line for each stop. Now they
  are `[tripIndex * nStops + stopPos]`: the stops of a trip are next to each other, and the
  binary search of entry 11 (which made this possible: its probes are far apart either way)
  reads the same trips at every stop of a route, so the cache lines of one stop serve the next.
  A third of the cache misses of the raptor level are gone. The patterns that are not in trip
  order still step through up to 50 trips, a cache line for each now; no case got slower by
  more than 1 %.
  Not tried: arrival and departure times of a trip interleaved in one array, so the departure
  that the search finds is in the cache line of the next arrivals.

### 14. rejected: ask the touched stops before the set of a stop if it is reached
- where: raptor, `McStopArrivals.hasArrivalsAfterMarker`
- result: time raptor B/A 1.003 against step13 (99 % interval 0.972 to 1.035): no significant
  difference. Of the CPU: instructions 1.014 (0.976 to 1.054), cycles 0.999 (0.953 to 1.047),
  cache misses 1.012 (0.931 to 1.100), branch mispredictions 0.998 (0.957 to 1.041). Results
  identical (`check --quick`)
- why: no gain. The idea was that the set object of every stop of every route visited is read
  from memory only to find that it has no new arrivals, and that `touchedStops.get(stop) &&
  arrivals[stop].hasElementsAfterMarker()` (the same answer, the bit set is 2 KB) saves those
  reads. The cache misses and the cycles are the same, so those reads are not where the cache
  misses are: either most stops of a visited route have no set yet, or their sets are in the
  cache. `bench --quick --levels raptor --forks 5 --counters --baseline step13` (03:12 to 03:33),
  no warning (fork B0 was run again), a quarter of an hour after the build, 3.9 to 4.2 GHz.
- note: what a `needs time` idea promises should be checked against the counters of a profile
  first, if there is a way: this one cost fifty minutes. A count of the stop positions that have
  a set, and of the sets with new arrivals, would have told.

### 15. time check: the whole series, step13 against base
- where: raptor, step13 (a2b8ada106) against base, `bench --quick --levels raptor --forks 5
  --counters --baseline base --candidate step13` (03:34 to 03:54)
- result: `B faster (25.8%)`: time B/A 0.742 (99 % interval 0.732 to 0.752), B/A of the total
  time 0.640 (8.23 s to 5.27 s for the 134 searches). Of the CPU: instructions 0.6689 (0.6536 to
  0.6846), cycles 0.6174 (0.5972 to 0.6382), cache misses 0.4485 (0.4234 to 0.4751), branch
  mispredictions 1.004 (0.982 to 1.026). Allocated bytes 0.582. Results identical.
- note: no warning, other processes used 0.13 to 0.25 cores, the cores ran at 3.9 to 4.25 GHz.
  The steps are 1, 2, 6, 8, 9, 10, 11 and 13. The searches that gained least are the arrive-by
  searches (0.86 to 0.88) and the short ones; the long searches and the paging searches gained
  most (0.53 to 0.57). The ops of the series are 0.7916 (the product of the steps, step13 has
  the ops of step11): the ops show less than half of what the time shows.

### 16. accepted: the heuristics of a stop are three values in an int array
- where: raptor, `HeuristicsProvider`
- result: ops raptor 0.9985 against step13 (0.7904 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9689
  OTP tests pass
- commit: fa5660cec8 on perf/raptor-1, build step16
- note: the provider kept a `HeuristicAtStop` object for each stop it was asked for, in an array
  of references: two reads from memory that depend on each other for every candidate checked
  against the destination (3.3 % of the time in the profile of step13). Now the min travel
  duration, the min number of transfers and the min cost of a stop are three ints next to each
  other in one array, fetched from the heuristics when a stop is first asked for, as before.
  The duration is kept plus one, so the zero of a new array is "not fetched" and the array needs
  no filling. The gain in ops is small (no accessor calls); the gain it is meant for is the
  memory, see the time check.
- time check: no significant difference. `bench --quick --levels raptor --forks 5 --counters
  --baseline step13 --candidate step16` (04:36 to 04:52), no warning, ten minutes after
  `accept`: time B/A 0.992 (99 % interval 0.952 to 1.033). Of the CPU: instructions 1.009 (0.970
  to 1.049), cycles 0.986 (0.956 to 1.016), cache misses 0.954 (0.909 to 1.000), branch
  mispredictions 0.992 (0.952 to 1.033). Allocated bytes 1.000. A few percent fewer cache
  misses at most; the step stays on its ops.

### 17. accepted: TripPatternForDates keeps what a visit of the route reads from its pattern
- where: raptor (the code is in `application`), `TripPatternForDates`
- result: ops raptor 0.9914 against step16 (0.7836 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9689
  OTP tests pass
- commit: 056b8ee79e on perf/raptor-1, build step17
- note: `stopIndex(pos)` (110 M calls in a pass, one for every stop position of every route
  visited), `slackIndex()`, `numberOfStopsInPattern()` and `transitReluctanceFactorIndex()` went
  to the `RoutingTripPattern`, one more object to read for each of the 2.9 M route visits. The
  three ints are fields now and the stop indexes an array of the `TripPatternForDates`, copied
  when the transit data of a request is made (the pattern does not hand out its array): a few
  ints for each pattern, next to time arrays of thousands. `e2e` has not been measured.
- time check: no significant difference in time, fewer cache misses. `bench --quick --levels
  raptor --forks 5 --counters --baseline step16 --candidate step17` (05:30 to 05:48), no warning,
  ten minutes after `accept`: time B/A 0.982 (99 % interval 0.947 to 1.018), B/A of the total
  time 0.976. Of the CPU: instructions 1.004 (0.972 to 1.037), cycles 0.971 (0.941 to 1.002),
  cache misses 0.905 (0.846 to 0.967), branch mispredictions 1.005 (0.973 to 1.038). Allocated
  bytes 1.000. A tenth of the cache misses were the pattern objects.

### 18. accepted: the trip search keeps the schedule of the last trip it found
- where: raptor (the code is in `application`), `TripScheduleBoardSearch`,
  `TripScheduleAlightSearch`
- result: `B allocates less (18.6%)` against step17 (2.994 GB to 2.438 GB), ops raptor 0.9955
  (0.7800 against base, the product of the steps). Results identical; `accept`: 550 results
  identical, also repeated and on 8 threads, and all 9689 OTP tests pass
- commit: d8018a23eb on perf/raptor-1, build step18
- note: `TripPatternForDates.getTripSchedule` creates a `TripScheduleWithOffset` whenever it is
  asked, and the search asked for every boarding it found (18 % of the allocated bytes of
  step17, 3.6 % of the time in the profile of step13). A search object is made for one visit
  of a route and used by one thread, and the arrivals at a stop often board the same trip: it
  keeps the last schedule with its trip index and returns it again for the same index. Several
  rides, arrivals and paths can now share one schedule object for the same trip; nothing in
  Raptor or the routing compares schedules by identity (searched for it), and the schedule only
  caches what it looks up about its own trip.
- time check: no significant difference in time, fewer cache misses. `bench --quick --levels
  raptor --forks 5 --counters --baseline step17 --candidate step18` (06:36 to 06:53), no warning,
  ten minutes after `accept`: time B/A 0.985 (99 % interval 0.956 to 1.016). Of the CPU:
  instructions 0.9955 (0.968 to 1.024), cycles 0.986 (0.960 to 1.014), cache misses 0.901 (0.866
  to 0.937), branch mispredictions 1.013 (0.980 to 1.046). Allocated bytes 0.814.

### 19. rejected: create the criteria array of a stop arrival set before its elements array
- where: raptor, `StopArrivalParetoSet` (the order of two field declarations)
- result: time raptor B/A 1.002 against step18 (99 % interval 0.967 to 1.037): no significant
  difference. Of the CPU: instructions 1.005 (0.985 to 1.025), cycles 1.004 (0.981 to 1.028),
  cache misses 0.997 (0.959 to 1.036), branch mispredictions 1.006 (0.985 to 1.027). Results
  identical (`check --quick`)
- why: no gain. The guess was that the criteria of the first elements would be in the cache line
  after the set object, and not one further on. The cache misses are the same: the two lines are
  next to each other either way and the processor fetches both. `bench --quick --levels raptor
  --forks 5 --counters --baseline step18` (07:10 to 07:30), no warning, ten minutes after the
  build.
- note: with entry 14 this is the second guess about the memory of the stop arrival sets that
  the counters did not confirm. The two that worked (13 and 17) removed reads that could be
  counted beforehand: a read for every stop of every ride, an object for every route visit.
  `compareC1Relaxed` still has a tenth of the time samples; what is slow there is most likely
  the first read of the set of a stop, which is one object in the heap for each stop whatever
  the order of its fields.

### 20. accepted: the boarding and alighting flags of a stop position are kept with its stop index
- where: raptor (the code is in `application`), `TripPatternForDates`
- result: ops raptor 0.9725 against step18 (0.7585 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, and all 9689
  OTP tests pass
- commit: 71b67723d2 on perf/raptor-1, build step20
- note: `boardingPossibleAt` and `alightingPossibleAt` asked two `BitSet` objects, 88 M times in
  a pass: an object and a `long[]` each, four more places in memory for every route visit, and
  `BitSet.get` with its helpers was 3.5 % of the ops (the ops count its assertions as if they
  ran, so that share promised more than there was). The stop index of the same stop position
  is read from an array of the `TripPatternForDates` right before (entry 17); the two flags are
  bits 30 and 29 of that int now, set from the bit sets when the transit data of a request is
  made. A stop index above 2^29 is refused there with an exception.
  The first `accept` failed with 26 OTP tests in error: the test helper `TestRouteData` gave the
  constructor `null` for the two bit sets, which were read only when a flag was asked for. The
  helper gives the bit sets of its pattern now, as `RaptorRoutingRequestTransitDataCreator`
  does; no assertion is changed.
- time check: no significant difference in time, fewer cache misses. `bench --quick --levels
  raptor --forks 5 --counters --baseline step18 --candidate step20` (08:37 to 08:58), no warning
  (forks B1 and B2 were run again), ten minutes after `accept`: time B/A 0.975 (99 % interval
  0.941 to 1.011). Of the CPU: instructions 0.991 (0.950 to 1.034), cycles 0.9833 (0.9422 to 1.0263),
  cache misses 0.922 (0.870 to 0.976), branch mispredictions 1.010 (0.968 to 1.054). Allocated
  bytes 1.000.

### 21. time check: the whole series, step20 against base
- where: raptor, step20 (71b67723d2) against base, `bench --quick --levels raptor --forks 5
  --counters --baseline base --candidate step20` (08:58 to 09:18)
- result: `B faster (30.1%)`: time B/A 0.699 (99 % interval 0.688 to 0.711), B/A of the total
  time 0.605 (8.18 s to 4.95 s for the 134 searches). Of the CPU: instructions 0.6708 (0.6502 to
  0.6922), cycles 0.5907 (0.5694 to 0.6128), cache misses 0.3354 (0.3246 to 0.3465), branch
  mispredictions 1.036 (1.003 to 1.071). Allocated bytes 0.471. Results identical.
- note: no warning, other processes used 0.14 to 0.22 cores. The steps are 1, 2, 6, 8, 9, 10,
  11, 13, 16, 17, 18 and 20. The ops of the series are 0.7585 (the product of the steps). Since
  entry 15 (step13: 0.742, total 0.640) the steps 16 to 20 added 4 points, nearly all of it
  cache misses (0.449 to 0.335 of those of base). The searches that gained least are
  `relax-priority-005` (0.92) and the arrive-by searches (0.82); the paging searches gained most
  (0.47 to 0.53).

### 22. baseline: the relaxed generalized cost is calculated with a long product
- where: raptor, `GeneralizedCostRelaxFunction.relax`
- what was wrong: `(value * normalizedRatio) / 256 + slack` in `int`. With the 1.10 of the
  datasets the product passes 2^31 for a cost above 7 615 190 (21.2 hours of generalized cost),
  and the relaxed cost was negative: the new unit test `relaxHighCost` got -5 689 591 where
  11 087 625 is right. An arrival that expensive was never beaten on cost by one with a better
  transit group priority, also not by a cheaper one. Such costs are common: 220 of the 4 849
  paths of the old norway record are above the limit (in 85 searches), and 44 of the 6 070 oslo
  paths (in 17).
- result: `rig.py diff base-before-fix base`. oslo: no result changes (550 results). norway: 74
  of 596 raptor results change, and 13 of 596 api and routing results. Raptor returns 5 133
  paths for the norway cases, not 4 849: 333 that it did not return and 49 fewer; 69 searches
  get more paths, 3 fewer. An example, `transit-004`: 13 paths, not 6, and the cheapest costs
  4 389 827, not 6 205 239. Its response has no itinerary on the first page now, where it had
  one (a guess, not checked: the cheaper paths depart after the search window of the page, and
  an itinerary filter removes the expensive one because of them; the case with
  `itineraryFilters: {debug: listAll}` would show it).
- commit: 886ecc2312 on perf/raptor-1 and 5f6dd988ca on perf-rig. Build `base` is `perf-rig`
  5f6dd988ca, recorded for oslo and norway with `--repeat --threads 8`: no difference between
  the runs.
- note: the user decided it on 2026-11-28. Build `step20` was frozen again at 886ecc2312, with
  the fix. `accept` passed there: 550 oslo results identical, also repeated and on 8 threads,
  every 4th norway case, all 9 690 OTP tests (the 9 671 of the old baseline and 19 new ones).
  All 539 norway cases are identical too, also repeated and on 8 threads. Without the fix, build
  `step20-before-fix` gives the old record for all 539 norway cases: the check that entry 12
  could not finish is done for every step of the series.
  The fix costs no work: ops raptor 1.00001 for build `step20` (886ecc2312) against
  `step20-before-fix`, 134 searches, no mismatch. Its time is not measured.
  The relaxed cost still does not fit in an `int` above 2^31, which is a cost of 1 490 hours
  with a ratio of 4: not changed.

### 23. baseline: the routing errors of a request are kept in insertion order
- where: `RoutingResult.errors` (application), a change for the rig like the other ones for
  determinism in the README
- what was wrong: the errors were a `HashSet`, returned with `Set.copyOf`: two errors came in one
  order or the other from one JVM run to the next. One recorded result has two errors: the norway
  case `transit-modes-014`, whose origin and destination are outside the graph
  (`LOCATION_NOT_FOUND` for both). Found when all norway cases were run with the patch of
  entry 12: its api and routing results differed, and it makes no raptor call. The four runs of
  all norway cases before that one had given the recorded order, so a check of all norway cases
  failed by chance, in one run of five so far.
- result: `rig.py diff` of the records before and after: oslo identical (550 results); norway:
  only `transit-modes-014`, its two errors in the order they are added (origin, destination).
- commit: 624603e6b9 on perf/raptor-1 and 361eefe0df on perf-rig. Build `base` is `perf-rig`
  361eefe0df, recorded for oslo and norway with `--repeat --threads 8`: no difference between
  the runs.
- note: build `step20` is frozen again at 624603e6b9. `accept` passed there: 550 oslo results
  identical, also repeated and on 8 threads, every 4th norway case, all 9 690 OTP tests. The check
  of all norway cases was stopped by the session at 323 of 539 cases, the machine was low on
  memory. The 323 are identical (`rig.py --dataset norway diff base check-step20`), with
  `transit-modes-014` among them; the 216 that are left are under "Owed". The code without this
  change gave the record of entry 22 for all 539.

### 24. check: the steps 1 to 20 for regressions
- where: raptor, the 12 steps of `perf/raptor-1`, on 2026-11-28 after the series
- result: nothing found. What was checked:
  - all norway cases. Without the fixes (build `step20-before-fix`): the old record for all 539
    cases. With the fix of entry 22 (886ecc2312): the record for all 539, also repeated and on 8
    threads.
  - what the oslo cases execute of the code the series changed (`rig.py coverage`, all cases):
    all of it but three scanning methods of the trip search, the comparator of c1 and c2 without
    a relaxed cost (`ofCompareC1AndC2`), `createDestArrivalPathsStdSearch`, and accessors of the
    tests. The scanning methods run for a pattern whose times are not in trip order, and for the
    bounded search of a forward standard search: no oslo case has either.
  - the scanning methods, with `departuresInTripOrder()` and `arrivalsInTripOrder()` of
    `TripPatternForDates` returning false for the run, so every unbounded search scans: 550 oslo
    results identical.
  - `rig.py mutate`, 16 bugs in the executed code of the 13 files the series changed, all oslo
    cases: 12 found. Two of the others are in lines of upstream that the series did not change
    (`DestinationArrivalParetoSetComparators:92`, the comparator of a configuration no case
    uses; `TripScheduleAlightSearch:201`), and two can not change a result
    (`TripPatternForDates:157`: a pattern with two equal times is scanned;
    `StopArrivalParetoSet:371`: the shortcut then also rejects an arrival that is equal to
    `goodElement`, which the loop rejects too).
  - a bug at the bound of each new binary search: `>=` to `>` in `findFirstBoardingInTripOrder`
    changes 102 of 550 api results; `<=` to `<` in `findLastAlightingInTripOrder` changes none.
    Every search of the cases runs forward (497 of 497 raptor calls of the oslo record are
    `Mc-DP`), so the alight search runs in the reverse heuristic search only, and the cases do
    not check its bound. The unit tests do
    (`TripScheduleAlightSearchTest.findLastTripWithTheMinimumPossibleSlack`).
  - a random test, not kept: the binary search against the scan for 4 000 timetables in trip
    order (3 485 with equal times), every time and stop, both directions: 7 729 420 searches, the
    same trip in each.
  - the OTP tests on the branches without the rig (below): `backup/raptor-perf` 9 689 tests, 2
    failing, the two config loader tests that fail on Windows without the fix of e0abef8d2b;
    `backup/raptor-perf-and-fixes` 9 690 tests, none failing.
- note: the steps as they could go upstream are two branches off dev-2.x 9dcae85fe9, without the
  rig, the changes for determinism and the bindings for the rig: `backup/raptor-perf`
  (1a352817e7), the 12 steps as `perf:` commits, and `backup/raptor-perf-and-fixes` (e31a636d9e),
  with two `fix:` commits on top: the config loader tests on Windows, and the relaxed cost of
  entry 22. The rig can not check them as they are: a result of OTP without the changes for
  determinism is not the same in every run.

### 25. accepted: a stop arrival is checked against the pareto set of its stop before the destination pruning
- where: raptor, `McStopArrivals.addStopArrival`, `StopArrivalParetoSet` (`positionOf` and
  `addAt`), `StopArrivalCandidates.commit`, the new `StopArrivalFilter`
- result: ops raptor 0.9410 against step20 (0.7138 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9696 OTP tests pass. All 539 norway cases are identical too
  (`check-step25`).
- commit: 8c8c49f4ad on perf/raptor-1, build step25
- note: the idea of entry 12 again, with its patch as it was: entry 22 removed what made it give
  another result. A candidate is accepted if the destination pruning does not reject it and the
  set of its stop accepts it. The set is asked first now (`positionOf`, which changes no
  element), and the destination pruning only for a candidate the set would accept; a stop with
  a listener and a stop without a set keep the old order. The destination pruning is asked for
  a quarter of the candidates it was asked for: `HeuristicsProvider.qualify` went from 2.79 % to
  0.66 % of the ops of step20, and `ParetoSet.qualify`, the comparator of the destination
  arrivals and `DestinationArrivalPaths.qualify` with it; `positionOf` has 3.8 % where `add` had
  2.7 %. 75 of the 134 searches do less work (to 0.765, `relax-priority-005`) and 37 more (to
  1.039, `transit-029`): a search that the destination pruning rejects most candidates of now
  asks the sets first.
  Which test is asked first changes which candidates update `goodElement`, the hint of the two
  sets, and nothing else. A hint changes no result if the dominance is transitive, and it is:
  the argument, with the relaxed cost and the transit group priority, is in
  `../perf-rig-data/drafts/stop-set-before-destination-pruning.md` ("Transitivity"). It needs a
  relax function that is monotone and never lowers a cost, which is true since entry 22.

### 26. accepted: the pattern rides have a pareto set of their own, which creates a ride when it accepts it
- where: raptor, `MultiCriteriaRoutingStrategy.board`, the new `PatternRideParetoSet` and
  `PatternRideCriteriaComparator`, `PatternRideFactory.rideC2`, `McRangeRaptorConfig`
- result: `B allocates less (21.8%)` against step25 (2.438 GB to 1.906 GB in a pass; each of
  the three forks of a build allocates the same to four digits), ops raptor 0.9950 (0.7102
  against base, the product of the steps). Results identical; `accept`: 550 results identical,
  also repeated and on 8 threads, every 4th norway case, and all 9700 OTP tests pass
- commit: d260a2f54e on perf/raptor-1, build step26
- note: a ride was created for every boarding and offered to a `ParetoSet`, which rejected 11.2 M
  of the 15.4 M in a pass (counted with the ops of the profile of step13, and again with
  counters in step25: 15.38 M offered, 4.28 M accepted). `board` now asks the set with the
  criteria of the ride (`positionOf`: trip sort index, relative c1, and the c2 the factory
  would give the ride), and creates the ride when the set accepts it, or when it is rejected
  and the set has a listener (the debugger). The set does what `ParetoSet.add` does, in the
  same order and with the same events, on a copy of the criteria of each element in an `int[]`;
  `PatternRideParetoSetTest` adds random rides to it and to a `ParetoSet` with the comparator
  of the rides and compares the elements and the events after each. The two `ParetoComparator`
  methods of the rides are only used by tests now.
  The comparator of the rides was called through `ParetoSet.add`, whose call sites see the
  comparators of the destination arrivals and the paths too (in the JIT log of step9 it was
  "failed to inline: virtual call", and a compiled method of its own with 1.5 % of the samples
  of step25). The new set has call sites of its own. What that gives is for the time check to
  show: the ops do not count a call.

### 27. accepted: a stop arrival that its stop is known to reject is not kept as a candidate
- where: raptor, `StopArrivalCandidates.addTransitArrival` and `addTransferArrival`,
  `McStopArrivals.isRejected`, `StopArrivalParetoSet.isDominatedByGoodElement`
- result: ops raptor 0.9657 against step26 (0.6859 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9708 OTP tests pass
- commit: 985d751e4a on perf/raptor-1, build step27
- note: every candidate was added to a `StopArrivalCandidates` and read back by `commit()`, which
  asks the set of its stop. The first test of the set, whether `goodElement` dominates the
  candidate, is now made when the candidate is found, and a candidate it dominates is not kept:
  40.9 M of the 61.9 M candidates of a pass (counted with the ops of `nextIndex` in the two
  builds). `commit()` tests the others again, since the set may have changed. The ops that are
  gone are those of keeping a candidate and committing it (`commit` -3.0 % of the ops of step26,
  `positionOf` -1.9 %, `addStopArrival` -1.1 %, `nextIndex`, the two `add...Arrival` and
  `Arrays.fill` -2.4 %); the test costs 4.6 % (`isRejected`, `isDominatedByGoodElement` and
  the comparator). 76 of the 134 searches do less work (to 0.934) and 29 more (to 1.016).
  Why the results are identical: `goodElement` is an element of the set or was dropped for one
  that dominates it, so with a transitive dominance an element rejects the candidate at the
  commit, whatever was added in between (`../perf-rig-data/drafts/reject-candidate-when-found.md`
  and the "Transitivity" of entry 25). A set with a listener answers that it does not know, so a
  listener is told of every rejected arrival as before, and so does a stop without a set. New
  tests: `StopArrivalParetoSetTest.anArrivalThatIsDominatedStaysRejected` on random sequences,
  and `StopArrivalCandidatesTest.aCandidateItsStopRejectsIsNotKept`; the lists of
  `StopArrivalCandidatesTest` get stop arrivals where they got `null`.

### 28. time check: the steps 25, 26 and 27 against step20: less total time, not for every search
- where: raptor, step27 (985d751e4a) against step20, `bench --quick --levels raptor --forks 5
  --counters --baseline step20 --candidate step27` (19:53 to 20:10)
- result: `no significant difference` for a search: time B/A 0.996 (99 % interval 0.982 to
  1.011). B/A of the total time 0.948 (4.79 s to 4.55 s for the 134 searches). Of the CPU:
  instructions 0.8462 (0.8300 to 0.8628), cycles 0.9445 (0.9225 to 0.9670), cache misses 0.7956
  (0.7553 to 0.8381), branch mispredictions 1.1157 (1.0942 to 1.1377, `B more`). Allocated bytes
  0.706. Results identical.
- note: no warning: other processes used 0.12 to 0.34 cores, the forks of a build agree to 1.2 %
  in time, and a core ran at 0.99 of its best speed before the benchmark (0.87 after it). By the
  rule the three steps stay accepted: nothing is `B slower`.
  But the gain is not everywhere. The medians of the items over the forks, by the time of the
  item in step20: the 27 searches of 47 ms or more (3.31 s of the 4.79 s) are 0.918 in total;
  the 56 searches of 10 to 47 ms (1.28 s) are 1.016 in total, though they do less work (the
  geometric mean of their ops is 0.971 in step25 and 0.995 in step27); the 51 searches below
  10 ms (0.20 s) are 1.020 with the same ops. Searches whose ops are the same in all three
  steps are up to 9 % slower: `transit-077` 1.079 (ops 0.997, 0.995, 0.999), `area-009` 1.091,
  `transit-061` 1.072. So an op costs more than it did: 0.291 cycles for an instruction in
  step20 and 0.325 in step27, and 14 M more branch mispredictions in a pass (129 M to 143 M).
  Which step it is, is not measured: the time of each step alone is owed for that. Two
  guesses, each with what would settle it. The stop set is asked before the destination
  pruning since step25, and reading the set of a stop from memory costs more than the
  destination pruning did for a search that the pruning rejected most candidates of (a time
  benchmark of step25 against step20; the items above are the ones with the most ops in
  step25). Or the JIT compiler inlines less in one of the hot loops since the code changed (a
  fork of each build with `-XX:+PrintInlining`: `bench/20261128-201...-step20-vs-step27`).

### 29. time check: the steps 25 and 27 alone: step25 costs the shorter searches time
- where: raptor, `bench --quick --levels raptor --forks 3 --counters`, step25 against step20
  (20:21 to 20:31) and step27 against step26 (20:31 to 20:41)
- result: step25 against step20: `no significant difference`, time B/A 1.019 (99 % interval
  0.990 to 1.048), B/A of the total time 1.004; instructions 0.9759 (0.9554 to 0.9969), cycles
  0.991, cache misses 1.020 and branch mispredictions 1.022, none of the three significant.
  Step27 against step26: `no significant difference`, time B/A 0.998 (0.977 to 1.019), B/A of
  the total time 0.962; instructions 0.8790 (0.8528 to 0.9061), cycles 0.971 (0.931 to 1.013),
  cache misses 0.890 (not significant), branch mispredictions 1.0930 (1.0578 to 1.1294, `B
  more`), allocated bytes 0.904. Results identical in both.
- note: no warning in either (other processes 0.11 to 0.43 cores). Three forks, so the interval
  of a search is wide; the sums over many items say more. By the time of an item in step20
  (the classes of entry 28), B/A of the total time and of the ops (geometric mean):
  - step25: below 10 ms 1.020 (ops 0.997), 10 to 47 ms 1.033 (ops 0.971; 31 of the 56 items are
    more than 3 % slower, 5 more than 3 % faster), 47 ms or more 0.992 (ops 0.925).
  - step27: below 10 ms 1.017 (ops 0.999), 10 to 47 ms 1.002 (ops 0.995), 47 ms or more 0.942
    (ops 0.957; 21 of the 27 items are more than 3 % faster).
  - step26, from entry 28 divided by the two: about 0.98 in each class.
  So step25 is no gain in time: it is 6 % fewer ops, 2.4 % fewer instructions, and 2 to 4 %
  more time for the searches below 47 ms. What it changed is which memory a candidate reads
  first: the set of its stop (an object and an array for each stop, 62 M candidates) where it
  was the destination pruning (12 bytes for a stop in one array, and one small set), which
  rejected a third before the set was read. The ops count both reads the same. Step27 removes
  12 % of the instructions and gains 6 % for the long searches, with 12 M more branch
  mispredictions in a pass (the test of the candidate when it is found), and nothing for the
  shorter ones. By the rule both steps stay (nothing is `B slower`), and step25 is what step27
  builds on. The idea that follows from it is the first of the list: the test at the found
  candidate without reading the set.
  For the next ideas: fewer ops in exchange for a read of a set, a ride or an arrival from
  memory is no gain; the ops of a time-neutral step can hide a loss for the shorter searches,
  so look at the classes, not only at the totals.

### 30. accepted: a stop arrival that is found is tested against one array for all stops
- where: raptor, `McStopArrivals.isRejected` and `addStopArrival`,
  `StopArrivalParetoSet.copyDominatingCriteria`, `StopArrivalCandidates`
- result: ops raptor 0.9855 against step27 (0.6759 against base, the product of the steps),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9708 OTP tests pass
- commit: b2055ddede on perf/raptor-1, build step30
- note: the idea of entry 29. Since step27 every candidate that is found is tested against the
  `goodElement` of the set of its stop, which is a read of the set object for each of 62 M
  candidates. `McStopArrivals` now keeps a copy of the criteria of that element for each stop in
  one `int[]` (arrival-time, round plus one, c1 and c2: 16 bytes for a stop, zero for "none"),
  and `isRejected` reads the array only. The copy is made whenever a set rejects an arrival at
  the commit, the only time its `goodElement` changes, so the test answers as in step27 for a
  set without a listener. A set that compares the arrived-on-board criterion (the stops of a
  via connection) gives no copy now, and its candidates are all kept. The ops that are gone are
  those of reaching the set and its fields (`isDominatedByGoodElement`, `goodElementIsBetter`
  and `newValueIsBetterThanGoodElement` -5.0 % of the ops of step27, the old `isRejected`
  -1.3 %; the new one +4.5 %, the copy +0.4 %).
  It is accepted on the ops, but what it is for is the time of the searches below 47 ms, which
  the ops do not show: the time check against step27 is owed. A search allocates 16 bytes more
  for each stop of the graph: look at the shortest searches there.

### 31. time check: step30 against step27 shows nothing, and step30 is reverted
- where: raptor, step30 (b2055ddede) against step27, `bench --quick --levels raptor --forks 5
  --counters --baseline step27 --candidate step30` (21:08 to 21:26)
- result: `no significant difference`: time B/A 1.005 (99 % interval 0.994 to 1.016), B/A of the
  total time 1.003. Of the CPU: instructions 1.0150 (0.9987 to 1.0316), cycles 1.003 (0.980 to
  1.027), cache misses 1.013 (0.983 to 1.044), branch mispredictions 0.995 (0.978 to 1.013).
  Allocated bytes 1.011. Results identical. By the time of an item in step20, B/A of the total
  time: below 10 ms 1.005, 10 to 47 ms 1.006, 47 ms or more 1.001
  (`../perf-rig-data/drafts/tools/timeclasses.py <bench dir> [<ops bench dir>]` prints these).
- why reverted: step30 was a guess about memory, accepted on its ops (0.9855) though what it was
  for was time: that reading the set of a stop for the test of every found candidate is what
  costs the shorter searches time. The benchmark says it is not: with the test on one array
  for all stops and no read of the set, no class of searches is faster, the cycles are the
  same, and a search allocates 16 bytes more for each stop of the graph. It is the third guess
  about the memory of the stop arrival sets that the counters did not confirm (entries 14 and
  19). A change that only moves ops is not a gain, so it is out: `git revert` as 3bc5bee27e,
  after which the sources are those of step27 (`git diff 985d751e4a 3bc5bee27e` is empty for
  the sources), so build `step27` is the build of the branch. The code is
  `../perf-rig-data/drafts/dominating-criteria-in-one-array/apply.py`.
- note: no warning (other processes 0.12 to 0.26 cores, a core at 1.00 of its best speed before
  and 0.94 after). What entry 29 found still stands, and its cause is open: step25 makes the
  searches below 47 ms slower, and it is not the read of the set. What is left to explain it: a
  candidate that the destination pruning rejects (most candidates of a search with a
  destination close by, a guess) is now also tested against the set of its stop, when it is
  found and at the commit, before the pruning rejects it. Count that before the next idea about
  it: for the slow items of entry 28 and for the long ones, how many candidates the test at the
  found candidate, the set at the commit and the destination pruning each reject.

### 32. count: where the candidates for stop arrivals are rejected, by the kind of search
- where: raptor, build step27 with temporary counters
  (`../perf-rig-data/drafts/tools/count_candidates_apply.py`), one pass of `check --quick`, for
  all 133 cases, for 21 medium cases that entry 28 found slower, and for 8 long cases
- result: `../perf-rig-data/drafts/count-candidates-step27.txt`. All cases: 63.2 M candidates
  found, 41.8 M rejected when found, 21.4 M kept; at the commit 6.1 M are for a stop without a
  set or with a listener (4.7 M pruned by the destination, 0.9 M rejected by the set) and
  15.3 M for a stop with a set (8.5 M rejected by the set, then 2.4 M pruned); 5.0 M accepted.
  The 21 medium cases: 4.1 M found, 1.2 M rejected when found (29 %), 2.9 M kept, of which
  2.2 M go to a stop without a set or with a listener (1.7 M pruned), and 0.18 M are accepted.
  The 8 long cases: 29.6 M found, 22.8 M rejected when found (77 %), 6.8 M kept, 6.2 M of them
  for a stop with a set (3.4 M rejected by the set, 0.8 M pruned), 2.2 M accepted.
- note: this is what entry 29 asked for. A search with the destination close by reaches stops
  for the first time, where no set can reject anything, and the destination pruning rejects
  three of four of its candidates; a long search goes over the stops it has reached again and
  again, and the sets reject most. The steps 25 and 27 are made for the second kind. For the
  first kind every candidate now passes the test of step27, is kept, and is read back at the
  commit before the pruning rejects it, where step20 asked the pruning first. Whether that is
  the 2 to 4 % of entry 29 is for the idea that follows from it to show: the pruning when the
  candidate is found.

### 33. accepted: the destination pruning is asked when a candidate is found
- where: raptor, `StopArrivalCandidates` (`isPruned`, `commit`),
  `HeuristicsProvider.rejectDestinationArrivalEarly`, `DestinationArrivalPaths.numberOfArrivalsAdded`,
  `StopArrivalFilter.none`
- result: ops raptor 0.9938 against step27 (0.6816 against base, the product of the steps;
  geometric mean of the searches 0.987: 79 do less work, to 0.913, and 35 more, to 1.112),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9710 OTP tests pass
- commit: 55ee06be6c on perf/raptor-1, build step33
- note: the idea that entry 32 gave. A candidate that passes the test of step27 is now tested
  against the destination too when it is found, and kept only if it passes. The answer of the
  heuristics for a candidate can only change when a destination arrival is added, so `commit()`
  asks them again only if `numberOfArrivalsAdded` of the destination arrivals is another one
  than when the first candidate of the list passed; else it passes a filter that rejects
  nothing. Exact: a candidate the pruning rejects when it is found is rejected by it at the
  commit, since the destination arrivals only get better, and before step25 the pruning was
  asked first for every candidate, with no event for a listener; a candidate that is kept is
  tested again whenever its answer could have changed. Not when stop arrivals are debugged
  (`canRejectArrivalsEarly`): the debugger logs what the heuristics reject, with the arrival.
  `StopArrivalCandidatesTest.aCandidateTheHeuristicsRejectIsNotKept` has a candidate found
  before and one after the destination is reached.
- time, three forks of the code of the step (build `try33`) against step27, `bench --quick
  --levels raptor --forks 3 --counters` (21:41 to 21:51), no warning: `no significant
  difference`, time B/A 0.965 (99 % interval 0.923 to 1.009), B/A of the total time 0.967.
  Instructions 1.004, cycles 0.992, cache misses 1.012, branch mispredictions 0.982, none
  significant. By the time of an item in step20, B/A of the total time: below 10 ms 0.954 (29
  of the 51 items more than 3 % faster, 4 slower), 10 to 47 ms 0.948 (40 of 56 faster, none
  slower; their ops 0.977), 47 ms or more 0.976 (8 of 27 faster, 1 slower; ops 0.999). So the
  searches that step25 made slower (entry 29: 1.033) gain here what they lost and more, and the
  long ones lose nothing. One fork of step27 was 3 % slower than the other two: five forks
  are owed.

### 34. accepted: the trip search starts at the trip it found last
- where: raptor (the code is in `application`), `TripScheduleBoardSearch.findFirstBoardingInTripOrder`
- result: ops raptor 0.9808 against step33 (0.6685 against base, the product of the steps; 118
  of the 134 searches do less work, to 0.958, and 1 more, to 1.003), results identical;
  `accept`: 550 results identical, also repeated and on 8 threads, every 4th norway case, and
  all 9711 OTP tests pass
- commit: 74ff4ed050 on perf/raptor-1, build step34
- note: a search object lives for one visit of a route and keeps the index of the last trip it
  found (entry 18). Before the binary search it now tests that trip, and then the trips at a
  distance of 1, 2, 4 and so on from it, until the trip to board is between two of them. With
  the departures in trip order the trip to find is the first one that departs late enough,
  whatever is tested, so it is the same trip (`TripScheduleBoardSearchTest.
  tripFoundDoesNotDependOnTheTripFoundBefore`, and a simulation of 120 000 searches against the
  plain binary search in `../perf-rig-data/drafts/trip-search-from-last-trip.md`). The ops of
  `findFirstBoardingInTripOrder` are 39 % fewer and those of `TripPatternForDates.departureTime`
  31 %: 3.5 probes of the timetable for a search where there were 6.6 (the calls of
  `departureTime` in a pass are 105 M where they were 152 M, of which 50 M read the time of a
  trip that is boarded; 15.4 M searches). A fifth of the searches are the first of their visit
  and have no trip to start at; the others take 2.8 probes on average (if a first search takes
  the 6.6 of before), 2 for the same trip again or the next one, and as many as the binary
  search or more for a trip far from the last. Only the board search: every search of the cases runs forward. What it gives in time
  is for the time check: a probe is a branch the processor can not predict.

### 35. accepted, a stack of four: the route loop counts the stop positions, the transfers read the arrivals once, a cheaper test for an access arrival, the exact-match search is its own empty event
- where: raptor, `DefaultRangeRaptorWorker.boardAndAlightRoute` (and `patternStopIterator` of
  the calculators, which is gone), `McRangeRaptorWorkerState.transferToStops`,
  `MultiCriteriaRoutingStrategy.board`, `TripScheduleExactMatchSearch`
- result: ops raptor 0.9621 against step34 (0.6432 against base, the product of the steps; 125 of
  the 134 searches do less work, none more), and `B allocates less (10.6%)` (1.697 GB to
  1.517 GB in a pass, each of the three forks of a build the same to four digits). Results
  identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th norway
  case, and all 9710 OTP tests pass
- commits, one for each idea, on perf/raptor-1; build step35 is the last of them:
  - 17b50ec578: the route loop counts the stop positions itself. It asked the calculator for an iterator
    of the stop positions for every visit of a route and called `hasNext` and `next` for each
    of the stop positions; now it counts an index and takes the position from the front in a
    forward search and from the back in a reverse search. 1.56 % of the ops of step34, and
    4.4 % of the sampled allocated bytes (`intIncIterator`). `patternStopIterator` had no other
    user and is removed with its two tests.
  - 441f37d000: `transferToStops` copies the new arrivals of the from-stop to an array of the state once,
    and each transfer of the stop loops over the array, where every transfer iterated
    `listArrivalsAfterMarker` again. The candidates are found in the same order. 1.99 % of the
    ops, and 2.7 % of the sampled allocated bytes (the lambda of `elementsAfterMarker`).
  - b076e8e05a: `board` asks `prevArrival.previous() == null && prevArrival.arrivedBy(ACCESS)`: only an
    access arrival has no previous arrival, and `arrivedBy` is an interface call that was not
    inlined, for every boarding. 0.19 % of the ops.
  - 0e64c0007f: `TripScheduleExactMatchSearch` is the empty event it returns for a trip that is not
    within the slack, where it created an `EmptyBoardOrAlightEvent`. 0.05 % of the ops, 4.2 %
    of the sampled allocated bytes.
- note: each is identical by construction; tried and accepted together to share one `accept`,
  though the first two show alone. The drafts are in `../perf-rig-data/drafts/`
  (`route-loop-counts-stop-positions`, `transfers-read-arrivals-once`,
  `board-asks-access-arrival-without-a-call`, `exact-match-search-is-its-empty-event`). In the
  sampled bytes `TripScheduleSearchFactory.create` is 2.5 % lower too, which none of the four
  changes: not looked into (a guess: the JIT compiler removes the allocation of the search in
  some visits now).

### 36. time check: the steps 33, 34 and 35 against step27: faster in every class of searches
- where: raptor, step35 (0e64c0007f) against step27, `bench --quick --levels raptor --forks 5
  --counters --baseline step27 --candidate step35` (23:05 to 23:22)
- result: `B faster (8.1%)`: time B/A 0.919 (99 % interval 0.896 to 0.943), B/A of the total time
  0.901 (4.58 s to 4.13 s for the 134 searches). Of the CPU: instructions 0.9495 (0.9242 to
  0.9754), cycles 0.8969 (0.8707 to 0.9239), cache misses 0.9171 (0.8700 to 0.9669), branch
  mispredictions 0.8173 (0.7952 to 0.8399), each `B less`. Allocated bytes 0.881. Results
  identical.
- note: no warning: other processes used 0.11 to 0.21 cores, and a core ran at 0.95 of its best
  speed before the benchmark and 0.91 after it. By the time of an item in step20, B/A of the
  total time: below 10 ms 0.936 (37 of the 51 items more than 3 % faster, 3 slower), 10 to
  47 ms 0.898 (53 of 56 faster, none slower), 47 ms or more 0.900 (26 of 27 faster). With entry
  28 (the same classes): against step20 the searches below 10 ms are 0.955, those of 10 to
  47 ms 0.912 and those of 47 ms or more 0.826, so what step25 cost the shorter searches
  (entry 29) is more than taken back. The ops of the three steps are 0.9938, 0.9808 and 0.9621
  (0.9378 together) and the instructions 0.9495, but the cycles are 0.897: what was removed was
  dear, a fifth of the branch mispredictions (144 M to 117 M in a pass) and a twelfth of the
  cache misses. Which step gives what is not measured; the trip search (step34) is the one
  that removes branches that can not be predicted, and step35 a tenth of the allocated bytes.

### 37. count: what a hint from the candidates that are kept would catch
- where: raptor, `StopArrivalCandidates` and `McStopArrivals`, temporary counters in the code of
  step35 (`../perf-rig-data/drafts/tools/count_pending_apply.py`, never committed), one pass of
  `check --quick --tests none`; the hint was counted, not used, and the results were identical
- result: `../perf-rig-data/drafts/count-pending-step35.txt`. In a pass 63.2 M candidates are
  found (34.2 M by transit, 29.0 M by transfer), 22.7 M pass the test of `goodElement`, the
  destination pruning rejects 9.7 M of those when they are found, and 13.0 M are kept (4.6 M by
  transit, 8.4 M by transfer). At the commit the set of the stop rejects 7.8 M of the kept ones
  and the destination pruning 55 357; 5.1 M are accepted.
- note: the hint of a stop is the criteria of a candidate that was kept for it; a candidate is
  caught when it is not better than the hint in time, round or c1 and has the same c2. With
  "the last candidate kept" as the hint, 8.04 M of the 22.7 M candidates are caught before the
  destination pruning is asked (35 %), and 5.06 M of them would have been kept (39 % of the
  kept ones, 64 % of what the set rejects at the commit). The other rules catch less: "the one
  with the earliest time" 7.89 M (4.86 M kept), "the first, until one is not worse in any
  criterion" 5.19 M (2.68 M), "the one with the lowest cost" 4.44 M (2.42 M). 1.28 M of the
  8.04 M are for a stop that has no set when the candidate is found. Why so many: the routes of
  a round arrive at the same stops one after the other, and each candidate is compared with the
  set as it was before the round, so only an element from an earlier round can reject it.

### 38. accepted: the stop of a candidate that is kept expects it, and rejects the candidates that are not better when they are found
- where: raptor, `StopArrivalParetoSet.expectArrival` and `isNotBetterThanExpectedArrival`,
  `McStopArrivals.isRejected`, `expectStopArrival` and `addStopArrival`,
  `StopArrivalCandidates.addTransitArrival`, `addTransferArrival` and `clear`
- result: ops raptor 0.8633 against step35 (0.5553 against base, the product of the steps; 112 of
  the 134 searches do less work, to 0.778, and 7 more, to 1.013), results identical; `accept`:
  550 results identical, also repeated and on 8 threads, every 4th norway case, and all 9722
  OTP tests pass
- commit: c980397221 on perf/raptor-1, build step38
- note: the count is entry 37 and the design, with why the results stay identical, is
  `../perf-rig-data/drafts/kept-candidate-is-a-hint.md`. The set of a stop keeps the criteria of
  the candidate that was kept for it last, the arrival it expects (four ints; the set is created
  when the first candidate of a stop is kept). A candidate that is not better than the expected
  arrival in time, round or c1 and has the same c2 is dropped when it is found. The expected
  arrival is committed before any such candidate would be: if it is accepted, it or the element
  that drops it rejects the candidate; if the set rejects it, the same element rejects the
  candidate; if the destination pruning rejects it at the commit, the pruning rejects the
  candidate in the same loop, and the set forgets what it expected. A set with a listener or
  with the arrived-on-board criterion expects nothing. Two orders were tried: the test of
  `goodElement` first and then the expected arrival gave ops 0.9283; the expected arrival first
  gave 0.8633 and is what is accepted. The expected arrival catches most of what `goodElement`
  caught, with four comparisons where `goodElement` takes two calls of the comparator: the ops
  of `isDominatedByGoodElement` fell from 2.52 % of the level to 0.46 %, so about four of five
  found candidates go no further than the expected arrival (a guess from the ops of that
  method; a count of the calls would say). The searches that do more work are those where
  little is caught (`transit-local-029` 1.013, `banned-lines-005` 1.009).
  Two tests were adapted to it, in what they add, not in what they assert:
  `StopArrivalCandidatesTest.growsAndIsEmptyAfterClear` added 1 000 candidates that were each
  later and dearer than the one before, which are not kept any more, and now adds candidates
  that are each earlier and dearer; `aCandidateTheHeuristicsRejectIsNotKept` adds the candidate
  that the heuristics reject at another stop than the one that expects an arrival. New tests:
  `aCandidateThatIsNotBetterThanAKeptOneIsNotKept`, `aCandidateThatIsDroppedIsNotExpected`,
  and in `StopArrivalParetoSetTest` `anArrivalThatIsNotBetterThanAnExpectedOneIsRejected`
  (random sequences, the three comparators), `expectsAnArrivalUntilItIsForgotten` and
  `aSetWithAListenerOrTheArrivedOnBoardCriterionExpectsNoArrival`.

### 39. count: the candidates of step38, a second expected arrival, and how the destination pruning answers
- where: raptor, `StopArrivalCandidates`, `McStopArrivals` and `DestinationArrivalPaths.qualify`,
  temporary counters in the code of step38 (`../perf-rig-data/drafts/tools/count_step38_apply.py`,
  never committed), one pass of `check --quick --tests none`; results identical
- result: `../perf-rig-data/drafts/count-step38.txt`. Of the 63.2 M candidates found in a pass,
  the expected arrival of step38 catches 44.4 M (70 %), `goodElement` 2.9 M of the 18.8 M that
  are left, the destination pruning 7.9 M of the 15.9 M after that, and 8.1 M are kept (13.0 M
  in step35); the set rejects 3.0 M of them at the commit (7.8 M in step35).
- note: a second expected arrival would catch 3.4 to 3.6 M more, 1.0 M of which are kept now.
  The destination pruning: 13.5 M calls of `DestinationArrivalPaths.qualify`, 6.4 M answered
  `true`: 4.1 M by the best arrival time (step6) and 2.3 M by the set, which compares an arrival
  that no element dominates with every element in both directions; the set has 25 arrivals on
  average at those calls. 1.57 M of the 2.3 M have a cost (0.62 M) or a number of transfers
  (0.94 M more) below that of every destination arrival accepted so far. None of the 7.1 M
  that are answered `false` has. In the ops of step38 `ParetoSet.qualify` is 2.1 % and the
  comparator of the destination arrivals with what it calls 5 % or more (`lambda$paretoComparator$13`
  1.65 %, `iterDepartLate` 1.24 %, `iterationDepartureTime()` 1.00 %, `arriveEarly` 0.73 %,
  `arrivalTime()` 0.58 %).
  Also seen in the profile and the JIT log of step38 (`profile/20261129-001835-step38`, 2 444
  raptor samples where step35 had 2 724): the alighting loop is a compiled method of its own
  now (10.0 % of the multi-criteria samples) with `transitToStop` inlined in it, and it calls
  `addTransitArrival` (5.2 %); `positionOf` 9.0 %, `HeuristicsProvider.qualify` 6.7 %, the trip
  search 5.7 %, `board` 5.1 %, `addTransferArrival` 5.0 %, `transferToStop` 3.8 %. `goodElement`
  of a stop set is mostly not set any more (`goodElementIsBetter` is "too big" to inline in
  `isDominatedByGoodElement`: the call is made for less than a quarter of the calls of that
  method), because the candidates that set it at the commit are caught before they get there.

### 40. accepted: the destination pruning answers without the set for an arrival with fewer transfers or a lower cost than every destination arrival
- where: raptor, `DestinationArrivalPaths.qualify` and `addDestinationArrivalToPaths`
  (`DestinationArrivalConfig` tells it whether c1 is a criterion)
- result: ops raptor 0.9560 against step38 (0.5309 against base, the product of the steps; 91 of
  the 134 searches do less work, to 0.553 for `transit-local-029`, and 2 more, to 1.002),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9734 OTP tests pass
- commit: 12828f7e5b on perf/raptor-1, build step40
- note: counted in entry 39. `qualify` keeps the fewest transfers and the lowest c1 of all
  arrivals the destination set accepted, as it keeps the best arrival time since step6. An
  arrival with fewer transfers than all of them is better than each in that criterion, which
  every one of the 18 destination comparators compares, so none rejects it; the same for a
  lower c1 if the comparator compares c1 (`ParetoSetCost.useC1()`, passed to the constructor),
  because a c1 below that of an arrival is below its relaxed c1 too. The bounds are of all
  arrivals accepted so far, also of those dropped later: `goodElement` of the `ParetoSet` can
  be one of those. An arrival that qualifies changes nothing in the set, so nothing else
  differs. What went away is the loop of `ParetoSet.qualify` for those arrivals, which
  compared them with every destination arrival in both directions: the ops of `qualify` are
  1.18 % of the level lower and those of the destination comparator and what it calls 3 % (the
  list in the report of the try, `../perf-rig-data/logs/try-40.out`).
  New tests in `DestinationArrivalPathsTest`: `anArrivalWithFewerTransfersThanEveryArrivalQualifies`,
  `anArrivalWithALowerCostThanEveryArrivalQualifiesIfTheCostIsCompared`,
  `aLowerCostDoesNotCountIfTheCostIsNotCompared`, and
  `qualifyAnswersAsTheComparatorDoesForEachArrivalInTheSet`, which compares the answer of
  `qualify` with that of the comparator for each arrival in the set, for random arrivals and
  the nine forward comparators. The constructor has one more argument; its two tests pass it.
  What is left of the loop: 0.75 M calls in a pass that the set answers `true`, with 25
  destination arrivals in the set on average (entry 39), and the 7.1 M that are answered
  `false`, nearly all by `goodElement` (a guess from the ops of `ParetoSet.qualify`: count how
  many turns of the loop each kind takes).

### 41. accepted: ParetoSet.qualify asks the comparator once for an element, not twice
- where: raptor, `ParetoSet.qualify` (called by the destination pruning only)
- result: ops raptor 0.9877 against step40 (0.5243 against base, the product of the steps; 96 of
  the 134 searches do less work, to 0.901, and 1 more: `car-pickup-005` 1.009), results
  identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th norway
  case, and all 9734 OTP tests pass
- commit: c6a4030c15 on perf/raptor-1, build step41
- note: two changes. `goodElement` rejects a new value that is not better than it in any
  criterion, with one call of the comparator where there were two: the element then dominates
  the value or equals it, and a value that equals an element is rejected as well (by that
  element in the loop, or if it was dropped, by the one that dropped it). And the loop goes on
  to the next element when the new value is better than the element in a criterion, and asks
  the other direction only when it is not, to keep the element as `goodElement` if it
  dominates. It returned `true` at once at an element that the new value dominates; now it
  goes on over the rest, where no element rejects the value (if one did, it would dominate
  the element that the value dominates: the transitivity the early return relied on too).
  That costs turns of the loop for such a value and saves a call for every other turn; the one
  search with more work is where the first outweighs the second. No test is new:
  `ParetoSetTest` asks `qualify` before every `add` and compares the two answers.

### 42. time check: the steps 38, 40 and 41 against step35: faster, but the report has a warning, so it is owed still
- where: raptor, step41 (c6a4030c15) against step35, `bench --quick --levels raptor --forks 5
  --counters --baseline step35 --candidate step41` (01:42 to 02:05,
  `bench/20261129-014217-step35-vs-step41`)
- result: no result by the rule: `WARNING: other processes used more than 0.5 cores during a
  fork` (1.07 to 1.36 cores in each of the ten forks). What the report has: `B faster (6.5%)`,
  time B/A 0.935 (99 % interval 0.917 to 0.953), B/A of the total time 0.914 (4.52 s to 4.13 s);
  instructions 0.8744 (0.8320 to 0.9189), cycles 0.9048 (0.8568 to 0.9554) and branch
  mispredictions 0.9079 (0.8629 to 0.9552), each `B less`; cache misses 0.9558 (0.8998 to
  1.0153), no significant difference; allocated bytes 0.977. Results identical.
- note: the other process is `efsui.exe /efs /pdeconvert maintenance`, which Windows started at
  01:44 and which used 0.8 of a core from then on (measured for six seconds at 02:10: 0.85
  cores; 1 281 CPU seconds since its start). It is a part of Windows, so it was not stopped:
  see "For the user". The load was the same for the forks of both builds, and the benchmark
  runs on four processors of its own, so the numbers are probably right, but a core ran at
  0.81 of its best speed after the benchmark (0.98 before it). By the time of an item in
  step20, B/A of the total time: below 10 ms 0.970, 10 to 47 ms 0.933, 47 ms or more 0.901.
  The ops of the three steps are 0.815 together and the instructions 0.874.
  All 539 norway cases give the record with build step41 (596 results identical), so that
  check is not owed.
  A first run of the benchmark (01:21) stopped after five forks: `The recorder of the CPU
  counters does not answer`. The recorder (`perf-rig/counters.py record`, a process with
  administrator rights) was gone, its request file `stop` was not taken, and its trace was
  still recording, which `wpr -status` showed and `wpr -cancel` ended. Why it was gone is a
  guess: it reads and deletes the request files without catching an error, and Windows denies
  access to a file that a virus scanner has open or that is being deleted. The recorder now
  tries again at the next turn in that case, writes any other error to the file `failed`
  that the benchmark waits for, and cancels its trace when it fails (cb9fcbbaee on
  perf/raptor-1, 685001d485 on perf-rig). The second run recorded all ten traces.

### 43. count: what a memory of the rides that were scanned silences, by the rule and the size of the memory
- where: raptor, `MultiCriteriaRoutingStrategy` and `StopArrivalCandidates`, temporary counters in
  the code of step41 (`../perf-rig-data/drafts/tools/count_silent_rides_apply.py`, never
  committed), one pass of `check --quick --tests none` for each of two rules; results identical
- result: `../perf-rig-data/drafts/count-silent-rides-step41.txt`. A pass adds 4.28 M rides to
  the ride set and finds 34.2 M candidates by transit. With the rule "a remembered ride of the
  same trip with a board position, a round and a relative c1 that are not higher and the same
  c2" and a memory without a limit, 2.30 M rides are silent, with 21.3 M candidates; with the
  rule "the same board position", 1.45 M rides with 15.5 M candidates. No arrival of a silent
  ride is accepted, by either rule.
- note: the first rule is not exact for every cost calculator: `PatternCostCalculator`
  (unpreferred routes) and the sandbox `CoachCostCalculator` add a cost by the duration in
  `transitArrivalCost` that the relative c1 does not have, so a ride that boards later on the
  same trip can be cheaper at a stop than its relative c1 says. The second rule only needs
  that a higher board cost does not give a lower arrival cost. It needs a larger memory: with
  2, 4, 8 and 16 rides for a pattern it silences 3.2 M, 6.7 M, 11.5 M and 15.0 M candidates
  (the first rule: 14.7 M, 19.0 M and 20.8 M with 2, 4 and 8). Of the 15.0 M, 11.4 M are not
  better than the expected arrival of their stop now, `goodElement` dominates 0.7 M, the
  destination prunes 2.6 M and 0.25 M are kept; 0.42 M are at a stop with a listener, where
  they must still be made.

### 44. accepted: a ride that a scanned ride of the same trip covers is silent, no arrivals are made for it
- where: raptor, `MultiCriteriaRoutingStrategy` (`prepareForTransitWith`, `board`, the
  alighting), the new `ScannedPatternRides`, `PatternRideParetoSet` (a tag for each ride),
  `McStopArrivals.hasArrivalListener`, `McRangeRaptorConfig`
- result: ops raptor 0.9740 against step41 (0.5107 against base, the product of the steps; 83 of
  the 134 searches do less work, to 0.916, and 37 more, to 1.013 for `max-transfers-001`),
  results identical; `accept`: 550 results identical, also repeated and on 8 threads, every 4th
  norway case, and all 9743 OTP tests pass
- commit: 2c214dc70d on perf/raptor-1, build step44
- note: counted in entry 43; the design, why the results stay identical and the forms that were
  tried are in `../perf-rig-data/drafts/silent-rides.md`. A range raptor search boards the same
  trip at the same stop again in iteration after iteration, from an arrival that is earlier and
  costs more, and every arrival of that ride is rejected one by one. The strategy remembers the
  rides that are in the ride set when the visit of their pattern ends (an arrival was made for
  them at every stop after their boarding): pattern, trip, board position, round, c2 and
  relative c1. A ride that is added to the ride set with the same first five and a relative c1
  that is not lower is silent: it is in the ride set as before, and the alighting skips it,
  except at a stop with a listener, which is told of rejected arrivals too. Its arrival at a
  stop has the time, round and c2 of the arrival of the remembered ride and a c1 that is not
  lower, and what rejected or accepted that one rejects it, in the set of the stop or in the
  destination pruning: this uses that an arrival has the round it was added in and that the
  iterations run from the latest departure to the earliest (both read in the code), and that a
  higher board cost does not give a lower arrival cost (every cost calculator adds the board
  cost). No memory when stop arrivals are debugged (the debugger logs the rejected arrivals)
  or when the search has one iteration; a ride that starts on board is not remembered and never
  silent.
  The memory is a table of 2^14 entries (393 kB, created with the first ride that is
  remembered) where a ride takes the place of what is in the entry of its hash. Tried with
  other keys and sizes, the ops against step41: with "a round that is not higher" and the round
  not in the key 0.9884 (2^13 entries) and 0.9752 (2^17): a ride of round 2 and one of round 3
  of the same trip and stop take each other's place in every iteration and neither is ever
  covered. With the round and the c2 in the key: 0.9827 (2^13), 0.9746 (2^14), 0.9691 (2^15),
  0.9632 (2^17, 3.1 MB), and 0.9673 for a table that keeps every ride (it would allocate 72 to
  113 MB in a pass, 5 to 8 % of what a pass allocates, computed from the 0.81 M keys of a
  pass; a search has 3 500 keys at the median and 40 000 at the most). 2^14 entries for each of
  the 127 searches that remember a ride are 50 MB in a pass, 3.5 % (computed, not measured: the
  time check reports the allocated bytes). The rule of entry 43 with "a board position that is
  not higher" is not used: it is not exact for every cost calculator.
  What it costs where little is covered: a lookup for each ride that is added (`indexOf` and
  `covers` 0.5 % of the ops), the tag of each ride in the ride set, and for a visit with a
  silent ride a question to the stop for each stop position (`hasArrivalListener` 0.2 %).
  New tests: `ScannedPatternRidesTest`; `PatternRideParetoSetTest` checks that the tag stays
  with its ride; the module test `O01_ScannedRidesTest` compares the result with that of the
  same search with a stop arrival listener, which has no memory (a frequent feeder into two
  infrequent lines; a temporary print showed that the search has silent rides).

### 45. time check: the steps 38 to 44 against step35: faster; step44 alone: fewer instructions, more cache misses, no time
- where: raptor, step44 (2c214dc70d) against step35 and against step41, each `bench --quick
  --levels raptor --forks 5 --counters` (03:28 to 03:46 and 03:47 to 04:05,
  `bench/20261129-032851-step35-vs-step44` and `bench/20261129-034731-step41-vs-step44`); no
  warning in either (other processes 0.11 to 0.34 cores; a core at 0.97 of its best speed
  before and 0.89 after each)
- result, the steps 38, 40, 41 and 44 against step35: `B faster (6.0%)`: time B/A 0.940 (99 %
  interval 0.931 to 0.948), B/A of the total time 0.905 (4.21 s to 3.81 s). Instructions 0.8444
  (0.8276 to 0.8616), cycles 0.9151 (0.8964 to 0.9342) and branch mispredictions 0.9284
  (0.9103 to 0.9469), each `B less`; cache misses 1.0772 (1.0448 to 1.1105), `B more (7.7%)`;
  allocated bytes 1.010. By the time of an item in step20, B/A of the total time: below 10 ms
  0.974, 10 to 47 ms 0.929, 47 ms or more 0.889. Results identical.
- result, step44 alone against step41: `no significant difference`: time B/A 1.005 (0.975 to
  1.035), B/A of the total time 1.004. Instructions 0.9568 (0.9414 to 0.9725), `B less (4.3%)`;
  cache misses 1.0953 (1.0567 to 1.1354), `B more (9.5%)`; cycles 1.0030 (0.9865 to 1.0198) and
  branch mispredictions 1.0138, no significant difference; allocated bytes 1.034. By class:
  1.008, 1.001 and 1.005.
- note: step44 stays by the rule (accepted on the ops, no difference in time), but it gives
  nothing as it is: what the 4.3 % of the instructions save, 6.6 M more cache misses in a pass
  cost (2.081e8 to 2.278e8 for three passes). The table of step44 is 393 kB for a search and
  is read at the hash of each ride that is added to a ride set, 4.28 M times in a pass, and
  written for each ride that is remembered, 1.0 M times, each at another place: a guess, not
  measured apart, is that most of those reads go to memory, because a search allocates 10 MB
  or more between two reads of the same line. The allocated bytes are 3.4 % more, as computed
  in entry 44. The idea being tried next keeps the rides of a visit together. The steps 38, 40
  and 41 are the 6 % (the report with the warning of entry 42 had 0.935 for them, and cache
  misses 0.956).

### 46. time check: step44 in four more forms against step41: no time in any, and step44 is reverted
- where: raptor, the silent rides of step44 (entry 44), each form frozen as `try46` and run with
  `bench --quick --levels raptor --forks 5 --counters --baseline step41 --candidate try46`
  (04:32 to 06:00); no warning in any report
- result, B/A against step41 (99 % interval), with step44 itself from entry 45:

  | form | time | instructions | cache misses | cycles | branch mispredictions | allocated |
  |---|---|---|---|---|---|---|
  | step44: a table of 2^14 rides, read at the hash of each ride | 1.005 (0.975 to 1.035) | 0.9568 | 1.0953 | 1.0030 | 1.0138 | 1.034 |
  | the rides of a pattern together in a block of 12, the blocks in the order the patterns got their first ride | 1.015 (0.993 to 1.038) | 0.9692 | 1.0934 | 1.0371, `B more` | 1.1907 | 1.036 |
  | step44, and a bit for each stop with a listener | 1.006 (0.991 to 1.020) | 0.9644 | 1.0876 | 0.9941 | 1.0140 | 1.035 |
  | step44, and 2^18 bits that tell that a ride was never added, so the table is not read for it | 1.003 (0.985 to 1.021) | 0.9617 | 1.1143 | 1.0044 | 1.0312 | 1.037 |
  | step44 with a table of 2^11 rides (49 kB) | 0.993 (0.973 to 1.013) | 0.9861 | 1.0582 | 1.0053 | 1.0151 | 1.004 |

  The time and the cycles show no significant difference in any form but the second, where the
  cycles are more. The instructions are `B less` and the cache misses `B more` in every one.
- commit: e01580fa16 reverts 2c214dc70d on perf/raptor-1; the sources are those of step41 again
  (`git diff c6a4030c15 e01580fa16 -- raptor application` is empty), and the last build is step41
- note: step44 was accepted on the ops (0.9740) and passed every test; it is taken out because
  it gives no time in five benchmarks and costs a table of 393 kB for a search, 3.4 % more
  allocated bytes and 250 lines in the routing strategy, as step30 was taken out in entry 31.
  The forms are drafts with their reports: `../perf-rig-data/drafts/silent-rides.md` and
  `silent-rides/` (step44 and the sizes of its table), `scanned-rides-one-block/`,
  `stops-with-listener-bits/`, `scanned-rides-bit-filter/`. Each was a guess about where the
  cache misses came from, and each was wrong: not the place of the rides in memory (the second
  form), not the read of the stop's set for its listener (the third), not the number of reads
  of the table (the fourth reads it for 29 % of the rides and has the most misses), not the
  bytes allocated (the fifth allocates 0.4 % more and has 5.8 % more misses). What is left in
  common is the silent rides themselves: a lookup and a branch for every ride that is added
  (4.3 M in a pass), a tag to test for every ride at every stop where a silent ride is on
  board, and 14 M candidates that are not made. Why that gives more cache misses is not
  understood. A guess that was not measured: the branch on the tag of a ride is one the
  processor can not predict (the mispredictions are 1.4 to 3.1 % more where the block is not
  scanned), and the loads it starts on the wrong path, for the timetable of a ride that is
  silent and so not in the cache, are counted as misses.
  Why there is no time: the candidates of a silent ride are the cheapest of all (11.4 M of the
  15 M that a full memory silences are rejected by the four comparisons with the expected
  arrival of step38, in a loop the processor predicts well), so 4.3 % of the instructions are
  less than 4.3 % of the cycles, and the lookup for each ride and the mispredictions cost what
  is left. It was worth more before step38: this idea and step38 remove the same work.
  The rule of entry 43 that silences more (a board position that is not higher) is not exact;
  no form of this idea is left to try unless the memory of a ride can be found without a
  lookup of its own.

### 47. accepted, a stack of two: the arrival a stop expects is tested in the loop that finds the candidates, and the multi-criteria search calls its trip search itself
- where: raptor, (1) `McRangeRaptorWorkerState.transitToStop` (now with the loop over the rides,
  which was in `MultiCriteriaRoutingStrategy.alightOnlyRegularTransferExist`) and
  `transferToStop`, with the new `StopArrivalCandidates.isTransitArrivalNotBetterThanExpected`
  and `isTransferArrivalNotBetterThanExpected` and `McStopArrivals.isNotBetterThanExpectedStopArrival`;
  (2) the private `MultiCriteriaRoutingStrategy.boardWithRegularTransfer`, with the new
  `TimeBasedBoardingSupport.tripSearch()` and `earliestBoardTime`, which is public now
- result: the kind is `inline`, so the counters of a time benchmark decide: `bench --quick
  --levels raptor --forks 5 --counters --baseline step41 --candidate try47` (06:28 to 06:46,
  `bench/20261129-062818-step41-vs-try47`; no warning, other processes 0.12 to 0.21 cores, a
  core at 1.00 of its best speed before and 0.89 after). Instructions B/A 0.9785 (99 % interval
  0.9628 to 0.9945), `B less (2.1%)`; cycles 0.9814 (0.9648 to 0.9983), `B less (1.9%)`; time
  0.977 (0.944 to 1.011), `no significant difference`, B/A of the total time 0.967 (3.79 s to
  3.66 s); cache misses 1.0005 (0.9584 to 1.0444), no significant difference; branch
  mispredictions 1.0151 (1.0002 to 1.0302), `B more (1.5%)`; allocated bytes 1.000. By the time
  of an item in step20, B/A of the total time: below 10 ms 0.990, 10 to 47 ms 0.971, 47 ms or
  more 0.964. Results identical. `accept`: 550 results identical, also repeated and on 8
  threads, every 4th norway case, and all 9736 OTP tests pass
- commit: 54b2f1317f on perf/raptor-1, build step47. The benchmark is of build `try47`, which
  has the same main sources (their diff against step41 is
  `../perf-rig-data/drafts/inline-found-candidates-and-trip-search/change.patch`); the commit
  has one test more
- note: both ideas only move code, so the results are identical by construction; the ops were
  not measured, they are not what shows an idea of this kind.
  (1) The test of the expected arrival (step38) ends 70 % of the candidates (entry 39), but it
  was inside `addTransitArrival` and `addTransferArrival`, which are compiled to more than
  5 000 bytes and so were called, not inlined, for each of 63 M candidates. Three forms, each
  looked at in the JIT log of a fork before any time was measured:
  first, what keeps a candidate (the expectation, the growth of the arrays, the stores) in a
  method of its own, so that the method with the tests would be small: the JIT compiler
  inlined the destination pruning (`HeuristicsProvider.qualify` and what it calls) in the
  method with the tests instead, which was 5 400 to 6 800 bytes again
  (`bench/20261129-061015-try47-vs-try47`);
  second, the test alone as a small method that `transitToStop(ride, ...)` asks before it calls
  `addTransitArrival`: the JIT compiler inlined `addTransitArrival` in `transitToStop`, 6 896
  bytes (`logs/logcompilation-try47.xml`), which the loop over the rides (624 bytes) then
  called for each candidate, so the test was still behind a call;
  third, and accepted: the loop over the rides is in the method that makes the test,
  `transitToStop(rides, ...)`, so the test is in the loop whatever the compiler does with the
  call after it. In the last C2 compilation of step47 (`logs/logcompilation-step47.xml`, read
  with the new `../perf-rig-data/drafts/tools/inltree.py`) `transitToStop` is 2 408 bytes with
  the time limit, the cost calculation (of both cost calculators) and the test inlined, it is
  itself inlined in the route loop, and `addTransitArrival` is a call ("already compiled into
  a big method") for the candidates that pass; `transferToStop` is 896 bytes with the test
  inlined and `addTransferArrival` a call. 18.8 M of the 63.2 M candidates of a pass pass the
  test (entry 39), so 44 M calls are gone.
  (2) The call of the trip search in `TimeBasedBoardingSupport.searchForRegularBoarding` is
  shared by all routing strategies. The reverse heuristic search runs first and gives it
  `TripScheduleAlightSearch` (`[5120/5385 TripScheduleAlightSearch]` in the log of step38), so
  the board search of the multi-criteria search was an interface call, 15.4 M in a pass. The
  strategy now calls the search itself: in step47 `TripScheduleBoardSearch.search` with
  `findFirstBoardingInTripOrder` and `TripScheduleExactMatchSearch.search` are both inlined in
  the private `boardWithRegularTransfer` (5 984 bytes).
  The time is 2.3 % less for a search and 3.3 % in total, which five forks do not tell from
  nothing (the interval is 3.4 % wide each way), and the instructions and cycles say it is
  about 2 %. The branch mispredictions are 1.5 % more; why is not looked into (a guess: the
  test of the expected arrival, which was one branch in a called method, is compiled at more
  places now; the counters of a fork by compiled method would say, which the rig can not give).
  New test: `StopArrivalCandidatesTest.theFirstTestOfACandidateIsTheArrivalItsStopExpects`.
  What is still a call in the path of a boarding or a candidate is in the list of ideas.

### 48. count: what round 1 of the iterations after the first costs
- where: raptor, `DefaultRangeRaptorWorker`, `MultiCriteriaRoutingStrategy` and
  `McRangeRaptorWorkerState`, temporary counters in the code of step47
  (`../perf-rig-data/drafts/tools/count_round1_apply.py`, never committed), one pass of
  `check --quick --tests none`; results identical
- result: `../perf-rig-data/drafts/count-round1-step47.txt`. The 129 multi-criteria searches of
  a pass run 13 612 iterations (105 for a search) and visit a route 3.09 M times. 0.96 M of
  the visits (31 %) are in round 1 of an iteration after the first, where a trip is only
  boarded if it departs within the minute of the iteration (`TripScheduleExactMatchSearch`):
  0.86 M of them find no trip at all (28 % of all visits, with 23.6 M of the 83.0 M stop
  positions and 4.04 M of the 21.8 M trip searches), and 0.09 M find one (90 331 rides, 1.27 M
  candidates, 132 438 arrivals accepted). Round 2 and later are 69 % of the visits, 97 % of
  the rides and 96 % of the candidates. Of the time that was measured around the phases of a
  round (with the counters in the code): the route scan of round 1 in the later iterations
  12.4 %, its commit 1.1 %, its transfers 2.8 %; the route scan of the later rounds 58.5 %,
  their commit 7.5 %, their transfers 15.2 %; round 1 of the first iteration 2.4 %.
- note: the visits that find no trip do nothing: no ride, no candidate, no state. In 11 692 of
  the 13 483 later iterations the accepted access arrivals are those of the iteration before
  (the same paths in the same order, each a step earlier), and 0.73 M of the 0.86 M visits are
  in those; the other 0.13 M are in iterations where an access arrival is accepted or rejected
  that was not in the iteration before (the heuristics reject 0.61 M of 1.94 M access arrivals
  in a pass). A guess from the counts, not measured: the visits without a trip are four fifths
  of the route scan of round 1 in the later iterations, so about a tenth of the time of the
  rounds. No access in the cases has opening hours or rides, and 1 153 arrivals come from a
  via search.

### 49. accepted: a route is not visited in the first round of an iteration in which none of its trips can be boarded
- where: raptor, `DefaultRangeRaptorWorker.boardAndAlightRoute`, `RoutingStrategy.isRouteWithoutBoarding`
  (new, `false` by default), `MultiCriteriaRoutingStrategy`, `TimeBasedBoardingSupport`
  (`isRouteWithoutBoarding`, `noteAccessArrival`), `TripScheduleExactMatchSearch`
  (`matchesNoTripInIteration`), `McRangeRaptorWorkerState.hasArrivalsOfPreviousSegment`; the SPI:
  `RaptorBoardOrAlightEvent.earliestBoardTimeMargin()` (new, 0 by default), implemented by
  `TripScheduleBoardSearch` and `TripScheduleAlightSearch` in the application
- result: ops raptor 0.9518 against step47 (0.4990 against base, the product of the steps with
  step47 as 1: its ops were not measured; 125 of the 134 searches do less work, to 0.629 for
  `night-001`, and 5 more, to 1.003 for `transit-quay-001`), results identical; `accept`: 550
  results identical, also repeated and on 8 threads, every 4th norway case, and all 9758 OTP
  tests pass.
  The time, measured before the tests were written: `bench --quick --levels raptor --forks 5
  --counters --baseline step47 --candidate try49` (07:38 to 07:54,
  `bench/20261129-073759-step47-vs-try49`; no warning, other processes 0.13 to 0.25 cores, a
  core at 0.97 of its best speed before and 0.89 after): `B faster (5.2%)`, time B/A 0.948
  (99 % interval 0.932 to 0.963), B/A of the total time 0.970 (3.64 s to 3.53 s). Instructions
  0.9564 (0.9330 to 0.9804), `B less (4.4%)`; cycles 0.9692 (0.9469 to 0.9920), `B less
  (3.1%)`; branch mispredictions 0.9666 (0.9425 to 0.9913), `B less (3.3%)`; cache misses
  0.9895 (0.9545 to 1.0258), no significant difference; allocated bytes 0.934. By the time of
  an item in step20, B/A of the total time: below 10 ms 0.929, 10 to 47 ms 0.952, 47 ms or
  more 0.981
- commit: 4cb9c56110 on perf/raptor-1, build step49. The benchmark is of build `try49`, which
  has the same main code but for the name of one private field
- note: counted in entry 48; the design, with why the results stay identical, is
  `../perf-rig-data/drafts/round1-visits-without-boarding.md`. In the first round of every
  iteration but the first, a trip is only boarded if it departs within the step of the
  iteration (`TripScheduleExactMatchSearch`, which was there), so a visit of a route in which
  no search matches a trip does nothing: no ride, no arrival, no state. What is new is that
  such a visit is not made. The trip search tells how far its time limit can be moved before
  it finds another trip (the margin: for the first trip to depart at or after the earliest
  board time, the time since the trip before it departed); the exact match search of a visit
  keeps the smallest margin of its searches; the boarding support keeps that search for each
  route; and the worker asks, before it visits a route, whether the searches of its last visit
  can match a trip now: they can not when the iteration is a step or more from that visit and
  less than the smallest margin. This needs the arrivals that are boarded from to be the same
  ones in the two iterations, each as much earlier as the iteration: the boarding support is
  told of every access arrival that is accepted in round zero, and forgets every route when
  they are not the same paths in the same order with the same departure time relative to the
  iteration as in the iteration before. An arrival that is accepted is only dropped before the
  first round by an access arrival that is added after it, which happens alike in every
  iteration. A route with an access that starts on board is visited (the worker asks for those
  first), and a state that has got an arrival from another segment of a via search never
  leaves a visit out.
  The margin is a duration and not a time, so "not known" is 0 and is the default for any
  other search or event (the frequency searches, a constrained boarding, the trip search of
  the raptor tests when it finds nothing): such a route is visited in every iteration, as
  before. The two trip searches of the application keep the trip index bound of their last
  search for it, one more store for a search; the search of a large set of trips that do not
  depart in trip order answers 0, because where it starts depends on the time.
  Tried on the time before the tests were written (the lesson of entry 46). The gain is in the
  short and medium searches, where round 1 is a larger part: the steps 25 to 41 gained most
  in the long ones.
  New tests: `TimeBasedBoardingSupportTest` (9 tests), six in `TripScheduleExactMatchSearchTest`
  (one with random searches in both directions: no search matches a trip in an iteration that
  is said to match none), `earliestBoardTimeMargin` and
  `earliestBoardTimeMarginOfALargeSetOfTripsThatOvertakeEachOther` in `TripScheduleBoardSearchTest`
  and `TripScheduleAlightSearchTest` (for every time, stop position and trip index bound: a
  search within the margin finds the same trip, the search at the margin another), and the
  module test `A06_FirstRoundOfRangeRaptorTest` (two routes and two access paths, trips many
  iterations apart and not on the minute; every trip is boarded). A temporary print showed
  that the module test leaves out 66 of its 91 visits of round 1, and it passes with the idea
  switched off as well. The trip search of the raptor tests (`TestTripScheduleSearch`) tells
  the margin of a trip it finds.

### 50. count: what is left of round 1 after step49, and the work by the round
- where: raptor, temporary counters in the code of step49, never committed
  (`../perf-rig-data/drafts/tools/count_round1_step49_apply.py` and `count_rounds_apply.py`),
  one pass of `check --quick --tests none` each; results identical
- result: `../perf-rig-data/drafts/count-round1-step49.txt`: of the 13 483 iterations after the
  first, 11 692 have the accepted access arrivals of the iteration before, 651 fewer (a
  subsequence), 1 093 more and 51 other ones; no iteration has two accepted access arrivals at
  one stop. In round 1 of those iterations 729 406 visits are left out, 134 598 are made and
  find no trip (1 406, 38 396, 85 625 and 9 171 by the four kinds of iteration) and 77 658 find
  one.
  `../perf-rig-data/drafts/count-rounds-step49.txt`: a pass has 2.35 M visits of a route with
  62.6 M stop positions, 18.2 M trip searches, 4.28 M rides and 34.2 M candidates by transit.
  By the round, in the iterations after the first (5 688 of the 13 491 have a round 2, 3 502 a
  round 3, 2 049 a round 4): visits 0.21 M, 0.72 M, 0.61 M, 0.39 M, 0.17 M and 0.09 M for the
  rounds 1 to 5 and later; candidates 1.3 M, 10.1 M, 9.3 M, 6.1 M, 2.8 M and 1.7 M. The first
  iteration of the 129 searches has 0.16 M visits and 3.0 M candidates. Of the time measured
  around the three phases of a round (with the counters): the first iteration 16.2 %; in the
  later iterations the route scan 5.8 %, 17.7 %, 18.3 %, 10.7 %, 5.0 % and 3.4 % by the round,
  the commit 7.3 % and the transfers 15.9 % together.
- note: round 1 of the later iterations accepts 132 438 arrivals by transit and 636 601 by
  transfer in a pass, and round 2 then visits 717 867 routes: nearly a route for each arrival.
  The two workers of a via search share the counters, so their iterations are counted twice
  and in the wrong rows.

### 51. rejected: the scan of a route starts at the first stop that was reached in the round before
- where: raptor, `DefaultRangeRaptorWorker.boardAndAlightRoute` and
  `RaptorRoutingRequestTransitData.routeIndexIterator`, a prototype
  (`../perf-rig-data/drafts/route-scan-from-first-reached-stop/prototype_apply.py`, never
  committed)
- result: ops raptor 0.9921 against step49, results identical (`check --quick`). Time:
  `bench --quick --levels raptor --forks 5 --counters --baseline step49 --candidate try50`
  (08:53 to 09:09, `bench/20261129-085324-step49-vs-try50`; no warning): `no significant
  difference`, time B/A 1.009 (99 % interval 0.992 to 1.026), B/A of the total time 1.001.
  Instructions 0.9947 (0.9761 to 1.0137) and cycles 1.0085 (0.9896 to 1.0278), no significant
  difference; branch mispredictions 1.0307 (1.0113 to 1.0505), `B more (3.1%)`; cache misses
  1.0355 (1.0023 to 1.0698), `B more (3.5%)`; allocated bytes 1.001. By the time of an item in
  step20: below 10 ms 1.013, 10 to 47 ms 0.997, 47 ms or more 1.002
- why: no time. Counted first (`../perf-rig-data/drafts/count-positions-step49.txt`, with
  `drafts/tools/count_positions_apply.py`): of the 62.6 M stop positions of a pass, 19.6 M are
  before the first stop of their visit that was reached in the round before, 22.5 M from the
  first to the last such stop, 3.2 M after the last in a visit that adds no ride, and 17.2 M
  after the last in a visit with a ride. The prototype leaves out the first 19.6 M: where the
  routes of the reached stops are found, it keeps the lowest and the highest position of each
  route that has one of the stops (a second list of positions beside the patterns of each
  stop), and the worker starts its loop there. That is 1.8 % fewer ops in the scan and 1.0 %
  more where the routes are found (about 20 M pairs of a stop and a route in a pass, computed
  from the ops of `BitSet.set`, each now with a test of the bit and two comparisons), and in
  time the two cancel: a stop position that
  nothing happens at is a few predicted branches, as entry 14 found for the read of its set.
- note: the prototype kept the positions in the transit data of the request, which is shared
  by the searches of a request; a real change would need a queue of routes that a worker owns
  (an SPI of its own), and a leaner test for a pair. Neither changes what was measured: the
  positions that are left out cost too little. The 3.2 M positions after the last reached stop
  of a visit without a ride were not tried; they are a sixth of what was. What the counts say
  about where the time is, is in the list of ideas.

### 52. check: all norway cases of step49, and the branches without the rig get the steps 25 to 49
- where: raptor, build step49 (4cb9c56110), `rig.py --dataset norway --heap 11g check --build
  step49 --tests none` (2026-11-29)
- result: the record for all 539 cases: 596 api, routing and raptor results identical (record
  `check-step49`, 289 s). The steps 47 and 49 are no longer owed.
- note: the heap of the dataset (12g) did not start: 15.6 GB of memory was free and the rig asks
  for 16.0. The processes held little of it; the paged and non-paged pools of the kernel were
  4.7 GB. A smaller heap does not change a result, and 11g was enough for the check.
  The branches without the rig (entry 24) have the steps 25 to 49 now: `backup/raptor-perf`
  (bbd59f136a) is the 26 steps as `perf:` commits on dev-2.x 9dcae85fe9, the 14 new ones
  cherry-picked from perf/raptor-1 without the steps 30 and 44 and their reverts; its patch over
  the 12 steps of entry 24 is the patch of 624603e6b9 to 4cb9c56110 outside `perf-rig`, line for
  line. `backup/raptor-perf-and-fixes` (3378415911) is that branch with the two `fix:` commits
  on top again (their patch is the one they had); what is left between it and step49 is the
  changes for determinism and the bindings of the rig (12 files). Its `mvn test`: 9 758 tests,
  none failing (24 min). The build writes two spaces into an empty line of the doc of
  `schema.graphqls`, which is in dev-2.x 9dcae85fe9 and not in the steps. On `backup/raptor-perf`:
  all tests of the module `raptor/router` (1 129; the 1 130 of the other branch have
  `relaxHighCost` of the fix) and the two test classes of the application that the steps
  changed (`TripScheduleBoardSearchTest`, `TripScheduleAlightSearchTest`, 20 tests), none
  failing. The old tips (1a352817e7 and e31a636d9e) are what `entur` has: the second branch
  is rewritten, the first one only gets the commits after its tip.
