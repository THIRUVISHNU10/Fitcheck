package util;

/**
 * Thrown when login, registration, or session validation fails.
 */
public class AuthenticationException extends FitMirrorException {
    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
