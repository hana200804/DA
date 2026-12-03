package vn.signa.catalog.internal;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import vn.signa.support.Containers;
import vn.signa.support.IntegrationTest;

class LabelImportConcurrencyIT extends IntegrationTest {

  @Autowired LabelImporter importer;
  @Autowired JdbcClient jdbc;
  @Autowired DataSource dataSource;

  @Test
  void concurrentStartupKeepsNewerLabelVersion(@TempDir Path directory) throws Exception {
    Path original = Path.of("..", "ai", "data", "labels.yaml");
    String yaml = Files.readString(original);
    Path v2 =
        Files.writeString(directory.resolve("v2.yaml"), yaml.replace("version: 1", "version: 2"));
    Path v3 =
        Files.writeString(directory.resolve("v3.yaml"), yaml.replace("version: 1", "version: 3"));
    long initialGeneration = generation();

    try (var pool = Executors.newFixedThreadPool(2);
        var blocker = dataSource.getConnection();
        var observer =
            DriverManager.getConnection(
                Containers.MYSQL.getJdbcUrl(), "root", Containers.MYSQL.getPassword());
        var locks =
            observer.prepareStatement(
                """
                SELECT COUNT(*) FROM performance_schema.data_locks
                WHERE OBJECT_SCHEMA = DATABASE() AND OBJECT_NAME = 'catalog_generation'
                  AND LOCK_TYPE = 'RECORD' AND LOCK_STATUS = 'WAITING'
                """)) {
      Future<?> newer;
      Future<?> older;
      blocker.setAutoCommit(false);
      try {
        try (var statement = blocker.createStatement()) {
          assertThat(
                  statement
                      .executeQuery(
                          "SELECT generation FROM catalog_generation WHERE id = 1 FOR UPDATE")
                      .next())
              .isTrue();
        }
        newer = pool.submit(() -> importer.importOnStartup(v3));
        await()
            .atMost(10, SECONDS)
            .until(() -> {
              try (var result = locks.executeQuery()) {
                return result.next() && result.getInt(1) == 1;
              }
            });
        older = pool.submit(() -> importer.importOnStartup(v2));
        await()
            .atMost(10, SECONDS)
            .until(() -> {
              try (var result = locks.executeQuery()) {
                return result.next() && result.getInt(1) == 2;
              }
            });
      } finally {
        blocker.rollback();
      }
      older.get(30, SECONDS);
      newer.get(30, SECONDS);
      assertThat(generation()).isEqualTo(initialGeneration + 1);
      assertThat(
              jdbc.sql("SELECT COUNT(*) FROM sign_types WHERE label_map_version = 3")
                  .query(Long.class)
                  .single())
          .isEqualTo(46);
    } finally {
      importer.importFrom(original);
    }
  }

  private long generation() {
    return jdbc.sql("SELECT generation FROM catalog_generation WHERE id = 1")
        .query(Long.class)
        .single();
  }
}
