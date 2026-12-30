package com.example.demo;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class YoyakuDao {

    private final JdbcTemplate jdbc;

    public YoyakuDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ===== 先生 =====
    public List<Teacher> findAllTeachers() {
        return jdbc.query(
                "SELECT id, code, name, day_of_week_1, day_of_week_2 FROM teachers ORDER BY code",
                (rs, rowNum) -> new Teacher(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        DayOfWeek.valueOf(rs.getString("day_of_week_1")),
                        DayOfWeek.valueOf(rs.getString("day_of_week_2"))
                )
        );
    }

    public Optional<Teacher> findTeacherById(long teacherId) {
        List<Teacher> list = jdbc.query(
                "SELECT id, code, name, day_of_week_1, day_of_week_2 FROM teachers WHERE id = ?",
                (rs, rowNum) -> new Teacher(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        DayOfWeek.valueOf(rs.getString("day_of_week_1")),
                        DayOfWeek.valueOf(rs.getString("day_of_week_2"))
                ),
                teacherId
        );
        return list.stream().findFirst();
    }

    // ===== 会員 =====
    public long insertMember(String name, long teacherId, YearMonth targetMonth) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO members (name, teacher_id, target_month) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, name);
            ps.setLong(2, teacherId);
            ps.setString(3, targetMonth.toString());
            return ps;
        }, keyHolder);
        return ((Number) keyHolder.getKeys().get("ID")).longValue();
    }

    public Optional<Member> findMemberByIdForUpdate(long memberId) {
        List<Member> list = jdbc.query(
                "SELECT id, name, teacher_id, target_month FROM members WHERE id = ? FOR UPDATE",
                (rs, rowNum) -> new Member(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getLong("teacher_id"),
                        YearMonth.parse(rs.getString("target_month"))
                ),
                memberId
        );
        return list.stream().findFirst();
    }

    public List<Member> findMembersByMonth(YearMonth targetMonth) {
        return jdbc.query(
                "SELECT id, name, teacher_id, target_month FROM members WHERE target_month = ? ORDER BY id",
                (rs, rowNum) -> new Member(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getLong("teacher_id"),
                        YearMonth.parse(rs.getString("target_month"))
                ),
                targetMonth.toString()
        );
    }

    // ===== レッスン枠 =====
    public long insertLessonSlot(LocalDate date, LocalTime start, LocalTime end, long teacherId, int capacity) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO lesson_slots (lesson_date, start_time, end_time, teacher_id, capacity, is_cancelled) VALUES (?, ?, ?, ?, ?, FALSE)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setDate(1, Date.valueOf(date));
            ps.setTime(2, Time.valueOf(start));
            ps.setTime(3, Time.valueOf(end));
            ps.setLong(4, teacherId);
            ps.setInt(5, capacity);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public Optional<LessonSlot> findSlotByIdForUpdate(long slotId) {
        List<LessonSlot> list = jdbc.query(
                "SELECT id, lesson_date, start_time, end_time, teacher_id, capacity, is_cancelled FROM lesson_slots WHERE id = ? FOR UPDATE",
                (rs, rowNum) -> new LessonSlot(
                        rs.getLong("id"),
                        rs.getDate("lesson_date").toLocalDate(),
                        rs.getTime("start_time").toLocalTime(),
                        rs.getTime("end_time").toLocalTime(),
                        rs.getLong("teacher_id"),
                        rs.getInt("capacity"),
                        rs.getBoolean("is_cancelled")
                ),
                slotId
        );
        return list.stream().findFirst();
    }

    public List<LessonSlot> findSlotsBetween(LocalDate from, LocalDate to) {
        return jdbc.query(
                "SELECT id, lesson_date, start_time, end_time, teacher_id, capacity, is_cancelled " +
                        "FROM lesson_slots WHERE lesson_date BETWEEN ? AND ? ORDER BY lesson_date, start_time, id",
                (rs, rowNum) -> new LessonSlot(
                        rs.getLong("id"),
                        rs.getDate("lesson_date").toLocalDate(),
                        rs.getTime("start_time").toLocalTime(),
                        rs.getTime("end_time").toLocalTime(),
                        rs.getLong("teacher_id"),
                        rs.getInt("capacity"),
                        rs.getBoolean("is_cancelled")
                ),
                Date.valueOf(from),
                Date.valueOf(to)
        );
    }

    public int updateSlotCancelled(long slotId, boolean cancelled) {
        return jdbc.update("UPDATE lesson_slots SET is_cancelled = ? WHERE id = ?", cancelled, slotId);
    }

    // ===== 予約履歴 =====
    public int countActiveReservationsBySlot(long slotId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lesson_reservations WHERE slot_id = ? AND status = 'RESERVED'",
                Integer.class,
                slotId
        );
        return count == null ? 0 : count;
    }

    public int countActiveReservationsByMemberAndMonth(long memberId, YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lesson_reservations r " +
                        "JOIN lesson_slots s ON r.slot_id = s.id " +
                        "WHERE r.member_id = ? AND r.status = 'RESERVED' AND s.lesson_date BETWEEN ? AND ?",
                Integer.class,
                memberId,
                Date.valueOf(start),
                Date.valueOf(end)
        );
        return count == null ? 0 : count;
    }

    public boolean existsActiveReservation(long memberId, long slotId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lesson_reservations WHERE member_id = ? AND slot_id = ? AND status = 'RESERVED'",
                Integer.class,
                memberId,
                slotId
        );
        return count != null && count > 0;
    }

    public long insertReservation(long memberId, long slotId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO lesson_reservations (member_id, slot_id, status, reserved_at) VALUES (?, ?, 'RESERVED', ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, memberId);
            ps.setLong(2, slotId);
            ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public int cancelReservationById(long reservationId) {
        return jdbc.update(
                "UPDATE lesson_reservations SET status = 'CANCELLED', cancelled_at = ? WHERE id = ? AND status = 'RESERVED'",
                Timestamp.valueOf(LocalDateTime.now()),
                reservationId
        );
    }

    public int cancelActiveReservationByMemberAndSlot(long memberId, long slotId) {
        return jdbc.update(
                "UPDATE lesson_reservations SET status = 'CANCELLED', cancelled_at = ? " +
                        "WHERE member_id = ? AND slot_id = ? AND status = 'RESERVED'",
                Timestamp.valueOf(LocalDateTime.now()),
                memberId,
                slotId
        );
    }

    public Optional<Reservation> findReservationByIdForUpdate(long reservationId) {
        List<Reservation> list = jdbc.query(
                "SELECT id, member_id, slot_id, status, reserved_at, cancelled_at FROM lesson_reservations WHERE id = ? FOR UPDATE",
                (rs, rowNum) -> {
                    Timestamp cancelledTs = rs.getTimestamp("cancelled_at");
                    return new Reservation(
                            rs.getLong("id"),
                            rs.getLong("member_id"),
                            rs.getLong("slot_id"),
                            rs.getString("status"),
                            rs.getTimestamp("reserved_at").toLocalDateTime(),
                            cancelledTs == null ? null : cancelledTs.toLocalDateTime()
                    );
                },
                reservationId
        );
        return list.stream().findFirst();
    }

    public List<Reservation> findActiveReservationsByMonth(YearMonth month) {
        return jdbc.query(
                "SELECT r.id, r.member_id, r.slot_id, r.status, r.reserved_at, r.cancelled_at " +
                        "FROM lesson_reservations r JOIN lesson_slots s ON r.slot_id = s.id " +
                        "WHERE r.status = 'RESERVED' AND s.lesson_date BETWEEN ? AND ?",
                (rs, rowNum) -> new Reservation(
                        rs.getLong("id"),
                        rs.getLong("member_id"),
                        rs.getLong("slot_id"),
                        rs.getString("status"),
                        rs.getTimestamp("reserved_at").toLocalDateTime(),
                        null
                ),
                Date.valueOf(month.atDay(1)),
                Date.valueOf(month.atEndOfMonth())
        );
    }
}