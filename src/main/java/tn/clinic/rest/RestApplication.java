package tn.clinic.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import tn.clinic.rest.AppointmentResource;
import tn.clinic.rest.ApiExceptionMapper;
import tn.clinic.rest.CsrfResource;
import tn.clinic.rest.DoctorResource;
import tn.clinic.web.filter.RestSecurityFilter;

import java.util.Set;

/** Activates the JSON API under the application-relative /api path. */
@ApplicationPath("/api")
public class RestApplication extends Application {
    /** Explicit registration makes the API surface reviewable and avoids relying on server-wide scanning. */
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
