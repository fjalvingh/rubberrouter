package to.etc.rr.board;

/**
 * What was given cannot be used as it is (a board, a rule file, a checkpoint, a setting): the
 * message says what and is meant for the user. Not a fault of the router, so no stack trace is
 * shown, and the command line ends with a status of its own for it ({@code cli.Notes#INPUT}).
 */
public final class BadInput extends IllegalArgumentException {
  public BadInput(String message) {
    super(message);
  }
}
