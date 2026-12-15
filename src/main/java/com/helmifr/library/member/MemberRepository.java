package com.helmifr.library.member;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByIdAndDeletedFalse(Long id);

    /**
     * Locks the member row. Taken before any book lock by everything that adds loans for a member
     * or moves them (merging), so a loan cannot land on a record that is being merged away.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Member m WHERE m.id = :id AND m.deleted = false")
    Optional<Member> findForUpdate(@Param("id") Long id);

    Optional<Member> findByLibraryCardIdIgnoreCaseAndDeletedFalse(String libraryCardId);

    boolean existsByLibraryCardId(String libraryCardId);

    /** Cards without an online account whose email matches, or whose phone contains the given digits. */
    @Query("""
            SELECT m FROM Member m
            WHERE m.deleted = false
              AND NOT EXISTS (SELECT 1 FROM UserAccount u WHERE u.member = m)
              AND (LOWER(m.email) = LOWER(:email) OR m.phone LIKE CONCAT('%', :phoneDigits, '%'))""")
    List<Member> findUnlinkedByEmailOrPhoneContaining(@Param("email") String email, @Param("phoneDigits") String phoneDigits);

    long countByDeletedFalse();

    /** Cards in use that expire between the two dates and have not been reminded of that date. */
    @Query("""
            SELECT m FROM Member m
            WHERE m.deleted = false AND m.active = true
              AND m.cardExpiresOn BETWEEN :from AND :until
              AND (m.cardReminderSentFor IS NULL OR m.cardReminderSentFor <> m.cardExpiresOn)
            ORDER BY m.id""")
    List<Member> findCardsExpiringUnreminded(@Param("from") LocalDate from, @Param("until") LocalDate until);

    /**
     * Records that the member was reminded about this expiry date, only while the card still expires
     * on it. A targeted update, so a card renewed or details changed meanwhile at the desk are never
     * overwritten; returns 1 when marked (send the reminder), 0 when not.
     */
    @Modifying
    @Query("""
            UPDATE Member m SET m.cardReminderSentFor = :expiry
            WHERE m.id = :id AND m.cardExpiresOn = :expiry
              AND (m.cardReminderSentFor IS NULL OR m.cardReminderSentFor <> :expiry)""")
    int markCardReminderSent(@Param("id") Long id, @Param("expiry") LocalDate expiry);

    List<Member> findAllByDeletedFalseAndActiveTrueOrderByNameAsc();

    /** @param pattern from {@link com.helmifr.library.common.SearchPatterns}, or null for all */
    @Query("""
            SELECT m FROM Member m
            WHERE m.deleted = false
              AND (:pattern IS NULL
                   OR LOWER(m.name) LIKE :pattern ESCAPE '!'
                   OR LOWER(m.email) LIKE :pattern ESCAPE '!'
                   OR LOWER(m.phone) LIKE :pattern ESCAPE '!'
                   OR LOWER(m.libraryCardId) LIKE :pattern ESCAPE '!'
                   OR EXISTS (SELECT 1 FROM RetiredCard c
                              WHERE c.memberId = m.id AND LOWER(c.libraryCardId) LIKE :pattern ESCAPE '!'))
            ORDER BY m.createdAt DESC, m.id DESC""")
    Page<Member> search(@Param("pattern") String pattern, Pageable pageable);
}
