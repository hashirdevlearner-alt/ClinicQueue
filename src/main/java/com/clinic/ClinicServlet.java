
package com.clinic;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.time.*;
import java.util.*;

import static com.clinic.Db.*;

@WebServlet(urlPatterns = {"/app"})
public class ClinicServlet extends HttpServlet {

    private static final ZoneId ZONE =
        ZoneId.of("Asia/Kolkata");

    private static final Set<String> STATUSES = Set.of(
        "WAITING",
        "IN_CONSULTATION",
        "COMPLETED",
        "CANCELLED"
    );

    // ==========================================
    // LOGIN RATE LIMITING
    // ==========================================

    private final ArrayDeque<Long> loginAttempts =
        new ArrayDeque<>();

    private synchronized boolean allowLogin() {

        long now = System.nanoTime();

        long window =
            java.util.concurrent.TimeUnit.MINUTES.toNanos(1);

        while (!loginAttempts.isEmpty()
                && now - loginAttempts.peekFirst() >= window) {
            loginAttempts.removeFirst();
        }

        if (loginAttempts.size() >= 15) {
            return false;
        }

        loginAttempts.addLast(now);

        return true;
    }

    // ==========================================
    // INPUT VALIDATION
    // ==========================================

    private String p(HttpServletRequest r, String k) {

        String v = r.getParameter(k);

        return v == null ? "" : v.trim();
    }

    private String required(
            HttpServletRequest r, String k, int max) {

        String v = p(r, k);

        if (v.isEmpty() || v.length() > max) {
            throw new IllegalArgumentException(
                "Please enter a valid " + k + "."
            );
        }

        return v;
    }

