package juloo.keyboard2;

public final class Gesture
{
  /** The pointer direction that caused the last state change.
      Integer from 0 to 15. */
  int current_dir;

  State state;
  private final int circle_sensitivity;

  public Gesture(int starting_direction)
  {
    this(starting_direction, 2);
  }

  public Gesture(int starting_direction, int circle_sensitivity)
  {
    current_dir = starting_direction;
    state = State.Swiped;
    this.circle_sensitivity = Math.max(1, circle_sensitivity);
  }

  enum State
  {
    Swiped,
    Rotating_clockwise,
    Rotating_anticlockwise,
    Ended_swipe,
    Ended_center,
    Ended_clockwise,
    Ended_anticlockwise
  }

  public enum Name
  {
    None,
    Swipe,
    Roundtrip,
    Circle,
    Anticircle
  }

  public Name get_gesture()
  {
    switch (state)
    {
      case Swiped: return Name.Swipe;
      case Rotating_clockwise:
      case Rotating_anticlockwise:
      case Ended_clockwise:
      case Ended_anticlockwise: return Name.None;
      case Ended_swipe: return Name.Roundtrip;
      case Ended_center:
        switch (current_dir)
        {
          case 0: return Name.Circle;
          case 1: return Name.Anticircle;
        }
    }
    return Name.None;
  }

  public int current_direction()
  {
    return current_dir;
  }

  public boolean is_in_progress()
  {
    switch (state)
    {
      case Swiped:
      case Rotating_clockwise:
      case Rotating_anticlockwise:
        return true;
      default:
        return false;
    }
  }

  /** The pointer moved back to the center region. */
  public void moved_to_center()
  {
    switch (state)
    {
      case Swiped:
        state = State.Ended_swipe;
        break;
      case Rotating_clockwise:
        state = State.Ended_center;
        current_dir = 0;
        break;
      case Rotating_anticlockwise:
        state = State.Ended_center;
        current_dir = 1;
        break;
    }
  }

  /** The pointer is no longer touching the screen. */
  public void pointer_up()
  {
    switch (state)
    {
      case Swiped:
        state = State.Ended_swipe;
        break;
      case Rotating_clockwise:
        state = State.Ended_clockwise;
        break;
      case Rotating_anticlockwise:
        state = State.Ended_anticlockwise;
        break;
    }
  }

  /** Returns [true] if the gesture changed state and [get_gesture] must be
      reevaluated. */
  public boolean changed_direction(int direction)
  {
    int d = dir_diff(current_dir, direction);
    boolean clockwise = d > 0;
    switch (state)
    {
      case Swiped:
        if (Math.abs(d) < circle_sensitivity)
          return false;
        state = (clockwise) ?
          State.Rotating_clockwise : State.Rotating_anticlockwise;
        current_dir = direction;
        return true;
      case Rotating_clockwise:
      case Rotating_anticlockwise:
        if (d == 0)
          return false;
        if ((state == State.Rotating_clockwise) == clockwise)
        {
          current_dir = direction;
          return false;
        }
        state = State.Ended_clockwise;
        return true;
    }
    return false;
  }

  /** Signed difference between two directions, between -7 and 8. */
  static int dir_diff(int d1, int d2)
  {
    final int n = 16;
    return (d2 - d1 + n + n / 2) % n - n / 2;
  }
}
