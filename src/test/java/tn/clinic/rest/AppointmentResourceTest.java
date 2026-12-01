package tn.clinic.rest;

import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriBuilder;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.model.Role;
import tn.clinic.rest.dto.AppointmentRequestDto;
import tn.clinic.rest.security.ActorPrincipal;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;

import java.lang.reflect.Field;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Confirms the REST boundary preserves an authenticated actor for the shared booking service. */
class AppointmentResourceTest {

    @Test
    void forwardsReceptionActorAndValidatedRequestToAppointmentService() throws Exception {
        AppointmentService service = mock(AppointmentService.class);
        AppointmentResource resource = new AppointmentResource();
        Field serviceField = AppointmentResource.class.getDeclaredField("appointmentService");
        serviceField.setAccessible(true);
        serviceField.set(resource, service);
        Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getUserPrincipal()).thenReturn(new ActorPrincipal(reception));
        UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getAbsolutePathBuilder())
                .thenReturn(UriBuilder.fromUri("http://localhost/api/appointments"));
        LocalDateTime start = LocalDateTime.of(2030, 5, 13, 9, 0);
        when(service.book(same(reception), any())).thenReturn(new BookingConfirmation(
                "secret-code-1234567890", "Dr Example", start, start.plusMinutes(30), "Patient Example"));

        AppointmentRequestDto body = new AppointmentRequestDto();
        body.setDoctorId(3L);
        body.setDate("2030-05-13");
        body.setStart("09:00");
        body.setPatientName("Patient Example");
        body.setPatientPhone("+21620123456");
        body.setPatientEmail("Patient.Example@Gmail.Com");

        var response = resource.create(body, uriInfo, securityContext);

        assertEquals(201, response.getStatus());
        assertEquals("http://localhost/api/appointments/secret-code-1234567890",
                response.getLocation().toString());
        var request = org.mockito.ArgumentCaptor.forClass(AppointmentRequest.class);
        verify(service).book(same(reception), request.capture());
        assertEquals(3L, request.getValue().doctorId());
        assertEquals(start, request.getValue().startTime());
        assertEquals("+21620123456", request.getValue().patientPhone());
        assertEquals("patient.example@gmail.com", request.getValue().patientEmail());
    }
}
