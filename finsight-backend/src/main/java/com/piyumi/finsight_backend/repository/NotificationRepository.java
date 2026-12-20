package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByUserEmailOrderByCreatedAtDescIdDesc(String email);

    long countByUserEmailAndReadFalse(String email);

    /** Returns 0 when this user was already told. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into notifications (user_id, type, dedupe_key, title, body, link, created_at)
            values (:userId, :type, :key, :title, :body, :link, :now)
            on conflict (user_id, dedupe_key) do nothing
            """)
    int insertIfNew(Long userId, String type, String key, String title, String body, String link, Instant now);

    @Modifying
    @Query("""
            update Notification n set n.read = true
            where n.read = false and n.user.id = (select u.id from User u where u.email = :email)
            """)
    void markAllRead(String email);

    @Modifying
    @Query("delete from Notification n where n.createdAt < :before")
    void deleteOlderThan(Instant before);
}
