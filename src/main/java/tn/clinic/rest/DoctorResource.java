package tn.clinic.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.domain.ScheduleEntry;
import tn.clinic.rest.dto.DoctorDto;
import tn.clinic.rest.dto.ScheduleItemDto;
import tn.clinic.rest.dto.SlotDto;
import tn.clinic.rest.security.ActorPrincipal;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Read-only REST endpoints exposing public doctor listings, open booking slots, and
 * staff-protected daily schedules under {@code /api/doctors}.
 *
 * <p><b>Routes &amp; Security:</b>
 * <ul>
 *   <li>{@code GET /api/doctors} — public active doctor catalog via {@link DoctorService#findPublicDoctors()}.</li>
 *   <li>{@code GET /api/doctors/{id}} — public active doctor profile via {@link DoctorService#findPublicDoctor(Long)}.</li>
 *   <li>{@code GET /api/doctors/{id}/slots?date=YYYY-MM-DD} — public open slot intervals via
 *       {@link SlotService#findOpenSlots(Long, LocalDate)}.</li>
 *   <li>{@code GET /api/doctors/{id}/schedule?date=YYYY-MM-DD} — staff-only daily schedule via
 *       {@link AppointmentService#scheduleFor(Actor, Long, LocalDate)}; {@code RestSecurityFilter}
 *       requires an active session and injects {@link ActorPrincipal} into {@link SecurityContext},
 *       while {@link AppointmentService} enforces role and doctor-ownership rules.</li>
 * </ul>
 * All entities are mapped to safe DTOs ({@link DoctorDto}, {@link SlotDto}, {@link ScheduleItemDto})
 * and exceptions translate through {@link ApiExceptionMapper}.</p>
 */
@Path("/doctors")
@Produces(MediaType.APPLICATION_JSON)
public class DoctorResource {
    @Inject
    private DoctorService doctorService;

    @Inject
    private SlotService slotService;

    @Inject
    private AppointmentService appointmentService;

    /** Public no-argument constructor required by JAX-RS resource instantiation. */
    public DoctorResource() {
    }

    /**
     * Lists all active public doctors mapped to {@link DoctorDto}, never exposing JPA entities.
     *
     * @return HTTP 200 JSON array of {@link DoctorDto}
     */
    @GET
    public Response listDoctors() {
        // Fetch active doctors from DoctorService and project each summary to a safe JSON DTO.
        return Response.ok(doctorService.findPublicDoctors().stream().map(DoctorDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Returns public details for one active doctor by ID, or throws {@link ResourceNotFoundException} (404).
     *
     * @param id positive doctor identifier parsed from the path parameter
     * @return HTTP 200 JSON {@link DoctorDto}
     */
    @GET
    @Path("{id}")
    public Response getDoctor(@PathParam("id") String id) {
        // Parse and validate the path ID, then query the public doctor summary.
        DoctorSummary doctor = doctorService.findPublicDoctor(parseDoctorId(id));
        // Map unknown or inactive doctors to a safe 404 NOT_FOUND response.
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Return 200 OK with the public DoctorDto projection.
        return Response.ok(DoctorDto.from(doctor)).type(MediaType.APPLICATION_JSON).build();
    }

    /**
     * Calculates currently open consultation intervals for a doctor on a given clinic-local date.
     *
     * @param id   positive doctor identifier from the path
     * @param date required ISO date ({@code YYYY-MM-DD}) from the query string
     * @return HTTP 200 JSON array of open {@link SlotDto} intervals
     */
    @GET
    @Path("{id}/slots")
    public Response getSlots(@PathParam("id") String id, @QueryParam("date") String date) {
        // Parse and validate the positive doctor ID path parameter.
        Long doctorId = parseDoctorId(id);
        // Parse and validate the required ISO YYYY-MM-DD query date.
        LocalDate selectedDate = parseDate(date);
        // Query SlotService for non-past, non-overlapping open slots and map to SlotDto.
        return Response.ok(slotService.findOpenSlots(doctorId, selectedDate).stream()
                        .map(SlotDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Returns the staff-only active appointment schedule for a doctor on the requested date.
     *
     * <p><b>Security Context:</b> {@code RestSecurityFilter} authenticates the HTTP session and
     * populates {@link ActorPrincipal}; {@link AppointmentService#scheduleFor(Actor, Long, LocalDate)}
     * enforces Reception/Doctor role and doctor-ownership authorization.</p>
     *
     * @param id              positive doctor identifier from the path
     * @param date            required ISO date ({@code YYYY-MM-DD}) from the query string
     * @param securityContext JAX-RS security context carrying the verified {@link ActorPrincipal}
     * @return HTTP 200 JSON array of {@link ScheduleItemDto}
     */
    @GET
    @Path("{id}/schedule")
    public Response getSchedule(@PathParam("id") String id,
                                @QueryParam("date") String date,
                                @Context SecurityContext securityContext) {
        // Parse and validate the positive doctor ID path parameter.
        Long doctorId = parseDoctorId(id);
        // Parse and validate the required ISO YYYY-MM-DD query date.
        LocalDate selectedDate = parseDate(date);
        // Extract the authenticated Principal set by RestSecurityFilter.
        Principal principal = securityContext == null ? null : securityContext.getUserPrincipal();
        // Unwrap the domain Actor snapshot for downstream role/ownership authorization.
        Actor actor = principal instanceof ActorPrincipal actorPrincipal ? actorPrincipal.actor() : null;
        // Delegate authorization and BOOKED-only schedule retrieval to AppointmentService.
        List<ScheduleEntry> schedule = appointmentService.scheduleFor(actor, doctorId, selectedDate);
        // Map authorized schedule rows to staff-only ScheduleItemDto JSON objects.
        return Response.ok(schedule.stream().map(ScheduleItemDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Parses a positive numeric doctor ID from the request path.
     *
     * @param value raw path parameter string
     * @return positive {@link Long} doctor ID
     * @throws InvalidTimeRangeException when missing, non-numeric, or non-positive (mapped to HTTP 400)
     */
    private Long parseDoctorId(String value) {
        try {
            // Parse raw text safely, treating null as empty to trigger NumberFormatException.
            long id = Long.parseLong(value == null ? "" : value);
            // Reject zero or negative identifiers.
            if (id <= 0) {
                throw new NumberFormatException("ID must be positive");
            }
            return id;
        } catch (NumberFormatException exception) {
            // Translate parse or positivity failures to a controlled 400 BAD_REQUEST error.
            throw new InvalidTimeRangeException("Doctor ID must be a positive integer.");
        }
    }

    /**
     * Parses a required ISO-8601 local date ({@code YYYY-MM-DD}) from the {@code date} query parameter.
     *
     * @param value raw query parameter string
     * @return parsed {@link LocalDate}
     * @throws InvalidTimeRangeException when missing or malformed (mapped to HTTP 400)
     */
    private LocalDate parseDate(String value) {
        try {
            // Parse ISO date string, converting null to empty so missing query parameters fail cleanly.
            return LocalDate.parse(value == null ? "" : value);
        } catch (DateTimeParseException exception) {
            // Translate missing or malformed date strings into a controlled 400 BAD_REQUEST error.
            throw new InvalidTimeRangeException("Date must use the ISO format YYYY-MM-DD.");
        }
    }
}
