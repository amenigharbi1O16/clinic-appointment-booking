package tn.clinic.service.exception;

/** Signals that a requested doctor, slot, account, or appointment does not exist. */
public class ResourceNotFoundException extends BusinessException {
    /** Creates a safe not-found failure without exposing persistence details. */
    public ResourceNotFoundException(String resource) { super(resource + " was not found."); }
}
