package tn.clinic.rest;

import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.jsonb.JsonBindingFeature;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.OverlapException;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Exercises the JSON resources and exception mapping over real local HTTP requests. */
class RestApiHttpIntegrationTest {
    private final HttpClient client = HttpClient.newHttpClient();
    private final DoctorService doctorService = mock(DoctorService.class);
    private final SlotService slotService = mock(SlotService.class);
    private final AppointmentService appointmentService = mock(AppointmentService.class);
    private HttpServer server;
    private String baseUrl;

    @BeforeEach
    void startHttpApi() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        ResourceConfig application = new ResourceConfig()
                .register(new AbstractBinder() {
                    @Override
                    protected void configure() {
                        bind(doctorService).to(DoctorService.class);
                        bind(slotService).to(SlotService.class);
                        bind(appointmentService).to(AppointmentService.class);
                    }
                })
                .register(DoctorResource.class)
                .register(AppointmentResource.class)
                .register(ApiExceptionMapper.class)
                .register(JsonBindingFeature.class);
        baseUrl = "http://127.0.0.1:" + port + "/api/";
        server = GrizzlyHttpServerFactory.createHttpServer(URI.create(baseUrl), application, false);
        server.start();
    }

    @AfterEach
    void stopHttpApi() {
        if (server != null) {
            server.shutdownNow();
        }
    }

    @Test
    void listsDoctorsAsSafeJsonDtos() throws Exception {
        when(doctorService.findPublicDoctors()).thenReturn(List.of(
                new DoctorSummary(3L, "Dr Example", "Cardiology", 30)));

        HttpResponse<String> response = get("doctors");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().startsWith("["), response.body());
        assertTrue(response.body().contains("Dr Example"));
        assertTrue(response.body().contains("Cardiology"));
        assertFalse(response.body().toLowerCase().contains("password"));
    }

    @Test
    void returnsDoctorNotFoundAsJson404() throws Exception {
        when(doctorService.findPublicDoctor(404L)).thenReturn(null);

        HttpResponse<String> response = get("doctors/404");

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("NOT_FOUND"));
    }

    @Test
    void listsAvailableSlotsForTheRequestedDay() throws Exception {
        when(slotService.findOpenSlots(eq(3L), any())).thenReturn(List.of(new AvailableSlot(
                3L, "Dr Example", LocalDateTime.of(2026, 5, 13, 9, 0),
                LocalDateTime.of(2026, 5, 13, 9, 30), 30)));

        HttpResponse<String> response = get("doctors/3/slots?date=2026-05-13");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("09:00"));
        assertTrue(response.body().contains("\"available\":true"));
        verify(slotService).findOpenSlots(eq(3L), eq(java.time.LocalDate.of(2026, 5, 13)));
    }

    @Test
    void invalidSlotDateReturnsJson400() throws Exception {
        HttpResponse<String> response = get("doctors/3/slots?date=tomorrow");

        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("BAD_REQUEST"));
        verifyNoInteractions(slotService);
    }

    @Test
    void missingSlotDateReturnsJson400() throws Exception {
        HttpResponse<String> response = get("doctors/3/slots");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("BAD_REQUEST"));
        verifyNoInteractions(slotService);
    }

    @Test
    void malformedJsonReturnsJson400() throws Exception {
        HttpResponse<String> response = send("POST", "appointments", "{not-json");

        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("INVALID_JSON"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    void postsBookingThroughTheSharedServiceAndReturns201Location() throws Exception {
        when(appointmentService.book(isNull(), any())).thenReturn(new BookingConfirmation(
                "secret-code-1234567890", "Dr Example", LocalDateTime.of(2026, 5, 13, 9, 0),
                LocalDateTime.of(2026, 5, 13, 9, 30), "Patient Example"));
        String json = "{\"doctorId\":3,\"date\":\"2026-05-13\",\"start\":\"09:00\","
                + "\"patientName\":\"Patient Example\",\"patientPhone\":\"+216 20 123 456\","
                + "\"patientEmail\":\"Patient.Example@Gmail.Com\"}";

        HttpResponse<String> response = send("POST", "appointments", json);

        assertEquals(201, response.statusCode());
        assertTrue(response.headers().firstValue("Location").orElse("")
                .endsWith("/api/appointments/secret-code-1234567890"));
        assertTrue(response.body().contains("secret-code-1234567890"));
        assertTrue(response.body().contains("BOOKED"));
        var request = org.mockito.ArgumentCaptor.forClass(tn.clinic.domain.AppointmentRequest.class);
        verify(appointmentService).book(isNull(), request.capture());
        assertEquals(3L, request.getValue().doctorId());
        assertEquals(LocalDateTime.of(2026, 5, 13, 9, 0), request.getValue().startTime());
        assertEquals("Patient Example", request.getValue().patientName());
        assertEquals("+216 20 123 456", request.getValue().patientPhone());
        assertEquals("patient.example@gmail.com", request.getValue().patientEmail());
    }

    @Test
    void invalidBookingBodyReturnsFieldErrorsWithoutCallingTheService() throws Exception {
        HttpResponse<String> response = send("POST", "appointments",
                "{\"doctorId\":0,\"date\":\"invalid\",\"start\":\"bad\",\"patientName\":\" \"}");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("VALIDATION_ERROR"));
        assertTrue(response.body().contains("doctorId"));
        assertTrue(response.body().contains("date"));
        assertTrue(response.body().contains("patientName"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    void malformedDateTimeAndOversizedContactFieldsReturnFieldErrors() throws Exception {
        String json = "{\"doctorId\":3,\"date\":\"2026-02-30\",\"start\":\"09:00:30\","
                + "\"patientName\":\"" + "N".repeat(121) + "\","
                + "\"patientPhone\":\"" + "1".repeat(41) + "\","
                + "\"patientEmail\":\"not-an-email\"}";

        HttpResponse<String> response = send("POST", "appointments", json);

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("VALIDATION_ERROR"));
        for (String field : List.of("date", "start", "patientName", "patientPhone", "patientEmail")) {
            assertTrue(response.body().contains(field), "Expected validation error for " + field);
        }
        verifyNoInteractions(appointmentService);
    }

    @Test
    void missingPatientPhoneAndEmailReturnsValidationErrors() throws Exception {
        HttpResponse<String> missingBoth = send("POST", "appointments",
                "{\"doctorId\":3,\"date\":\"2026-05-13\",\"start\":\"09:00\","
                        + "\"patientName\":\"Patient Example\"}");

        assertEquals(400, missingBoth.statusCode());
        assertTrue(missingBoth.body().contains("patientPhone"));
        assertTrue(missingBoth.body().contains("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    void nonGmailPatientEmailReturnsValidationError() throws Exception {
        HttpResponse<String> wrongDomain = send("POST", "appointments",
                "{\"doctorId\":3,\"date\":\"2026-05-13\",\"start\":\"09:00\","
                        + "\"patientName\":\"Patient Example\",\"patientPhone\":\"+21620123456\","
                        + "\"patientEmail\":\"patient@yahoo.com\"}");

        assertEquals(400, wrongDomain.statusCode());
        assertTrue(wrongDomain.body().contains("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    void aPastBookingRejectedByTheServiceBecomesBadRequest() throws Exception {
        when(appointmentService.book(isNull(), any()))
                .thenThrow(new InvalidTimeRangeException("Choose a start time in the future."));

        HttpResponse<String> response = send("POST", "appointments",
                "{\"doctorId\":3,\"date\":\"2026-05-13\",\"start\":\"09:00\","
                        + "\"patientName\":\"Patient Example\",\"patientPhone\":\"+21620123456\","
                        + "\"patientEmail\":\"patient@gmail.com\"}");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("BAD_REQUEST"));
        verify(appointmentService).book(isNull(), any());
    }

    @Test
    void bookingRaceConflictIsMappedToJson409() throws Exception {
        when(appointmentService.book(isNull(), any())).thenThrow(new OverlapException());
        HttpResponse<String> response = send("POST", "appointments",
                "{\"doctorId\":3,\"date\":\"2026-05-13\",\"start\":\"09:00\","
                        + "\"patientName\":\"Patient Example\",\"patientPhone\":\"+21620123456\","
                        + "\"patientEmail\":\"patient@gmail.com\"}");

        assertEquals(409, response.statusCode());
        assertTrue(response.body().contains("CONFLICT"));
    }

    @Test
    void deletesByCancellationCodeAndReturns204() throws Exception {
        HttpResponse<String> response = send("DELETE", "appointments/secret-code", null);

        assertEquals(204, response.statusCode());
        assertTrue(response.body().isBlank());
        verify(appointmentService).cancel("secret-code");
    }

    @Test
    void returnsStaffScheduleDtoThroughTheServiceBoundary() throws Exception {
        when(appointmentService.scheduleFor(isNull(), eq(3L), any())).thenReturn(List.of(
                new tn.clinic.domain.ScheduleEntry(8L, 3L, "Dr Example",
                        LocalDateTime.of(2026, 5, 13, 9, 0), LocalDateTime.of(2026, 5, 13, 9, 30),
                        "Patient Example", null, null, AppointmentStatus.BOOKED, false)));

        HttpResponse<String> response = get("doctors/3/schedule?date=2026-05-13");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Patient Example"));
        verify(appointmentService).scheduleFor(isNull(), eq(3L), eq(java.time.LocalDate.of(2026, 5, 13)));
    }

    @Test
    void unauthenticatedAndForbiddenScheduleErrorsMapTo401And403Json() throws Exception {
        when(appointmentService.scheduleFor(isNull(), eq(3L), any()))
                .thenThrow(new tn.clinic.service.exception.AuthenticationRequiredException());
        HttpResponse<String> unauth = get("doctors/3/schedule?date=2026-05-13");
        assertEquals(401, unauth.statusCode());
        assertTrue(unauth.body().contains("UNAUTHORIZED"));

        when(appointmentService.scheduleFor(isNull(), eq(4L), any()))
                .thenThrow(new tn.clinic.service.exception.ForbiddenOperationException());
        HttpResponse<String> forbidden = get("doctors/4/schedule?date=2026-05-13");
        assertEquals(403, forbidden.statusCode());
        assertTrue(forbidden.body().contains("FORBIDDEN"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .version(HttpClient.Version.HTTP_1_1)
                        .header("Accept", "application/json")
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Accept", "application/json");
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
