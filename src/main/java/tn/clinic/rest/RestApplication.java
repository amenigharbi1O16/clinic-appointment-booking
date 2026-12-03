package tn.clinic.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import tn.clinic.rest.AppointmentResource;
import tn.clinic.rest.ApiExceptionMapper;
import tn.clinic.rest.CsrfResource;
import tn.clinic.rest.DoctorResource;
import tn.clinic.web.filter.RestSecurityFilter;

import java.util.Set;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Configures and activates the JAX-RS REST API root under {@code /api}.
 *
 * <p><b>Collaborators:</b> Registers {@link DoctorResource}, {@link AppointmentResource},
 * {@link AuthResource}, {@link CsrfResource}, {@link ApiExceptionMapper}, and
 * {@link RestSecurityFilter}; unsafe methods are additionally guarded upstream by
 * {@code CsrfFilter} mapped in {@code web.xml}.</p>
 */
@ApplicationPath("/api")
public class RestApplication extends Application {
    /**
     * Returns the explicit set of JAX-RS resource and provider classes deployed under {@code /api}.
     * Explicit registration keeps the exposed API surface auditable without classpath scanning.
     *
     * @return immutable set of REST resource, exception-mapper, and security-filter classes
     */
    @Override
    public Set<Class<?>> getClasses() {
        return Set.of(
                DoctorResource.class,
                AppointmentResource.class,
                AuthResource.class,
                CsrfResource.class,
                ApiExceptionMapper.class,
                RestSecurityFilter.class);
    }
}
