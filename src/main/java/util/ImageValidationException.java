package util;

/**
 * Thrown when an uploaded or processed image fails format, size, or integrity validation.
 */
public class ImageValidationException extends FitMirrorException {
    private static final long serialVersionUID = 1L;

    public ImageValidationException(String message) {
        super(message);
    }

    public ImageValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
