package com.cargem.platform.internal.service;

import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

/**
 * Fixed-window request throttling.
 *
 * <p>In-process counters are sufficient for a single instance and avoid a dependency on Redis
 * (ADR-021). The window is deliberately coarse: the goal is to make credential stuffing and reset
 * flooding uneconomic, not to be a precise quota system.
 */
@Service
public class RateLimitService {

  private record Window(AtomicInteger count, long windowStartMillis) {}

  private final Cache<String, Window> windows =
      Caffeine.newBuilder().maximumSize(100_000).expireAfterWrite(Duration.ofHours(2)).build();

  /**
   * Records a hit and throws when the limit is exceeded.
   *
   * @param key a namespaced key such as {@code login:ip:1.2.3.4}
   * @param limit maximum permitted hits in the window
   * @param window how long the window lasts
   */
  public void check(String key, int limit, Duration window) {
    long now = System.currentTimeMillis();
    Window current = windows.get(key, k -> new Window(new AtomicInteger(0), now));

    synchronized (current) {
      long elapsed = now - current.windowStartMillis();
      if (elapsed > window.toMillis()) {
        current.count().set(0);
        windows.put(key, new Window(new AtomicInteger(0), now));
        current = windows.getIfPresent(key);
        if (current == null) {
          return;
        }
      }
      int hits = current.count().incrementAndGet();
      if (hits > limit) {
        throw new DomainException(ErrorCode.RATE_LIMITED);
      }
    }
  }

  /**
   * Takes one hit back, for a request that turned out not to count. Counting first and giving back
   * afterwards keeps a burst of simultaneous requests inside the limit.
   */
  public void giveBack(String key) {
    Window window = windows.getIfPresent(key);
    if (window != null) {
      window.count().updateAndGet(hits -> Math.max(0, hits - 1));
    }
  }

  /** Clears a key, for example after a successful login so a legitimate user is not penalised. */
  public void reset(String key) {
    windows.invalidate(key);
  }
}
