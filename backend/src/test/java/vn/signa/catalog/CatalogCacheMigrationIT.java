package vn.signa.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import vn.signa.catalog.internal.LabelImporter;
import vn.signa.support.Containers;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {"spring.flyway.target=111", "spring.data.redis.database=15"})
class CatalogCacheMigrationIT {

  @Container static final MySQLContainer MYSQL = Containers.newMysql();

  @DynamicPropertySource
  static void containers(DynamicPropertyRegistry registry) {
    Containers.register(registry, MYSQL);
  }

  @LocalServerPort int port;
  @Autowired Flyway flyway;
  @Autowired JdbcClient jdbc;
  @Autowired LabelImporter importer;
  @Autowired StringRedisTemplate redis;

  @Test
  void migrationReplacesStaleCacheWithoutDeletingOldKey() throws Exception {
    importer.importFrom(LabelImportIT.LABELS);
    jdbc.sql("UPDATE sign_types SET description = NULL WHERE code = 'P.102'").update();

    long beforeV112 = generation();
    var old = getSignTypes(null);
    assertThat(old.statusCode()).isEqualTo(200);
    assertThat(old.body()).contains("\"code\":\"P.102\"").contains("\"description\":null");
    String oldEtag = old.headers().firstValue("ETag").orElseThrow();

    migrate("112");
    assertThat(
            jdbc.sql("SELECT description FROM sign_types WHERE code = 'P.102'")
                .query(String.class)
                .single())
        .startsWith("Cấm xe cơ giới");
    long afterV112 = generation();

    // Duy trì điều kiện tái hiện ngay cả trên bản driver mà V112 tăng được thế hệ.
    String staleKey = "cache:sign-types:" + afterV112;
    if (beforeV112 != afterV112) {
      redis.opsForValue().set(staleKey, old.body(), Duration.ofHours(24));
    }
    assertThat(getSignTypes(oldEtag).statusCode()).isEqualTo(304);

    migrate("113");

    var updated = getSignTypes(oldEtag);
    assertThat(updated.statusCode()).isEqualTo(200);
    assertThat(updated.body()).contains("Cấm xe cơ giới").doesNotContain("\"description\":null");
    assertThat(updated.headers().firstValue("ETag"))
        .hasValueSatisfying(etag -> assertThat(etag).isNotEqualTo(oldEtag));
    assertThat(redis.opsForValue().get(staleKey)).isEqualTo(old.body());
    assertThat(generation()).isEqualTo(afterV112 + 1);
  }

  private void migrate(String target) {
    Flyway.configure().configuration(flyway.getConfiguration()).target(target).load().migrate();
  }

  private long generation() {
    return jdbc.sql("SELECT generation FROM catalog_generation WHERE id = 1")
        .query(Long.class)
        .single();
  }

  private HttpResponse<String> getSignTypes(String etag) throws Exception {
    var request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/sign-types"));
    if (etag != null) request.header("If-None-Match", etag);
    try (var client = HttpClient.newHttpClient()) {
      return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
  }
}
