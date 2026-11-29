package org.opentripplanner.raptor.rangeraptor.multicriteria.ride;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ScannedPatternRidesTest {

  private static final int PATTERN = 7;
  private static final int TRIP = 3;
  private static final int STOP_POS = 5;
  private static final int ROUND = 2;
  private static final int C1 = 1000;
  private static final int C2 = 4;

  private final ScannedPatternRides subject = new ScannedPatternRides();

  @Test
  void coversNothingBeforeARideIsAdded() {
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1, C2));
    assertFalse(subject.covers(0, 0, 0, 0, 0, 0));
  }

  @Test
  void coversARideWithTheSameValuesAndARelativeC1ThatIsNotLower() {
    subject.add(PATTERN, TRIP, STOP_POS, ROUND, C1, C2);

    assertTrue(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1, C2));
    assertTrue(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 - 1, C2));
  }

  @Test
  void doesNotCoverARideOfAnotherPatternTripBoardPositionRoundOrC2() {
    subject.add(PATTERN, TRIP, STOP_POS, ROUND, C1, C2);

    assertFalse(subject.covers(PATTERN + 1, TRIP, STOP_POS, ROUND, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP + 1, STOP_POS, ROUND, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS + 1, ROUND, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS - 1, ROUND, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND + 1, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND - 1, C1 + 1, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 + 1, C2 + 1));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 + 1, 0));
  }

  @Test
  void aRideTakesThePlaceOfTheRideWithItsValues() {
    subject.add(PATTERN, TRIP, STOP_POS, ROUND, C1, C2);
    subject.add(PATTERN, TRIP, STOP_POS, ROUND, C1 - 100, C2);

    assertTrue(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 - 100, C2));
    assertFalse(subject.covers(PATTERN, TRIP, STOP_POS, ROUND, C1 - 101, C2));
  }

  @Test
  void theZeroValuesAreARideAsAnyOther() {
    assertFalse(subject.covers(0, 0, 0, 0, 0, 0));

    subject.add(0, 0, 0, 0, 0, 0);

    assertTrue(subject.covers(0, 0, 0, 0, 0, 0));
    assertFalse(subject.covers(0, 0, 0, 0, -1, 0));
    assertFalse(subject.covers(0, 0, 0, 1, 0, 0));
  }

  /**
   * More rides than the table has entries are added, with few distinct values, so rides are
   * forgotten. A ride that was just added is covered. A ride that is covered was added, with a
   * relative c1 that is not higher: a ride that was forgotten, or never added, is not covered.
   */
  @Test
  void coversOnlyRidesThatWereAdded() {
    var random = new Random(11);
    var lastC1 = new HashMap<List<Integer>, Integer>();
    int nCovered = 0;
    int nForgotten = 0;

    for (int i = 0; i < 200_000; ++i) {
      int pattern = random.nextInt(500);
      int trip = random.nextInt(20);
      int stopPos = random.nextInt(10);
      int round = random.nextInt(3);
      int c2 = random.nextInt(2);
      int c1 = 1000 + random.nextInt(100);
      var key = List.of(pattern, trip, stopPos, round, c2);
      Integer added = lastC1.get(key);

      if (subject.covers(pattern, trip, stopPos, round, c1, c2)) {
        assertTrue(added != null && added <= c1, "ride " + i + " " + key + " " + c1);
        ++nCovered;
      } else if (added != null && added <= c1) {
        ++nForgotten;
      }

      if (random.nextBoolean()) {
        subject.add(pattern, trip, stopPos, round, c1, c2);
        lastC1.put(key, c1);

        assertTrue(subject.covers(pattern, trip, stopPos, round, c1, c2));
        assertTrue(subject.covers(pattern, trip, stopPos, round, c1 + 1, c2));
        assertFalse(subject.covers(pattern, trip, stopPos, round, c1 - 1, c2));
      }
    }
    // Both happen: there are 60 000 different rides, more than the table has entries
    assertTrue(nCovered > 1000, "covered: " + nCovered);
    assertTrue(nForgotten > 1000, "forgotten: " + nForgotten);
  }
}
