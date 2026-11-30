package util;

/**
 * Base checked exception for all FitMirror AR domain and infrastructure errors.
 */
public class FitMirrorException extends Exception {
    private static final long serialVersionUID = 1L;

    public FitMirrorException(String message) {
        super(message);
    }

    public FitMirrorException(String message, Throwable cause) {
        super(message, cause);
    }
}
