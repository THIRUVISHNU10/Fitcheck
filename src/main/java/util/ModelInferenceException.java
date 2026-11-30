package util;

/**
 * Thrown when ONNX model loading or pose estimation inference encounters an error.
 */
public class ModelInferenceException extends FitMirrorException {
    private static final long serialVersionUID = 1L;

    public ModelInferenceException(String message) {
        super(message);
    }

    public ModelInferenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
