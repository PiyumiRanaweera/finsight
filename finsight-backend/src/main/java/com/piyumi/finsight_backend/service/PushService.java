package com.piyumi.finsight_backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.piyumi.finsight_backend.dto.PushSubscriptionRequest;
import com.piyumi.finsight_backend.entity.PushSubscription;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.PushSubscriptionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

/** Notifications on the phone or computer itself, shown even while the app is closed. */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final int MAX_DEVICES = 10;

    private final PushSubscriptionRepository subscriptions;
    private final UserRepository userRepository;
    private final PushClient pushClient;
    private final JdbcClient jdbc;
    private final ObjectMapper objectMapper;
    private final String contact;

    private volatile Keys keys;

    private record Keys(String publicKey, PrivateKey privateKey) {}

    public PushService(PushSubscriptionRepository subscriptions, UserRepository userRepository, PushClient pushClient,
                       JdbcClient jdbc, ObjectMapper objectMapper, @Value("${app.push.contact}") String contact) {
        this.subscriptions = subscriptions;
        this.userRepository = userRepository;
        this.pushClient = pushClient;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.contact = contact;
    }

    public String publicKey() {
        return keys().publicKey();
    }

    @Transactional
    public void subscribe(String email, PushSubscriptionRequest request) {
        if (!PushClient.isPushService(request.endpoint()) || !validKeys(request.keys())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This browser's notifications aren't supported");
        }
        User user = userRepository.findByEmail(email).orElseThrow();
        subscriptions.upsert(user.getId(), request.endpoint(), request.keys().p256dh(), request.keys().auth(), Instant.now());
        List<PushSubscription> all = subscriptions.findByUserIdOrderByIdDesc(user.getId());
        if (all.size() > MAX_DEVICES) subscriptions.deleteAll(all.subList(MAX_DEVICES, all.size()));
    }

    @Transactional
    public void unsubscribe(String email, String endpoint) {
        subscriptions.deleteOwn(userRepository.findByEmail(email).orElseThrow().getId(), endpoint);
    }

    /** Sends to each of the user's devices. Failures are logged, because the message is also kept in the app. */
    public void send(Long userId, String title, String body, String link) {
        List<PushSubscription> devices = subscriptions.findByUserIdOrderByIdDesc(userId);
        if (devices.isEmpty()) return;
        byte[] message = json(Map.of("title", title, "body", body, "link", link));
        for (PushSubscription device : devices) {
            try {
                deliver(device, message);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Push message failed: {}", e.toString());
            }
        }
    }

    private void deliver(PushSubscription device, byte[] message)
            throws GeneralSecurityException, IOException, InterruptedException {
        byte[] encrypted = WebPush.encrypt(message, decode(device.getP256dh()), decode(device.getAuth()));
        int status = pushClient.send(device.getEndpoint(), authorization(device.getEndpoint()), encrypted);
        if (status == 404 || status == 410) {
            subscriptions.deleteByEndpoint(device.getEndpoint()); // turned off, or the app was removed
        } else if (status >= 300) {
            log.warn("Push service {} answered {}", URI.create(device.getEndpoint()).getHost(), status);
        }
    }

    /** Proves to the push service that the message comes from the server the browser subscribed to (RFC 8292). */
    private String authorization(String endpoint) {
        Keys current = keys();
        String token = Jwts.builder()
                .audience().single("https://" + URI.create(endpoint).getHost())
                .expiration(Date.from(Instant.now().plus(Duration.ofHours(12))))
                .subject(contact)
                .signWith(current.privateKey(), Jwts.SIG.ES256)
                .compact();
        return "vapid t=" + token + ", k=" + current.publicKey();
    }

    /** Kept in the database, so there is nothing to set up. New keys would disconnect every device. */
    private synchronized Keys keys() {
        if (keys != null) return keys;
        try {
            KeyPair fresh = WebPush.newKeyPair();
            jdbc.sql("insert into push_keys (id, public_key, private_key) values (1, ?, ?) on conflict (id) do nothing")
                    .params(Base64.getUrlEncoder().withoutPadding().encodeToString(WebPush.encode((ECPublicKey) fresh.getPublic())),
                            Base64.getEncoder().encodeToString(fresh.getPrivate().getEncoded()))
                    .update();
            // Reads back whichever pair is stored, usually an older one
            var row = jdbc.sql("select public_key, private_key from push_keys where id = 1").query().singleRow();
            PrivateKey privateKey = KeyFactory.getInstance("EC").generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode((String) row.get("private_key"))));
            keys = new Keys((String) row.get("public_key"), privateKey);
            return keys;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not load the push keys", e);
        }
    }

    private static boolean validKeys(PushSubscriptionRequest.Keys keys) {
        try {
            WebPush.decode(decode(keys.p256dh()));
            return decode(keys.auth()).length == 16;
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] decode(String base64) {
        return Base64.getUrlDecoder().decode(base64);
    }

    private byte[] json(Map<String, String> message) {
        try {
            return objectMapper.writeValueAsBytes(message);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
