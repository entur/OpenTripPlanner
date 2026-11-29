package org.opentripplanner.raptor.moduletests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.opentripplanner.raptor._data.api.PathUtils.pathsToString;
import static org.opentripplanner.raptor._data.transit.TestRoute.route;
import static org.opentripplanner.raptor.api.request.TestGroupPriorityCalculator.GROUP_A;
import static org.opentripplanner.raptor.api.request.TestGroupPriorityCalculator.GROUP_B;
import static org.opentripplanner.raptor.api.request.TestGroupPriorityCalculator.GROUP_C;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opentripplanner.raptor.RaptorService;
import org.opentripplanner.raptor._data.RaptorTestConstants;
import org.opentripplanner.raptor._data.transit.TestTransfer;
import org.opentripplanner.raptor._data.transit.TestTransitData;
import org.opentripplanner.raptor._data.transit.TestTripPattern;
import org.opentripplanner.raptor._data.transit.TestTripSchedule;
import org.opentripplanner.raptor.api.request.RaptorProfile;
import org.opentripplanner.raptor.api.request.RaptorRequestBuilder;
import org.opentripplanner.raptor.api.request.TestGroupPriorityCalculator;
import org.opentripplanner.raptor.configure.RaptorTestFactory;
import org.opentripplanner.raptor.spi.RaptorCostConverter;

/// FEATURE UNDER TEST
///
/// A range raptor search boards the same trip at the same stop again in iteration after
/// iteration, from an arrival that is earlier and costs more. The multi-criteria search makes no
/// arrivals for such a ride: a ride of that trip was scanned in an iteration before, and its
/// arrivals are not worse. The result must be that of a search that makes the arrivals of every
/// ride, which is what a search does when stop arrivals are debugged.
///
/// **Network**
/// ```
///         R1             R2             R2             R2
///    A ————————— B ————————————— C ————————————— D ————————————— E
///                ⎮                               ⎮
///                ⎮ R3                            ⎮ walk 2m
///                ⎮                               ⎮
///                └—————————————————————————————— F
/// ```
/// The access is to A, the egress from C, E and F. R1 has a trip every second minute, R2 and R3
/// one every twenty minutes: an earlier trip of R1 gives an earlier arrival at B, which boards
/// the trips of R2 and R3 that the later arrival boarded, after a longer wait.
public class O01_ScannedRidesTest implements RaptorTestConstants {

  private final TestTransitData data = new TestTransitData();
  private final RaptorRequestBuilder<TestTripSchedule> requestBuilder = data.requestBuilder();
  private final RaptorService<TestTripSchedule> raptorService = RaptorTestFactory.raptorService();

  @BeforeEach
  void setup() {
    data
      .access("Walk 30s ~ A")
      .withRoutes(
        route(
          TestTripPattern.of("R1", STOP_A, STOP_B).priorityGroup(GROUP_A).build()
        ).withTimetable(
          """
          00:02  00:07
          00:04  00:09
          00:06  00:11
          00:08  00:13
          00:10  00:15
          00:12  00:17
          00:14  00:19
          00:16  00:21
          00:18  00:23
          00:20  00:25
          00:22  00:27
          00:24  00:29
          00:26  00:31
          00:28  00:33
          """
        ),
        route(
          TestTripPattern.of("R2", STOP_B, STOP_C, STOP_D, STOP_E).priorityGroup(GROUP_B).build()
        ).withTimetable(
          """
          00:20  00:26  00:32  00:38
          00:40  00:46  00:52  00:58
          """
        ),
        route(
          TestTripPattern.of("R3", STOP_B, STOP_F).priorityGroup(GROUP_C).build()
        ).withTimetable(
          """
          00:22  00:37
          00:42  00:57
          """
        )
      )
      .withTransfer(STOP_D, TestTransfer.transfer(STOP_F, D2_m))
      .egress("E ~ Walk 30s", "F ~ Walk 30s", "C ~ Walk 15m");

    requestBuilder.profile(RaptorProfile.MULTI_CRITERIA);

    requestBuilder
      .searchParams()
      .earliestDepartureTime(T00_00)
      .latestArrivalTime(T01_00 + D10_m)
      .searchWindow(Duration.ofMinutes(30))
      .timetable(true);
  }

  @Test
  void theResultIsThatOfASearchThatMakesTheArrivalsOfEveryRide() {
    assertSameResultWhenStopArrivalsAreDebugged();
  }

  @Test
  void withoutDestinationPruning() {
    requestBuilder.clearOptimizations();

    assertSameResultWhenStopArrivalsAreDebugged();
  }

  @Test
  void withTransitPriority() {
    requestBuilder.withMultiCriteria(mc ->
      mc
        .withRelaxC1(value -> value + RaptorCostConverter.toRaptorCost(300))
        .withTransitPriorityCalculator(new TestGroupPriorityCalculator())
    );

    assertSameResultWhenStopArrivalsAreDebugged();
  }

  private void assertSameResultWhenStopArrivalsAreDebugged() {
    var result = raptorService.route(requestBuilder.build(), data);

    // With a listener for the stop arrivals the search makes the arrivals of every ride
    requestBuilder.debug().withStopArrivalListener(_ -> {});
    var expected = raptorService.route(requestBuilder.build(), data);

    assertFalse(expected.paths().isEmpty());
    assertEquals(pathsToString(expected), pathsToString(result));
  }
}
