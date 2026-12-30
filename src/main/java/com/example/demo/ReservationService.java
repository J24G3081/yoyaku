package com.example.demo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    public static final int DEFAULT_CAPACITY = 10;
    public static final int MAX_RESERVATIONS_PER_MONTH = 4;

    private final YoyakuDao dao;

    public ReservationService(YoyakuDao dao) {
        this.dao = dao;
    }

    public List<Teacher> getAllTeachers() {
        return dao.findAllTeachers();
    }

    public List<Member> getMembersByMonth(YearMonth month) {
        return dao.findMembersByMonth(month);
    }

    public List<LessonSlot> getSlotsByMonth(YearMonth month) {
        return dao.findSlotsBetween(month.atDay(1), month.atEndOfMonth());
    }

    public List<Reservation> getActiveReservationsByMonth(YearMonth month) {
        return dao.findActiveReservationsByMonth(month);
    }

    @Transactional
    public long registerMember(String name, long teacherId, YearMonth targetMonth) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("会員名を入力してください。");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 100) {
            throw new BusinessRuleException("会員名は100文字以内で入力してください。");
        }
        if (targetMonth == null) {
            throw new BusinessRuleException("登録月を指定してください。");
        }
        dao.findTeacherById(teacherId)
                .orElseThrow(() -> new BusinessRuleException("指定された担当先生が存在しません。"));
        return dao.insertMember(trimmed, teacherId, targetMonth);
    }

    @Transactional
    public void changeMemberTeacher(long memberId, long newTeacherId) {
        throw new BusinessRuleException("登録後の担当先生の変更はできません。");
    }

    @Transactional
    public long createLessonSlot(LocalDate date, LocalTime start, LocalTime end, long teacherId) {
        if (date == null || start == null || end == null) {
            throw new BusinessRuleException("日付・開始時間・終了時間を入力してください。");
        }
        if (!end.isAfter(start)) {
            throw new BusinessRuleException("終了時間は開始時間より後に設定してください。");
        }
        if (date.getDayOfWeek() == DayOfWeek.MONDAY) {
            throw new BusinessRuleException("月曜日はレッスンのない日です。");
        }
        Teacher teacher = dao.findTeacherById(teacherId)
                .orElseThrow(() -> new BusinessRuleException("指定された先生が存在しません。"));
        if (!teacher.teachesOn(date.getDayOfWeek())) {
            throw new BusinessRuleException(teacher.name() + "の担当曜日ではありません。");
        }
        return dao.insertLessonSlot(date, start, end, teacherId, DEFAULT_CAPACITY);
    }

    @Transactional
    public void setSlotCancelled(long slotId, boolean cancelled) {
        int updated = dao.updateSlotCancelled(slotId, cancelled);
        if (updated == 0) {
            throw new BusinessRuleException("対象のレッスン枠が存在しません。");
        }
    }

    @Transactional
    public long reserve(long memberId, long slotId) {
        Member member = dao.findMemberByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessRuleException("会員が見つかりません。"));
        LessonSlot slot = dao.findSlotByIdForUpdate(slotId)
                .orElseThrow(() -> new BusinessRuleException("レッスン枠が見つかりません。"));

        if (slot.lessonDate().getDayOfWeek() == DayOfWeek.MONDAY) {
            throw new BusinessRuleException("月曜日はレッスンがないため予約できません。");
        }
        if (slot.cancelled()) {
            throw new BusinessRuleException("休講枠のため予約できません。");
        }
        if (slot.teacherId() != member.teacherId()) {
            throw new BusinessRuleException("担当以外の先生のレッスン枠は予約できません。");
        }
        YearMonth slotMonth = YearMonth.from(slot.lessonDate());
        if (!slotMonth.equals(member.targetMonth())) {
            throw new BusinessRuleException("翌月・別月への持ち越し予約はできません。");
        }
        if (dao.existsActiveReservation(memberId, slotId)) {
            throw new BusinessRuleException("既にこのレッスン枠を予約済みです。");
        }
        int monthlyCount = dao.countActiveReservationsByMemberAndMonth(memberId, member.targetMonth());
        if (monthlyCount >= MAX_RESERVATIONS_PER_MONTH) {
            throw new BusinessRuleException("月4回の予約上限に達しています。");
        }
        int slotCount = dao.countActiveReservationsBySlot(slotId);
        if (slotCount >= slot.capacity()) {
            throw new BusinessRuleException("満席のため予約できません。");
        }

        return dao.insertReservation(memberId, slotId);
    }

    @Transactional
    public void cancel(long reservationId) {
        Reservation reservation = dao.findReservationByIdForUpdate(reservationId)
                .orElseThrow(() -> new BusinessRuleException("予約が見つかりません。"));
        if (!"RESERVED".equals(reservation.status())) {
            throw new BusinessRuleException("この予約は既にキャンセル済みです。");
        }
        dao.cancelReservationById(reservationId);
    }

    @Transactional
    public void cancelByMemberAndSlot(long memberId, long slotId) {
        dao.findMemberByIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessRuleException("会員が見つかりません。"));
        dao.findSlotByIdForUpdate(slotId)
                .orElseThrow(() -> new BusinessRuleException("レッスン枠が見つかりません。"));
        int updated = dao.cancelActiveReservationByMemberAndSlot(memberId, slotId);
        if (updated == 0) {
            throw new BusinessRuleException("キャンセル対象の予約が見つかりません。");
        }
    }

    @Transactional
    public long reschedule(long reservationId, long newSlotId) {
        Reservation oldRes = dao.findReservationByIdForUpdate(reservationId)
                .orElseThrow(() -> new BusinessRuleException("振替元の予約が見つかりません。"));
        if (!"RESERVED".equals(oldRes.status())) {
            throw new BusinessRuleException("キャンセル済みの予約は振り替えできません。");
        }
        Member member = dao.findMemberByIdForUpdate(oldRes.memberId())
                .orElseThrow(() -> new BusinessRuleException("会員が見つかりません。"));
        LessonSlot newSlot = dao.findSlotByIdForUpdate(newSlotId)
                .orElseThrow(() -> new BusinessRuleException("振替先のレッスン枠が見つかりません。"));

        if (!YearMonth.from(newSlot.lessonDate()).equals(member.targetMonth())) {
            throw new BusinessRuleException("同じ月の中でのみ振り替え可能です（翌月持ち越し不可）。");
        }
        dao.cancelReservationById(reservationId);
        return reserve(member.id(), newSlotId);
    }
}