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

/** Read-only doctor, availability and staff-schedule JSON endpoints. */
@Path("/doctors")
@Produces(MediaType.APPLICATION_JSON)
public class DoctorResource {
    @Inject
    private DoctorService doctorService;

    @Inject
    private SlotService slotService;

    @Inject
    private AppointmentService appointmentService;

    /** Public no-argument constructor is required by JAX-RS resource instantiation. */
    public DoctorResource() {
    }

    /** Returns active doctors as DTOs and never serializes a JPA entity. */
    @GET
    public Response listDoctors() {
        return Response.ok(doctorService.findPublicDoctors().stream().map(DoctorDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /** Returns one active doctor's public details or a controlled 404. */
    @GET
    @Path("{id}")
    public Response getDoctor(@PathParam("id") String id) {
        DoctorSummary doctor = doctorService.findPublicDoctor(parseDoctorId(id));
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        return Response.ok(DoctorDto.from(doctor)).type(MediaType.APPLICATION_JSON).build();
    }

    /** Lists open candidate intervals for a requested local clinic date. */
    @GET
    @Path("{id}/slots")
    public Response getSlots(@PathParam("id") String id, @QueryParam("date") String date) {
        Long doctorId = parseDoctorId(id);
        LocalDate selectedDate = parseDate(date);
        return Response.ok(slotService.findOpenSlots(doctorId, selectedDate).stream()
                        .map(SlotDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Returns a staff-only schedule. The filter establishes the session identity, while the
     * shared service remains responsible for role and doctor-ownership authorization.
     */
    @GET
    @Path("{id}/schedule")
    public Response getSchedule(@PathParam("id") String id,
                                @QueryParam("date") String date,
                                @Context SecurityContext securityContext) {
        Long doctorId = parseDoctorId(id);
        LocalDate selectedDate = parseDate(date);
        Principal principal = securityContext == null ? null : securityContext.getUserPrincipal();
        Actor actor = principal instanceof ActorPrincipal actorPrincipal ? actorPrincipal.actor() : null;
        List<ScheduleEntry> schedule = appointmentService.scheduleFor(actor, doctorId, selectedDate);
        return Response.ok(schedule.stream().map(ScheduleItemDto::from).toList())
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /** Parses a positive path ID and converts malformed values into a controlled client error. */
    private Long parseDoctorId(String value) {
        try {
            long id = Long.parseLong(value == null ? "" : value);
            if (id <= 0) {
                throw new NumberFormatException("ID must be positive");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new InvalidTimeRangeException("Doctor ID must be a positive integer.");
        }
    }

    /** Parses the required clinic-local ISO date and rejects missing or malformed query values. */
    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value == null ? "" : value);
        } catch (DateTimeParseException exception) {
            throw new InvalidTimeRangeException("Date must use the ISO format YYYY-MM-DD.");
        }
    }
}
