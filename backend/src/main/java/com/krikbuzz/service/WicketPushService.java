
package com.krikbuzz.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.Dtos.BallDto;
import com.krikbuzz.exception.ApiException;
import nl.martijndwars.webpush.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.HttpClients;
import jakarta.annotation.PreDestroy;

@Service
public class WicketPushService {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final String publicKey, privateKey, subject;

    private final ExecutorService executor = new ThreadPoolExecutor(
        2, 2, 0, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(64),
        new ThreadPoolExecutor.AbortPolicy());

    public WicketPushService(JdbcTemplate db, ObjectMapper mapper,
        @Value("${VAPID_PUBLIC_KEY:}") String publicKey,
        @Value("${VAPID_PRIVATE_KEY:}") String privateKey,
        @Value("${VAPID_SUBJECT:mailto:admin@krikbuzz.com}") String subject) {
        this.db = db;
        this.mapper = mapper;
        this.publicKey = publicKey;
        this.privateKey = privateKey;
        this.subject = subject;
        if (Security.getProvider("BC") == null)
            Security.addProvider(new BouncyCastleProvider());
    }

    public boolean configured() {
        return !publicKey.isBlank() && !privateKey.isBlank();
    }

    public String publicKey() {
        return publicKey;
    }

    public static boolean validEndpoint(String endpoint) {
        try {
            if (endpoint == null || endpoint.length() > 2048) return false;
            URI u = URI.create(endpoint);
            String host = u.getHost();
            if (host == null || !"https".equalsIgnoreCase(u.getScheme())
                || u.getUserInfo() != null || u.getFragment() != null
                || (u.getPort() != -1 && u.getPort() != 443)) return false;
            host = host.toLowerCase(Locale.ROOT);
            return host.equals("fcm.googleapis.com")
                || host.equals("updates.push.services.mozilla.com")
                || host.endsWith(".push.apple.com")
                || host.endsWith(".notify.windows.com");
        } catch (Exception e) { return false; }
    }

    private String hash(String endpoint) {
        try {
            return HexFormat.of().formatHex(MessageDigest
                .getInstance("SHA-256").digest(endpoint.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    public void subscribe(long userId, String endpoint, String key, String auth) {
        if (!configured()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Push unavailable");
        try {
            if (!validEndpoint(endpoint) || key.length() > 128 || auth.length() > 64
                || Base64.getUrlDecoder().decode(key).length != 65
                || Base64.getUrlDecoder().decode(auth).length != 16)
                throw new IllegalArgumentException();
            new Notification(endpoint, key, auth, new byte[0]);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid push subscription");
        }
        String h = hash(endpoint);
        try {
            db.update("INSERT INTO push_subscriptions VALUES (?,?,?,?,?)",
                h, userId, endpoint, key, auth);
        } catch (DuplicateKeyException e) {
            Long owner = db.queryForObject(
                "SELECT user_id FROM push_subscriptions WHERE endpoint_hash=?", Long.class, h);
            if (!Objects.equals(owner, userId))
                throw new ApiException(HttpStatus.CONFLICT, "Browser already registered");
            db.update("UPDATE push_subscriptions SET p256dh=?, auth_key=? WHERE endpoint_hash=?",
                key, auth, h);
        }
    }

    public void unsubscribe(long userId, String endpoint) {
        if (endpoint != null)
            db.update("DELETE FROM push_subscriptions WHERE endpoint_hash=? AND user_id=?",
                hash(endpoint), userId);
    }

    public void notifyWicket(BallDto ball) {
        if (!configured() || !ball.wicket()) return;
        try { executor.execute(() -> deliver(ball)); }
        catch (RejectedExecutionException e) {
            System.err.println("Push queue full");
        }
    }

    private void deliver(BallDto b) {
        try {
            PushService sender = new PushService(publicKey, privateKey, subject);
            byte[] payload = mapper.writeValueAsBytes(Map.of(
                "title", "WICKET! KrikBuzz Live",
                "body", Objects.toString(b.dismissed(), b.striker()) + " is out! "
                    + b.totalRuns() + "/" + b.wickets(),
                "tag", "wicket-" + b.matchId() + "-" + b.seq()
            ));
            try (var client = HttpClients.custom()
                .disableRedirectHandling().disableAutomaticRetries()
                .setDefaultRequestConfig(RequestConfig.custom()
                    .setConnectTimeout(5000).setSocketTimeout(5000)
                    .setConnectionRequestTimeout(5000).build()).build()) {

                for (var row : db.queryForList("SELECT * FROM push_subscriptions")) {
                    String h = (String) row.get("endpoint_hash");
                    String endpoint = (String) row.get("endpoint");
                    if (!validEndpoint(endpoint)) continue;
                    try {
                        db.update("INSERT INTO push_deliveries(endpoint_hash,match_id,seq,status) VALUES (?,?,?,?)",
                            h, b.matchId(), b.seq(), "PENDING");
                    } catch (DuplicateKeyException e) { continue; }
                    String status = "FAILED";
                    try {
                        var notification = new Notification(endpoint,
                            (String) row.get("p256dh"),
                            (String) row.get("auth_key"), payload, 60);
                        try (var response = client.execute(
                            sender.preparePost(notification, Encoding.AES128GCM))) {
                            int code = response.getStatusLine().getStatusCode();
                            status = code >= 200 && code < 300 ? "ACCEPTED" : "HTTP_" + code;
                            if (code == 404 || code == 410)
                                db.update("DELETE FROM push_subscriptions WHERE endpoint_hash=?", h);
                        }
                    } catch (Exception e) {
                        System.err.println("Push send failed: " + e.getClass().getSimpleName());
                    }
                    db.update("UPDATE push_deliveries SET status=? WHERE endpoint_hash=? AND match_id=? AND seq=?",
                        status, h, b.matchId(), b.seq());
                }
            }
        } catch (Exception e) {
            System.err.println("Push unavailable: " + e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    public void close() { executor.shutdownNow(); }
}
