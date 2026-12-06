package vn.signa.identity.internal;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
class RedisAttemptCounter implements AttemptCounter {

  @SuppressWarnings({"rawtypes", "unchecked"})
  private static final RedisScript<List<Long>> INCREMENT =
      (RedisScript) RedisScript.of(new ClassPathResource("redis/fixed-window.lua"), List.class);

  private final StringRedisTemplate redis;

  RedisAttemptCounter(StringRedisTemplate redis) {
    this.redis = redis;
  }

  @Override
  public long get(String key) {
    String value = redis.opsForValue().get(key);
    return value == null ? 0 : Long.parseLong(value);
  }

  @Override
  public long increment(String key, Duration window) {
    List<Long> result = redis.execute(INCREMENT, List.of(key), Long.toString(window.toSeconds()));
    if (result == null || result.size() != 2) {
      throw new IllegalStateException("Không nhận được kết quả bộ đếm Redis");
    }
    return result.getFirst();
  }

  @Override
  public Duration remaining(String key) {
    Long millis = redis.getExpire(key, TimeUnit.MILLISECONDS);
    return millis == null || millis <= 0 ? Duration.ZERO : Duration.ofMillis(millis);
  }

  @Override
  public void reset(String key) {
    redis.delete(key);
  }
}
