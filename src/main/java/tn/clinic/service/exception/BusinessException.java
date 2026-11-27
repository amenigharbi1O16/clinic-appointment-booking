package tn.clinic.service.exception;

/** Base type for expected business failures that the web layer can translate safely. */
public abstract class BusinessException extends RuntimeException {

    /** Creates a business failure with a safe, user-displayable message. */
    protected BusinessException(String message) {
        super(message);
    }
}