    private int integer(
            HttpServletRequest r,
            String k,
            int min,
            int max) {

        try {

            int n = Integer.parseInt(p(r, k));

            if (n < min || n > max) {
                throw new NumberFormatException();
            }

            return n;

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                "Invalid " + k + "."
            );
        }
    }

    private LocalDate date(HttpServletRequest r) {

        try {

            return p(r, "date").isEmpty()
                ? LocalDate.now(ZONE)
                : LocalDate.parse(p(r, "date"));

        } catch (Exception e) {

            throw new IllegalArgumentException(
                "Invalid visit date."
            );
        }
    }

    private LocalTime time(
            HttpServletRequest r, String k) {

        try {

            return LocalTime.parse(p(r, k))
                .withSecond(0)
                .withNano(0);

        } catch (Exception e) {

            throw new IllegalArgumentException(
                "Invalid time."
            );
        }
    }

    // ==========================================
    // ROLE BASED ACCESS CONTROL
    // ==========================================

    private boolean admin(HttpServletRequest r) {

        return "ADMIN".equals(
            r.getSession().getAttribute("role")
        );
    }

    private void requireAdmin(HttpServletRequest r) {

        if (!admin(r)) {
            throw new IllegalArgumentException(
                "Admin access required."
            );
        }
    }

    // ==========================================
    // CSRF PROTECTION
    // ==========================================

    private void csrf(HttpServletRequest r) {

        if (r.getSession().getAttribute("csrf") == null) {

            r.getSession().setAttribute(
                "csrf",
                UUID.randomUUID().toString()
            );
        }
    }

    private boolean validCsrf(HttpServletRequest r) {

        HttpSession session = r.getSession(false);

        String supplied = r.getParameter("csrf");

        if (session == null
                || supplied == null
                || supplied.length() != 36) {

            return false;
        }

        Object expected = session.getAttribute("csrf");

        return expected instanceof String token
            && java.security.MessageDigest.isEqual(

                token.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8
                ),

                supplied.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8
                )
            );
    }

    // ==========================================
    // REDIRECTION AND FLASH MESSAGES
    // ==========================================

    private void redirect(
            HttpServletRequest r,
            HttpServletResponse s,
            String page) throws IOException {

        s.sendRedirect(
            r.getContextPath() + "/app?page=" + page
        );
    }

    private void flash(
            HttpServletRequest r,
            String msg,
            boolean error) {

        r.getSession().setAttribute("flash", msg);

        r.getSession().setAttribute(
            "flashError", error
        );
    }

    // ==========================================
    // AUTHENTICATION VERIFICATION
    // ==========================================

    private boolean authenticated(
            HttpServletRequest r,
            Connection c) throws SQLException {

        Object id = r.getSession().getAttribute("uid");

        if (id == null) {
            return false;
        }

        var user = one(
            c,
            "SELECT role,active FROM users WHERE id=?",
            id
        );

        if (user == null
                || !truth(user.get("active"))) {

            r.getSession().invalidate();

            return false;
        }

        if (!Set.of("ADMIN", "RECEPTIONIST")
                .contains(String.valueOf(user.get("role")))) {

            r.getSession().invalidate();

            return false;
        }

        r.getSession().setAttribute(
            "role", user.get("role")
        );

        return true;
    }

    private boolean truth(Object o) {

        return Boolean.TRUE.equals(o)
            || (o instanceof Number n
                && n.intValue() != 0);
    }

    // ==========================================
    // HTTP SECURITY HEADERS
    // ==========================================

    private void headers(HttpServletResponse s) {

        s.setContentType("text/html;charset=UTF-8");

        s.setHeader(
            "Cache-Control", "no-store"
        );

        s.setHeader(
            "X-Content-Type-Options", "nosniff"
        );

        s.setHeader(
            "X-Frame-Options", "DENY"
        );

        s.setHeader(
            "Referrer-Policy", "no-referrer"
        );

        s.setHeader(
            "Content-Security-Policy",
            "default-src 'self'; " +
            "script-src 'self'; " +
            "style-src 'self'; " +
            "object-src 'none'; " +
            "base-uri 'none'; " +
            "frame-ancestors 'none'; " +
            "form-action 'self'"
        );

        s.setHeader(
            "Permissions-Policy",
            "camera=(), microphone=(), geolocation=()"
        );
    }

    // ==========================================
    // PAGE RENDERING
    // ==========================================

    private void render(
            HttpServletRequest r,
            HttpServletResponse s,
            String page)
            throws ServletException, IOException {

        csrf(r);

        r.setAttribute("page", page);

        r.setAttribute(
            "flash",
            r.getSession().getAttribute("flash")
        );

        r.setAttribute(
            "flashError",
            r.getSession().getAttribute("flashError")
        );

        r.getSession().removeAttribute("flash");

        r.getSession().removeAttribute("flashError");

        r.getRequestDispatcher(
            "/WEB-INF/views/" + page + ".jsp"
        ).forward(r, s);
    }

    // ==========================================
    // GET REQUEST
    // ==========================================

    @Override
    protected void doGet(
            HttpServletRequest r,
            HttpServletResponse s)
            throws ServletException, IOException {

        headers(s);

        String page = p(r, "page");

        if (page.isEmpty()) {
            page = "dashboard";
        }

        try (Connection c = open()) {

            if (!authenticated(r, c)) {

                render(r, s, "login");

                return;
            }

            if (!Set.of(
                    "dashboard",
                    "doctors",
                    "booking",
                    "queue",
                    "reports"
                ).contains(page)) {

                page = "dashboard";
            }

            LocalDate day = date(r);

            r.setAttribute("date", day);

            r.setAttribute(
                "today", LocalDate.now(ZONE)
            );

            var doctors = rows(
                c,
                "SELECT * FROM doctors ORDER BY name"
            );

            r.setAttribute("doctors", doctors);

            int doctor = p(r, "doctor").isEmpty()
                ? 0
                : integer(
                    r, "doctor", 0, Integer.MAX_VALUE
                );

            r.setAttribute("doctor", doctor);

            // Appointment Booking Page

            if (page.equals("booking") && doctor > 0) {

                var d = one(
                    c,
                    "SELECT * FROM doctors WHERE id=?",
                    doctor
                );

                if (d != null && truth(d.get("active"))) {

                    r.setAttribute(
                        "slots", available(c, d, day)
                    );
                }
            }

            // Dashboard, Queue and Reports

            if (Set.of(
                    "dashboard", "queue", "reports"
                ).contains(page)) {

                String status = p(r, "status");

                String search = p(r, "q");

                if (!status.isEmpty()
                        && !STATUSES.contains(status)) {

                    throw new IllegalArgumentException(
                        "Invalid status."
                    );
                }

                if (search.length() > 100) {

                    throw new IllegalArgumentException(
                        "Search too long."
                    );
                }

                r.setAttribute("status", status);

                r.setAttribute("q", search);

                var counts = one(
                    c,

                    "SELECT COUNT(*) total, " +

                    "COALESCE(SUM(CASE WHEN " +
                    "status='WAITING' THEN 1 ELSE 0 END),0) waiting, " +

                    "COALESCE(SUM(CASE WHEN " +
                    "status='IN_CONSULTATION' THEN 1 ELSE 0 END),0) consulting, " +

                    "COALESCE(SUM(CASE WHEN " +
                    "status='COMPLETED' THEN 1 ELSE 0 END),0) completed, " +

                    "COALESCE(SUM(CASE WHEN " +
                    "status='CANCELLED' THEN 1 ELSE 0 END),0) cancelled " +

                    "FROM appointments " +
                    "WHERE visit_date=? " +
                    "AND (?=0 OR doctor_id=?)",

                    day, doctor, doctor
                );

                r.setAttribute("counts", counts);

                r.setAttribute(
                    "appointments",

                    rows(
                        c,

                        "SELECT a.*,d.name doctor_name " +
                        "FROM appointments a " +
                        "JOIN doctors d ON d.id=a.doctor_id " +
                        "WHERE a.visit_date=? " +
                        "AND (?=0 OR a.doctor_id=?) " +
                        "AND (?='' OR a.status=?) " +
                        "AND (?='' OR a.patient_name LIKE ? " +
                        "OR a.phone LIKE ? " +
                        "OR CAST(a.token AS VARCHAR(20))=?) " +
                        "ORDER BY d.name,a.token",

                        day,
                        doctor,
                        doctor,
                        status,
                        status,
                        search,
                        "%" + search + "%",
                        "%" + search + "%",
                        search
                    )
                );

                r.setAttribute(
                    "next",

                    rows(
                        c,

                        "SELECT d.name doctor_name, " +
                        "MIN(a.token) token " +
                        "FROM appointments a " +
                        "JOIN doctors d ON d.id=a.doctor_id " +
                        "WHERE a.visit_date=? " +
                        "AND a.status='WAITING' " +
                        "AND (?=0 OR a.doctor_id=?) " +
                        "GROUP BY d.id,d.name " +
                        "ORDER BY d.name",

                        day, doctor, doctor
                    )
                );

                r.setAttribute(
                    "current",

                    rows(
                        c,

                        "SELECT d.name doctor_name,a.token " +
                        "FROM appointments a " +
                        "JOIN doctors d ON d.id=a.doctor_id " +
                        "WHERE a.visit_date=? " +
                        "AND a.status='IN_CONSULTATION' " +
                        "AND (?=0 OR a.doctor_id=?) " +
                        "ORDER BY d.name",

                        day, doctor, doctor
                    )
                );
            }

            // Doctor Management

            if (page.equals("doctors")) {

                r.setAttribute(
                    "blocked",

                    rows(
                        c,

                        "SELECT s.*,d.name doctor_name " +
                        "FROM doctor_slots s " +
                        "JOIN doctors d ON d.id=s.doctor_id " +
                        "WHERE s.visit_date=? " +
                        "AND s.available=0 " +
                        "ORDER BY d.name,s.slot_time",

                        day
                    )
                );
            }

            render(r, s, page);

        } catch (IllegalArgumentException e) {

            flash(r, e.getMessage(), true);

            redirect(r, s, "dashboard");

        } catch (SQLException e) {

            getServletContext().log(
                "Database read failed", e
            );

            s.sendError(
                503,
                "Database unavailable. Check server settings and schema."
            );
        }
    }

    // ==========================================
    // AVAILABLE APPOINTMENT SLOTS
    // ==========================================

    private List<Map<String, Object>> available(
            Connection c,
            Map<String, Object> d,
            LocalDate day) throws SQLException {

        int id = number(d.get("id"));

        var occupied = rows(
            c,

            "SELECT slot_time FROM appointments " +
            "WHERE doctor_id=? AND visit_date=? " +
            "AND status<>'CANCELLED' " +

            "UNION " +

            "SELECT slot_time FROM doctor_slots " +
            "WHERE doctor_id=? AND visit_date=? " +
            "AND available=0",

            id, day, id, day
        );

        Set<LocalTime> used = new HashSet<>();

        for (var row : occupied) {

            used.add(
                LocalTime.parse(
                    row.get("slot_time").toString()
                )
            );
        }

        int count = number(

            one(
                c,

                "SELECT COUNT(*) n FROM appointments " +
                "WHERE doctor_id=? AND visit_date=? " +
                "AND status<>'CANCELLED'",

                id, day
            ).get("n")
        );

        List<Map<String, Object>> list =
            new ArrayList<>();

        if (count >= number(d.get("daily_limit"))) {
            return list;
        }

        LocalTime start = LocalTime.parse(
            d.get("start_time").toString()
        );

        LocalTime end = LocalTime.parse(
            d.get("end_time").toString()
        );

        int interval = number(
            d.get("interval_minutes")
        );

        for (
            int minute = start.toSecondOfDay() / 60;

            minute + interval <= end.toSecondOfDay() / 60;

            minute += interval
        ) {

            LocalTime t = LocalTime.of(
                minute / 60, minute % 60
            );

            if (!used.contains(t)) {

                list.add(
                    Map.of("time", t.toString())
                );
            }
        }

        return list;
    }

    // ==========================================
    // POST REQUEST
    // ==========================================

    @Override
    protected void doPost(
            HttpServletRequest r,
            HttpServletResponse s)
            throws ServletException, IOException {

        r.setCharacterEncoding("UTF-8");

        headers(s);

        String action = p(r, "action");

        String back = "dashboard";

        if (!validCsrf(r)) {

            s.sendError(
                403,
                "Invalid form token. Refresh and retry."
            );

            return;
        }

        try (Connection c = open()) {

            // ==================================
            // SECURE LOGIN
            // ==================================

            if (action.equals("login")) {

                back = "login";

                if (!allowLogin()) {

                    s.setHeader("Retry-After", "60");

                    s.sendError(
                        429,
                        "Too many sign-in attempts. Try again in one minute."
                    );

                    return;
                }

                String username =
                    required(r, "username", 60);

                String password =
                    r.getParameter("password");

                if (password == null
                        || password.isEmpty()
                        || password.length() > 256) {

                    throw new IllegalArgumentException(
                        "Invalid username or password."
                    );
                }

                var u = one(
                    c,

                    "SELECT id,username,password_hash,role,active " +
                    "FROM users WHERE username=?",

                    username
                );

                if (u == null

                    || !Passwords.verify(
                        password,
                        u.get("password_hash").toString()
                    )

                    || !truth(u.get("active"))

                    || !Set.of("ADMIN", "RECEPTIONIST")
                        .contains(
                            String.valueOf(u.get("role"))
                        )
                ) {

                    throw new IllegalArgumentException(
                        "Invalid username or password."
                    );
                }

                // Session fixation protection

                r.changeSessionId();

                r.getSession().setAttribute(
                    "uid", u.get("id")
                );

                r.getSession().setAttribute(
                    "username", u.get("username")
                );

                r.getSession().setAttribute(
                    "role", u.get("role")
                );

                r.getSession().setAttribute(
                    "csrf", UUID.randomUUID().toString()
                );

                r.getSession().setMaxInactiveInterval(
                    1800
                );

                redirect(r, s, "dashboard");

                return;
            }

            // Verify logged-in user

            if (!authenticated(r, c)) {

                redirect(r, s, "login");

                return;
            }

            // Secure Logout

            if (action.equals("logout")) {

                r.getSession().invalidate();

                redirect(r, s, "login");

                return;
            }

            back = switch (action) {

                case "doctor", "block", "unblock"
                    -> "doctors";

                case "book" -> "booking";

                case "status" -> "queue";

                default -> "dashboard";
            };

            c.setTransactionIsolation(
                Connection.TRANSACTION_READ_COMMITTED
            );

            c.setAutoCommit(false);

            try {

                switch (action) {

                    // ==========================
                    // ADD OR UPDATE DOCTOR
                    // ==========================

                    case "doctor" -> {

                        requireAdmin(r);

                        int id = integer(
                            r, "id", 0, Integer.MAX_VALUE
                        );

                        String name =
                            required(r, "name", 100);

                        String spec =
                            required(r, "specialization", 100);

                        LocalTime start =
                            time(r, "start");

                        LocalTime end =
                            time(r, "end");

                        int interval =
                            integer(r, "interval", 5, 120);

                        int limit =
                            integer(r, "limit", 1, 200);

                        if (
                            end.toSecondOfDay()
                            - start.toSecondOfDay()
                            < interval * 60
                        ) {

                            throw new IllegalArgumentException(
                                "Consulting hours must fit at least one slot."
                            );
                        }

                        boolean active =
                            p(r, "active").equals("1");

                        if (id == 0) {

                            update(
                                c,

                                "INSERT INTO doctors " +
                                "(name,specialization,start_time,end_time," +
                                "interval_minutes,daily_limit,active) " +
                                "VALUES(?,?,?,?,?,?,?)",

                                name,
                                spec,
                                start,
                                end,
                                interval,
                                limit,
                                active
                            );

                        } else {

                            if (
                                one(
                                    c,

                                    "SELECT id FROM doctors " +
                                    "WITH (UPDLOCK,HOLDLOCK) " +
                                    "WHERE id=?",

                                    id
                                ) == null
                            ) {

                                throw new IllegalArgumentException(
                                    "Doctor not found."
                                );
                            }

                            var prior = one(
                                c,

                                "SELECT * FROM doctors WHERE id=?",

                                id
                            );

                            boolean scheduleChanged =

                                !LocalTime.parse(
                                    prior.get("start_time").toString()
                                ).equals(start)

                                || !LocalTime.parse(
                                    prior.get("end_time").toString()
                                ).equals(end)

                                || number(
                                    prior.get("interval_minutes")
                                ) != interval;

                            if (
                                scheduleChanged

                                && one(
                                    c,

                                    "SELECT TOP (1) id FROM appointments " +
                                    "WHERE doctor_id=? AND visit_date>=? " +
                                    "AND status<>'CANCELLED'",

                                    id,
                                    LocalDate.now(ZONE)

                                ) != null
                            ) {

                                throw new IllegalArgumentException(
                                    "Cannot change hours or interval while current/future non-cancelled bookings exist."
                                );
                            }

                            update(
                                c,

                                "UPDATE doctors SET " +
                                "name=?,specialization=?,start_time=?," +
                                "end_time=?,interval_minutes=?," +
                                "daily_limit=?,active=? WHERE id=?",

                                name,
                                spec,
                                start,
                                end,
                                interval,
                                limit,
                                active,
                                id
                            );
                        }

                        flash(
                            r,
                            "Doctor saved. Existing appointments are retained.",
                            false
                        );
                    }

                    // ==========================
                    // BLOCK OR UNBLOCK SLOT
                    // ==========================

                    case "block", "unblock" -> {

                        requireAdmin(r);

                        int id = integer(
                            r, "doctor", 1, Integer.MAX_VALUE
                        );

                        LocalDate day = date(r);

                        LocalTime slot = time(r, "slot");

                        if (
                            one(
                                c,

                                "SELECT id FROM doctors " +
                                "WITH (UPDLOCK,HOLDLOCK) " +
                                "WHERE id=?",

                                id
                            ) == null
                        ) {

                            throw new IllegalArgumentException(
                                "Doctor not found."
                            );
                        }

                        if (action.equals("block")) {

                            if (
                                one(
                                    c,

                                    "SELECT id FROM appointments " +
                                    "WHERE doctor_id=? AND visit_date=? " +
                                    "AND slot_time=? " +
                                    "AND status IN ('WAITING','IN_CONSULTATION')",

                                    id, day, slot

                                ) != null
                            ) {

                                throw new IllegalArgumentException(
                                    "Cancel the active appointment before blocking this slot."
                                );
                            }

                            int affected = update(
                                c,

                                "UPDATE doctor_slots SET available=0 " +
                                "WHERE doctor_id=? AND visit_date=? " +
                                "AND slot_time=?",

                                id, day, slot
                            );

                            if (affected == 0) {

                                update(
                                    c,

                                    "INSERT INTO doctor_slots " +
                                    "(doctor_id,visit_date,slot_time,available) " +
                                    "VALUES(?,?,?,0)",

                                    id, day, slot
                                );
                            }

                        } else {

                            update(
                                c,

                                "DELETE FROM doctor_slots " +
                                "WHERE doctor_id=? AND visit_date=? " +
                                "AND slot_time=?",

                                id, day, slot
                            );
                        }

                        flash(
                            r,
                            "Slot availability updated.",
                            false
                        );
                    }

                    // ==========================
                    // BOOK APPOINTMENT
                    // ==========================

                    case "book" -> {

                        int id = integer(
                            r, "doctor", 1, Integer.MAX_VALUE
                        );

                        LocalDate day = date(r);

                        LocalTime slot = time(r, "slot");

                        String name =
                            required(r, "patient", 100);

                        String phone =
                            required(r, "phone", 20);

                        if (
                            !phone.matches(
                                "[+0-9][0-9 ()-]{6,19}"
                            )

                            || phone.replaceAll(
                                "[^0-9]", ""
                            ).length() < 7
                        ) {

                            throw new IllegalArgumentException(
                                "Enter a valid phone number."
                            );
                        }

                        if (day.isBefore(LocalDate.now(ZONE))) {

                            throw new IllegalArgumentException(
                                "Cannot book a past date."
                            );
                        }

                        // SQL Server transaction locking

                        var d = one(
                            c,

                            "SELECT * FROM doctors " +
                            "WITH (UPDLOCK,HOLDLOCK) " +
                            "WHERE id=?",

                            id
                        );

                        if (
                            d == null
                            || !truth(d.get("active"))
                        ) {

                            throw new IllegalArgumentException(
                                "Doctor unavailable."
                            );
                        }

                        if (
                            available(c, d, day)
                                .stream()
                                .noneMatch(
                                    x -> x.get("time")
                                        .equals(slot.toString())
                                )
                        ) {

                            throw new IllegalArgumentException(
                                "Slot unavailable or daily limit reached. Select another slot."
                            );
                        }

                        int token = number(

                            one(
                                c,

                                "SELECT COALESCE(MAX(token),0)+1 n " +
                                "FROM appointments " +
                                "WHERE doctor_id=? AND visit_date=?",

                                id, day

                            ).get("n")
                        );

                        update(
                            c,

                            "INSERT INTO appointments " +
                            "(doctor_id,visit_date,slot_time," +
                            "token,patient_name,phone) " +
                            "VALUES(?,?,?,?,?,?)",

                            id,
                            day,
                            slot,
                            token,
                            name,
                            phone
                        );

                        flash(
                            r,

                            "Booking confirmed: Token #" +
                            token + " | " +
                            name + " | " +
                            d.get("name") + " | " +
                            day + " " + slot,

                            false
                        );

                        back =
                            "queue&date=" + day +
                            "&doctor=" + id;
                    }

                    // ==========================
                    // UPDATE APPOINTMENT STATUS
                    // ==========================

                    case "status" -> {

                        int id = integer(
                            r, "id", 1, Integer.MAX_VALUE
                        );

                        String to = p(r, "to");

                        if (!STATUSES.contains(to)) {

                            throw new IllegalArgumentException(
                                "Invalid status."
                            );
                        }

                        var a = one(
                            c,

                            "SELECT doctor_id FROM appointments " +
                            "WHERE id=?",

                            id
                        );

                        if (a == null) {

                            throw new IllegalArgumentException(
                                "Appointment not found."
                            );
                        }

                        one(
                            c,

                            "SELECT id FROM doctors " +
                            "WITH (UPDLOCK,HOLDLOCK) " +
                            "WHERE id=?",

                            a.get("doctor_id")
                        );

                        a = one(
                            c,

                            "SELECT * FROM appointments " +
                            "WITH (UPDLOCK,HOLDLOCK) " +
                            "WHERE id=?",

                            id
                        );

                        String from =
                            a.get("status").toString();

                        boolean valid =

                            (
                                from.equals("WAITING")

                                && Set.of(
                                    "IN_CONSULTATION",
                                    "COMPLETED",
                                    "CANCELLED"
                                ).contains(to)
                            )

                            ||

                            (
                                from.equals("IN_CONSULTATION")

                                && Set.of(
                                    "COMPLETED",
                                    "CANCELLED"
                                ).contains(to)
                            );

                        if (!valid) {

                            throw new IllegalArgumentException(
                                "That status change is not allowed."
                            );
                        }

                        if (
                            to.equals("IN_CONSULTATION")

                            && one(
                                c,

                                "SELECT id FROM appointments " +
                                "WHERE doctor_id=? AND visit_date=? " +
                                "AND status='IN_CONSULTATION'",

                                a.get("doctor_id"),
                                a.get("visit_date")

                            ) != null
                        ) {

                            throw new IllegalArgumentException(
                                "Finish the current consultation first."
                            );
                        }

                        update(
                            c,

                            "UPDATE appointments SET status=? " +
                            "WHERE id=?",

                            to, id
                        );

                        flash(
                            r,

                            "Token #" +
                            a.get("token") +
                            " updated to " + to + ".",

                            false
                        );

                        back =
                            "queue&date=" +
                            a.get("visit_date") +
                            "&doctor=" +
                            a.get("doctor_id");
                    }

                    default -> {

                        throw new IllegalArgumentException(
                            "Unknown action."
                        );
                    }
                }

                c.commit();

            } catch (Exception e) {

                c.rollback();

                throw e;
            }

            redirect(r, s, back);

        } catch (IllegalArgumentException e) {

            flash(r, e.getMessage(), true);

            redirect(r, s, back);

        } catch (SQLException e) {

            getServletContext().log(
                "Database write failed", e
            );

            flash(
                r,

                e.getSQLState() != null
                    && e.getSQLState().startsWith("23")

                ? "Booking conflict or duplicate record. Refresh and retry."

                : "Database operation failed. Check connection settings.",

                true
            );

            redirect(r, s, back);
        }
    }
}
