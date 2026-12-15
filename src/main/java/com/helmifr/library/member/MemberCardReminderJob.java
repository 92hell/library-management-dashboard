package com.helmifr.library.member;

import com.helmifr.library.notification.NotificationService;
import com.helmifr.library.notification.NotificationType;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Daily job that reminds members whose library card expires soon (30 days by default). Each expiry
 * date is reminded once (recorded on the member), so re-running is harmless, and a renewal - which
 * moves the date - brings a new reminder before the new date. Members without an online account
 * are skipped by the notifications; the desk sees their expiry date on the member page.
 */
@Component
@RequiredArgsConstructor
public class MemberCardReminderJob {

    static final String PROFILE_LINK = "/profile";
    private static final Logger log = LoggerFactory.getLogger(MemberCardReminderJob.class);

    private final MemberRepository members;
    private final NotificationService notifications;
    private final MemberCardPolicy policy;
    private final Clock clock;
    private final TransactionTemplate transactions;

    @Scheduled(cron = "${library.members.reminder-cron}")
    public void run() {
        LocalDate today = LocalDate.now(clock);
        // Called on this bean directly, so @Transactional on remind() would not apply and the
        // "reminded" mark would never be saved: use an explicit transaction.
        transactions.executeWithoutResult(status -> remind(today));
    }

    /** Sends the reminders due on {@code today}; returns how many members were reminded. */
    @Transactional
    public int remind(LocalDate today) {
        if (policy.cardReminderDays() <= 0) {
            return 0;
        }
        List<Member> expiring = members.findCardsExpiringUnreminded(today, today.plusDays(policy.cardReminderDays()));
        int reminded = 0;
        for (Member member : expiring) {
            // A targeted update, not a save of the member read above: see markCardReminderSent.
            if (members.markCardReminderSent(member.getId(), member.getCardExpiresOn()) == 1) {
                notifications.notifyMember(member.getId(), NotificationType.CARD_EXPIRING, PROFILE_LINK,
                        "Your library card {0} expires on {1}. Renew it at the desk to keep borrowing.",
                        member.getLibraryCardId(), member.getCardExpiresOn());
                reminded++;
            }
        }
        if (reminded > 0) {
            log.info("Library card reminders for {}: {}", today, reminded);
        }
        return reminded;
    }
}
