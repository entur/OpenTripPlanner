package org.opentripplanner.raptor.rangeraptor.multicriteria;

import static org.opentripplanner.raptor.api.view.PathLegType.ACCESS;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.opentripplanner.raptor.api.model.RaptorAccessEgress;
import org.opentripplanner.raptor.api.model.RaptorStartOnBoardAccess;
import org.opentripplanner.raptor.api.view.ArrivalView;
import org.opentripplanner.raptor.rangeraptor.internalapi.OnTripAccessArrivals;
import org.opentripplanner.raptor.rangeraptor.internalapi.RoutingStrategy;
import org.opentripplanner.raptor.rangeraptor.internalapi.SlackProvider;
import org.opentripplanner.raptor.rangeraptor.multicriteria.arrivals.stop.McStopArrival;
import org.opentripplanner.raptor.rangeraptor.multicriteria.ride.AbstractPatternRide;
import org.opentripplanner.raptor.rangeraptor.multicriteria.ride.PatternRideFactory;
import org.opentripplanner.raptor.rangeraptor.multicriteria.ride.PatternRideParetoSet;
import org.opentripplanner.raptor.rangeraptor.multicriteria.ride.ScannedPatternRides;
import org.opentripplanner.raptor.rangeraptor.support.TimeBasedBoardingSupport;
import org.opentripplanner.raptor.spi.RaptorBoardOrAlightEvent;
import org.opentripplanner.raptor.spi.RaptorConstants;
import org.opentripplanner.raptor.spi.RaptorConstrainedBoardingSearch;
import org.opentripplanner.raptor.spi.RaptorCostCalculator;
import org.opentripplanner.raptor.spi.RaptorRoute;
import org.opentripplanner.raptor.spi.RaptorTripSchedule;

/**
 * The purpose of this class is to implement the multi-criteria specific functionality of the
 * worker.
 * <p>
 * A ride that is in the ride set when the visit of its pattern ends was scanned: an arrival was
 * made for it at every stop after its boarding. A ride that a scanned ride covers, see
 * {@link ScannedPatternRides}, is silent. It is in the ride set as any other ride, but no arrival
 * is made for it: every one of them would be rejected. A stop with a listener is the exception,
 * the listener is notified of the rejected arrivals too.
 *
 * @param <T> The TripSchedule type defined by the user of the raptor API.
 */
public class MultiCriteriaRoutingStrategy<
  T extends RaptorTripSchedule,
  R extends AbstractPatternRide<T>
