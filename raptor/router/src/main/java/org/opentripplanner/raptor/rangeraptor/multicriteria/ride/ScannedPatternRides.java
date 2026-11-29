package org.opentripplanner.raptor.rangeraptor.multicriteria.ride;

/**
 * The rides of a search that were scanned: an arrival was made for the ride at every stop of its
 * pattern after its boarding.
 * <p>
 * A ride that boards the same trip at the same stop position as a scanned ride, in the same
 * round, with the same c2 and at a relative c1 that is not lower, is covered by it. Its arrival at
 * a stop has the time, the round and the c2 of the arrival of the scanned ride, and a c1 that is
 * not lower. Whatever rejected or accepted the arrival of the scanned ride rejects it: the stop
 * arrivals and the destination arrivals of a search only get better, and the iterations of a
 * search run from the latest departure to the earliest. So a covered ride gives no arrival that
 * is accepted.
 * <p>
 * The rides are kept in a table of a fixed size, with one entry for each hash of the pattern, the
 * trip, the board position, the round and the c2 of a ride. A ride that is added takes the place
 * of the ride in its entry, so a scanned ride may be forgotten: it then covers nothing, which is
 * always safe.
 */
public final class ScannedPatternRides {

  /** The values of an entry: pattern, trip, board position, round, c2 and relative c1. */
  private static final int N_VALUES = 6;

  /** The number of entries, a power of two. The table is 400 kB. */
  private static final int N_ENTRIES = 1 << 14;

  /** Created when the first ride is added: {@code null} until then. */
  private int[] table = null;

  /**
   * Add a ride that was scanned.
   *
   * @param patternIndex      the index of the pattern of the ride.
   * @param tripScheduleIndex the index of the trip in the timetable of the pattern.
   * @param boardStopPos      the stop position in the pattern where the ride boarded.
   * @param round             the round of the arrival the ride boarded from.
   */
  public void add(
    int patternIndex,
    int tripScheduleIndex,
    int boardStopPos,
    int round,
    int relativeC1,
    int c2
  ) {
    if (table == null) {
      table = new int[N_ENTRIES * N_VALUES];
    }
    final int[] t = table;
    final int i = indexOf(patternIndex, tripScheduleIndex, boardStopPos, round, c2);

    // Zero is in place of the pattern in an entry that is not used
    t[i] = patternIndex + 1;
    t[i + 1] = tripScheduleIndex;
    t[i + 2] = boardStopPos;
    t[i + 3] = round;
    t[i + 4] = c2;
    t[i + 5] = relativeC1;
  }

  /**
   * {@code true} if a scanned ride covers a ride with the given values: the same pattern, trip,
   * board position, round and c2, and a relative c1 that is not higher. {@code false} does not
   * mean that no such ride was scanned.
   */
  public boolean covers(
    int patternIndex,
    int tripScheduleIndex,
    int boardStopPos,
    int round,
    int relativeC1,
    int c2
  ) {
    final int[] t = table;

    if (t == null) {
      return false;
    }
    final int i = indexOf(patternIndex, tripScheduleIndex, boardStopPos, round, c2);

    return (
      t[i] == patternIndex + 1 &&
      t[i + 1] == tripScheduleIndex &&
      t[i + 2] == boardStopPos &&
      t[i + 3] == round &&
      t[i + 4] == c2 &&
      t[i + 5] <= relativeC1
    );
  }

  /** The index in the table of the entry for a ride with the given values. */
  private static int indexOf(
    int patternIndex,
    int tripScheduleIndex,
    int boardStopPos,
    int round,
    int c2
  ) {
    int hash =
      (((patternIndex * 31 + tripScheduleIndex) * 31 + boardStopPos) * 31 + round) * 31 + c2;
    // The high bits of this product depend on every bit of the hash
    hash *= 0x9E3779B1;
    return ((hash ^ (hash >>> 16)) & (N_ENTRIES - 1)) * N_VALUES;
  }
}
