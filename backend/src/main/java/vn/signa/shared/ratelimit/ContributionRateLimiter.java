package vn.signa.shared.ratelimit;

import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import vn.signa.shared.error.ApiException;

/** Giới hạn đóng góp trong cửa sổ 60 giây, theo IP và theo tài khoản. */
@Component
public class ContributionRateLimiter {

  public enum Action {
    SUBMISSION(60, 20),
    REPORT(30, 10),
    RATING(120, 30);

    private final int perIp;
    private final int perUser;

    Action(int perIp, int perUser) {
      this.perIp = perIp;
      this.perUser = perUser;
    }
  }

  private static final int WINDOW_SECONDS = 60;

  @SuppressWarnings({"rawtypes", "unchecked"})
  private static final RedisScript<List<Long>> INCREMENT =
      (RedisScript) RedisScript.of(new ClassPathResource("redis/fixed-window.lua"), List.class);

  private final StringRedisTemplate redis;

  public ContributionRateLimiter(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public void acquire(Action action, String ip, String userId) {
    String prefix = "rl:contribution:" + action.name() + ":";
    check(prefix + "ip:" + ip, action.perIp);
    check(prefix + "user:" + userId, action.perUser);
  }

  private void check(String key, int limit) {
    List<Long> result = redis.execute(INCREMENT, List.of(key), Integer.toString(WINDOW_SECONDS));
    if (result == null || result.size() != 2) {
      throw new IllegalStateException("Không nhận được kết quả bộ đếm Redis");
    }
    if (result.getFirst() > limit) {
      throw ApiException.rateLimited(Math.clamp(result.get(1), 1, WINDOW_SECONDS));
    }
  }
}