> implements RoutingStrategy<T> {

  /** The tag of a ride no arrivals are made for; another ride has the index of its trip. */
  private static final int SILENT = -1;

  /** The tag of a ride that arrivals are made for, and that does not count as scanned. */
  private static final int NOT_SCANNED = -2;

  private final McRangeRaptorWorkerState<T> state;
  private final TimeBasedBoardingSupport<T> boardingSupport;
  private final PatternRideFactory<T, R> patternRideFactory;
  private final PatternRideParetoSet<R> patternRides;
  private final RaptorCostCalculator<T> c1Calculator;
  private final SlackProvider slackProvider;

  @Nullable
  private final ScannedPatternRides scannedRides;

  /** The index of the pattern of the rides in {@link #patternRides}. */
  private int patternIndex;

  /** The number of silent rides in {@link #patternRides}. */
  private int nSilentRides = 0;

  /**
   * @param scannedRides keeps the rides that were scanned, or {@code null} to make the arrivals
   *                     of every ride.
   */
  public MultiCriteriaRoutingStrategy(
    McRangeRaptorWorkerState<T> state,
    TimeBasedBoardingSupport<T> boardingSupport,
    PatternRideFactory<T, R> patternRideFactory,
    RaptorCostCalculator<T> c1Calculator,
    SlackProvider slackProvider,
    PatternRideParetoSet<R> patternRides,
    @Nullable ScannedPatternRides scannedRides
  ) {
    this.state = Objects.requireNonNull(state);
    this.boardingSupport = Objects.requireNonNull(boardingSupport);
    this.patternRideFactory = Objects.requireNonNull(patternRideFactory);
    this.c1Calculator = Objects.requireNonNull(c1Calculator);
    this.slackProvider = Objects.requireNonNull(slackProvider);
    this.patternRides = Objects.requireNonNull(patternRides);
    this.scannedRides = scannedRides;
  }

  @Override
  public void addAccessStopArrival(RaptorAccessEgress accessPath, int departureTime) {
    state.addAccessToStop(accessPath, departureTime);
  }

  @Override
  public void prepareForTransitWith(RaptorRoute<T> route) {
    addScannedRides();
    boardingSupport.prepareForTransitWith(route.timetable());
    patternRideFactory.prepareForTransitWith(route.pattern());
    this.patternIndex = route.pattern().patternIndex();
    this.patternRides.clear();
    this.nSilentRides = 0;
  }

  @Override
  public void alightOnlyRegularTransferExist(int stopIndex, int stopPos, int alightSlack) {
    if (nSilentRides == 0 || state.hasArrivalListener(stopIndex)) {
      for (int i = 0; i < patternRides.size(); ++i) {
        R ride = patternRides.get(i);
        state.transitToStop(ride, stopIndex, ride.trip().arrival(stopPos), alightSlack);
      }
    } else {
      for (int i = 0; i < patternRides.size(); ++i) {
        if (patternRides.tag(i) != SILENT) {
          R ride = patternRides.get(i);
          state.transitToStop(ride, stopIndex, ride.trip().arrival(stopPos), alightSlack);
        }
      }
    }
  }

  @Override
  public void alightConstrainedTransferExist(int stopIndex, int stopPos, int alightSlack) {
    // There is no difference in alight with and without constrained transfers.
    // The alight-slack is removed at the next boarding if the constrained transfer apply.
    alightOnlyRegularTransferExist(stopIndex, stopPos, alightSlack);
  }

  @Override
  public void boardWithRegularTransfer(int stopIndex, int stopPos, int boardSlack) {
    for (McStopArrival<T> prevArrival : state.listStopArrivalsPreviousRound(stopIndex)) {
      boardWithRegularTransfer(prevArrival, stopIndex, stopPos, boardSlack);
    }
  }

  @Override
  public void boardWithConstrainedTransfer(
    int stopIndex,
    int stopPos,
    int boardSlack,
    RaptorConstrainedBoardingSearch<T> txSearch
  ) {
    for (McStopArrival<T> prevArrival : state.listStopArrivalsPreviousRound(stopIndex)) {
      boardWithConstrainedTransfer(prevArrival, stopIndex, stopPos, boardSlack, txSearch);
    }
  }

  @Override
  public void addStartOnBoardAccessStopArrival(RaptorStartOnBoardAccess access, int boardTime) {
    state.addOnTripAccessStopArrival(access, boardTime);
  }

  @Nullable
  @Override
  public OnTripAccessArrivals<T> consumeStartOnBoardStopArrivalsForRoute(int routeIndex) {
    return state.consumeOnTripStopArrivalsForRoute(routeIndex);
  }

  @Override
  public void boardWithStartOnBoardAccess(
    ArrivalView<T> prevArrival,
    T trip,
    int stopPositionInPattern
  ) {
    if (!(prevArrival instanceof McStopArrival<T> prevMcArrival)) {
      throw new IllegalArgumentException(prevArrival.toString());
    }

    // Use the trip's exact departure time to find the same trip that was riding in the previous segment
    var boarding = boardingSupport.searchForRegularBoarding(
      trip.departure(stopPositionInPattern),
      stopPositionInPattern,
      RaptorConstants.ZERO
    );
    if (boarding.empty()) {
      throw new IllegalArgumentException("Unable to board trip " + trip + " from " + prevArrival);
    }
    // The arrivals of this ride start at the stop the segment starts at, not where it boarded
    board(prevMcArrival, prevArrival.stop(), boarding, false);
  }

  private void boardWithRegularTransfer(
    McStopArrival<T> prevArrival,
    int stopIndex,
    int stopPos,
    int boardSlack
  ) {
    var result = boardingSupport.searchForRegularBoarding(
      prevArrival.arrivalTime(),
      stopPos,
      boardSlack
    );
    if (!result.empty()) {
      board(prevArrival, stopIndex, result, true);
    }
  }

  private void boardWithConstrainedTransfer(
    McStopArrival<T> prevArrival,
    int stopIndex,
    int stopPos,
    int boardSlack,
    RaptorConstrainedBoardingSearch<T> txSearch
  ) {
    var boarding = boardingSupport.searchForConstrainedBoarding(
      prevArrival.mostRecentTransitArrival(),
      prevArrival.arrivalTime(),
      boardSlack,
      txSearch
    );
    if (boarding.empty()) {
      boardWithRegularTransfer(prevArrival, stopIndex, stopPos, boardSlack);
    } else if (!boarding.transferConstraint().isNotAllowed()) {
      board(prevArrival, stopIndex, boarding, true);
    }
  }

  /**
   * @param scanned {@code true} if an arrival is made for the ride at every stop after the stop
   *                position it boards at.
   */
  private void board(
    McStopArrival<T> prevArrival,
    final int stopIndex,
    final RaptorBoardOrAlightEvent<T> boarding,
    final boolean scanned
  ) {
    final T trip = boarding.trip();
    final int boardTime = boarding.time();

    // Only an access arrival has no previous arrival. The test for it is cheap, and the arrivals
    // are of several classes, so asking each of them how it arrived is not
    if (prevArrival.previous() == null && prevArrival.arrivedBy(ACCESS)) {
      int latestArrivalTime = boardTime - slackProvider.boardSlack(trip.pattern().slackIndex());
      prevArrival = prevArrival.timeShiftNewArrivalTime(latestArrivalTime);
    }

    final int boardC1 = calculateCostAtBoardTime(prevArrival, boarding);
    final int relativeBoardC1 = boardC1 + calculateOnTripRelativeCost(boardTime, trip);

    final int rideC2 = patternRideFactory.rideC2(prevArrival);
    final int position = patternRides.positionOf(trip.tripSortIndex(), relativeBoardC1, rideC2);

    // Most rides are rejected. A ride is created when it is added, or when it is rejected and a
    // listener is notified.
    if (position == PatternRideParetoSet.REJECTED && !patternRides.hasEventListener()) {
      return;
    }
    var ride = patternRideFactory.createPatternRide(
      prevArrival,
      boarding.stopPositionInPattern(),
      boardTime,
      boardC1,
      relativeBoardC1,
      trip
    );
    if (position == PatternRideParetoSet.REJECTED) {
      patternRides.notifyRejected(ride);
      return;
    }
    int tag = NOT_SCANNED;

    if (scanned && scannedRides != null) {
      tag = boarding.tripScheduleIndex();

      if (
        scannedRides.covers(
          patternIndex,
          tag,
          boarding.stopPositionInPattern(),
          prevArrival.round(),
          relativeBoardC1,
          rideC2
        )
      ) {
        tag = SILENT;
      }
    }
    patternRides.addAt(position, ride, tag);

    // The ride that is added may have dropped silent rides
    if (tag == SILENT || nSilentRides != 0) {
      nSilentRides = 0;
      for (int i = 0; i < patternRides.size(); ++i) {
        if (patternRides.tag(i) == SILENT) {
          ++nSilentRides;
        }
      }
    }
  }

  /**
   * The visit of the pattern of the rides in the ride set has ended. A ride that is still in the
   * set was there from its boarding on: it was scanned, unless it is silent or was boarded as
   * not scanned.
   */
  private void addScannedRides() {
    if (scannedRides == null) {
      return;
    }
    for (int i = 0; i < patternRides.size(); ++i) {
      final int tripScheduleIndex = patternRides.tag(i);

      if (tripScheduleIndex >= 0) {
        R ride = patternRides.get(i);
        scannedRides.add(
          patternIndex,
          tripScheduleIndex,
          ride.boardStopPosition(),
          ride.prevArrival().round(),
          ride.relativeC1(),
          ride.c2()
        );
      }
    }
  }

  /**
   * Calculate a cost for riding a trip. It should include the cost from the beginning of the
   * journey all the way until a trip is boarded. Any slack at the end of the last leg is not part
   * of this, because that is already accounted for. If the previous leg is an access leg, then it
   * is already time-shifted, which is important for this calculation to be correct.
   * <p>
   * Note! This depends on the {@code prevArrival} being set.
   */
  private int calculateCostAtBoardTime(
    McStopArrival<T> prevArrival,
    final RaptorBoardOrAlightEvent<T> boardEvent
  ) {
    return (
      prevArrival.c1() +
      c1Calculator.boardingCost(
        prevArrival.isFirstRound(),
        prevArrival.arrivalTime(),
        boardEvent.boardStopIndex(),
        boardEvent.time(),
        boardEvent.trip(),
        boardEvent.transferConstraint()
      )
    );
  }

  /**
   * Calculate a cost for riding a trip. The cost is used to compare trips boarding in the same
   * pattern with the same number of transfers. It is ok for the cost to be relative to any point in
   * place or time - as long as it can be used to compare to paths that started at the origin in the
   * same iteration, having used the same number-of-rounds to board trips in the same pattern.
   */
  private int calculateOnTripRelativeCost(int boardTime, T tripSchedule) {
    return c1Calculator.transitCost(tripSchedule.relativeTravelDuration(boardTime), tripSchedule);
  }
}
