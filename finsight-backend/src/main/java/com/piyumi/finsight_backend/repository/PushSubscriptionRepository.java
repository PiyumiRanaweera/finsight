package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    List<PushSubscription> findByUserIdOrderByIdDesc(Long userId);

    /** A browser belongs to whoever signed in on it last. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into push_subscriptions (user_id, endpoint, p256dh, auth, created_at)
            values (:userId, :endpoint, :p256dh, :auth, :now)
            on conflict (endpoint) do update
            set user_id = excluded.user_id, p256dh = excluded.p256dh, auth = excluded.auth
            """)
    void upsert(Long userId, String endpoint, String p256dh, String auth, Instant now);

    @Modifying
    @Transactional
    @Query("delete from PushSubscription s where s.endpoint = :endpoint")
    void deleteByEndpoint(String endpoint);

    @Modifying
    @Query("delete from PushSubscription s where s.endpoint = :endpoint and s.user.id = :userId")
    void deleteOwn(Long userId, String endpoint);

    @Modifying
    @Query("delete from PushSubscription s where s.user.id = :userId")
    void deleteAllForUser(Long userId);
}
