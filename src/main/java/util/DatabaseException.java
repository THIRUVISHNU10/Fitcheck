package util;

/**
 * Thrown when SQLite persistence or schema initialization fails.
 */
public class DatabaseException extends FitMirrorException {
    private static final long serialVersionUID = 1L;

    public DatabaseException(String message) {
        super(message);
    }

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
