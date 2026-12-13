package com.mesaro.export;

import com.mesaro.reservation.Reservation;
import com.mesaro.reservation.ReservationRepository;
import com.mesaro.restaurant.RestaurantService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class RestaurantDataExportService {

    private final ReservationRepository reservationRepository;
    private final RestaurantService restaurantService;

    public RestaurantDataExportService(ReservationRepository reservationRepository,
                                       RestaurantService restaurantService) {
        this.reservationRepository = reservationRepository;
        this.restaurantService = restaurantService;
    }

    @PreAuthorize("@restaurantAccessGuard.hasAtLeastRole(#a0, 'OWNER')")
    public byte[] reservationsCsv(Long restaurantId) {
        restaurantService.findById(restaurantId);
        List<Reservation> reservations = reservationRepository.findByRestaurantIdOrderByStartAtUtcAscIdAsc(restaurantId);
        StringBuilder csv = new StringBuilder();
        csv.append("confirmation_code,guest_name,guest_email,guest_phone,party_size,start_at_utc,end_at_utc,status,notes\n");
        for (Reservation reservation : reservations) {
            csv.append(csvCell(reservation.getConfirmationCode())).append(',')
                    .append(csvCell(reservation.getGuestName())).append(',')
                    .append(csvCell(reservation.getGuestEmail())).append(',')
                    .append(csvCell(reservation.getGuestPhone())).append(',')
                    .append(reservation.getPartySize()).append(',')
                    .append(csvCell(reservation.getStartAtUtc().toString())).append(',')
                    .append(csvCell(reservation.getEndAtUtc().toString())).append(',')
                    .append(csvCell(reservation.getStatus().name())).append(',')
                    .append(csvCell(reservation.getNotes()))
                    .append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @PreAuthorize("@restaurantAccessGuard.hasAtLeastRole(#a0, 'OWNER')")
    public byte[] guestsCsv(Long restaurantId) {
        restaurantService.findById(restaurantId);
        List<Reservation> reservations = reservationRepository.findByRestaurantIdOrderByStartAtUtcAscIdAsc(restaurantId);
        Map<String, GuestRow> guests = new LinkedHashMap<>();
        for (Reservation reservation : reservations) {
            String email = reservation.getGuestEmail() == null
                    ? ""
                    : reservation.getGuestEmail().trim().toLowerCase(Locale.ROOT);
            GuestRow row = guests.computeIfAbsent(email, ignored -> new GuestRow());
            row.name = reservation.getGuestName();
            row.email = reservation.getGuestEmail();
            row.phone = reservation.getGuestPhone();
            row.count += 1;
        }
        List<GuestRow> rows = new ArrayList<>(guests.values());
        rows.sort(Comparator.comparing(row -> row.email == null ? "" : row.email.toLowerCase(Locale.ROOT)));

        StringBuilder csv = new StringBuilder();
        csv.append("guest_name,guest_email,guest_phone,reservation_count\n");
        for (GuestRow row : rows) {
            csv.append(csvCell(row.name)).append(',')
                    .append(csvCell(row.email)).append(',')
                    .append(csvCell(row.phone)).append(',')
                    .append(row.count)
                    .append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    static String csvCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String sanitized = value;
        char first = sanitized.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@') {
            sanitized = "'" + sanitized;
        }
        if (sanitized.indexOf(',') >= 0 || sanitized.indexOf('"') >= 0
                || sanitized.indexOf('\n') >= 0 || sanitized.indexOf('\r') >= 0) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    private static final class GuestRow {
        private String name;
        private String email;
        private String phone;
        private int count;
    }
}
